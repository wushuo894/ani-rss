package ani.rss.service;

import ani.rss.commons.GsonStatic;
import ani.rss.commons.MavenUtils;
import ani.rss.config.AniRssProperties;
import ani.rss.download.BaseDownload;
import ani.rss.entity.UpdateInfo;
import ani.rss.entity.plugin.CustomPluginSource;
import ani.rss.entity.plugin.PluginInfo;
import ani.rss.entity.plugin.PluginSource;
import ani.rss.entity.plugin.PluginSources;
import ani.rss.handle.JsonReader;
import ani.rss.handle.JsonWriter;
import ani.rss.notification.BaseNotification;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.PluginSourceUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.comparator.VersionComparator;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.io.file.FileNameUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.lang.ClassScanner;
import cn.hutool.core.lang.JarClassLoader;
import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.extra.spring.SpringUtil;
import jakarta.annotation.Nullable;
import lombok.Cleanup;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 外部插件浏览、安装、更新与卸载服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PluginService {

    public static final String TYPE_DOWNLOAD = "download";
    public static final String TYPE_WEBUI = "webui";
    public static final String TYPE_NOTIFICATION = "notification";
    public static final String TYPE_PLAYER = "player";

    private static final String PLUGIN_MANIFEST = "plugin.json";
    private static final String CACHE_FILE_NAME = "plugins.json";
    private static final Set<String> VALID_TYPES = Set.of(TYPE_DOWNLOAD, TYPE_WEBUI, TYPE_NOTIFICATION, TYPE_PLAYER);

    /**
     * 已注册的下载器插件元信息表（key = 下载器实现类简单名）
     */
    private static final Map<String, PluginInfo> LOADED_DOWNLOAD_PLUGINS = new LinkedHashMap<>();

    /**
     * 已注册的通知插件元信息表（key = 通知实现类简单名）
     */
    private static final Map<String, PluginInfo> LOADED_NOTIFICATION_PLUGINS = new LinkedHashMap<>();

    private final AniRssProperties aniRssProperties;
    private final GithubService githubService;

    /**
     * 获取插件存放目录
     */
    public static File getPluginsDir() {
        return FileUtil.file(ConfigUtil.getConfigDir(), "plugins");
    }

    /**
     * 插件 JAR 扫描结果（包含已校验通过的 plugin.json 元信息与静态资源插件标记）
     */
    private record LoadedPluginJar(File jarFile, PluginInfo info, boolean hasWebUI, boolean hasPlayer) {
        boolean isStaticResourcePlugin() {
            return hasWebUI || hasPlayer;
        }
    }

    /**
     * 读取并校验插件 JAR 根目录中的 plugin.json 元信息（无效时返回 null）
     */
    @Nullable
    public static PluginInfo readPluginInfo(@Nullable File jarFile) {
        LoadedPluginJar plugin = inspectJar(jarFile);
        return Objects.nonNull(plugin) ? plugin.info() : null;
    }

    /**
     * 扫描 plugins 目录下兼容当前版本的 WebUI 插件
     *
     * @return Spring MVC 可直接挂载的 jar:file:.../META-INF/resources/ 资源路径列表
     */
    public static List<String> listWebUIResourceLocations() {
        List<String> locations = new ArrayList<>();
        for (LoadedPluginJar plugin : listCompatiblePluginJars(false)) {
            if (!plugin.hasWebUI()) {
                continue;
            }
            locations.add("jar:" + plugin.jarFile().toURI() + "!/META-INF/resources/");
            log.info("加载 WebUI 插件 {} ({})", plugin.info().getName(), plugin.jarFile().getName());
        }
        return locations;
    }

    /**
     * 扫描 plugins 目录下兼容当前版本的播放器插件
     *
     * @return Spring MVC 可直接挂载的 jar:file:.../META-INF/resources/player/ 资源路径列表
     */
    public static List<String> listPlayerResourceLocations() {
        List<String> locations = new ArrayList<>();
        for (LoadedPluginJar plugin : listCompatiblePluginJars(false)) {
            if (!plugin.hasPlayer()) {
                continue;
            }
            locations.add("jar:" + plugin.jarFile().toURI() + "!/META-INF/resources/player/");
            log.info("加载播放器插件 {} ({})", plugin.info().getName(), plugin.jarFile().getName());
        }
        return locations;
    }

    /**
     * 当前是否已加载兼容的播放器插件（由启动期静态资源注册结果决定）
     */
    private static volatile boolean PLAYER_PLUGIN_LOADED = false;

    public static void markPlayerPluginLoaded(boolean loaded) {
        PLAYER_PLUGIN_LOADED = loaded;
    }

    public static boolean hasPlayerPlugin() {
        return PLAYER_PLUGIN_LOADED;
    }

    /**
     * 装载 plugins 目录下所有兼容当前版本的扩展插件 JAR（下载器与通知渠道）并注册为 Spring Bean
     */
    public static void loadPlugins() {
        List<LoadedPluginJar> runtimePlugins = listCompatiblePluginJars(true)
                .stream()
                .filter(plugin -> !plugin.isStaticResourcePlugin())
                .toList();
        if (CollUtil.isEmpty(runtimePlugins)) {
            return;
        }

        // 使用独立 JarClassLoader 加载外部插件（兼容 JDK 25，避免强转 AppClassLoader；运行期需保持打开）
        JarClassLoader classLoader = new JarClassLoader();
        Map<String, LoadedPluginJar> jarByPath = new LinkedHashMap<>();
        for (LoadedPluginJar plugin : runtimePlugins) {
            classLoader.addJar(plugin.jarFile());
            jarByPath.put(plugin.jarFile().toPath().toAbsolutePath().normalize().toString(), plugin);
            log.info("已装载插件 {} v{} ({})",
                    plugin.info().getName(),
                    plugin.info().getVersion(),
                    plugin.jarFile().getName());
        }

        // 1. 扫描并注册下载器插件（BaseDownload）
        registerPlugins(classLoader, jarByPath, "ani.rss.download",
                BaseDownload.class, TYPE_DOWNLOAD, "下载器", LOADED_DOWNLOAD_PLUGINS);

        // 2. 扫描并注册通知插件（BaseNotification）
        registerPlugins(classLoader, jarByPath, "ani.rss.notification",
                BaseNotification.class, TYPE_NOTIFICATION, "通知", LOADED_NOTIFICATION_PLUGINS);
    }

    /**
     * 扫描指定包下的插件实现类并注册为 Spring Bean
     */
    private static void registerPlugins(JarClassLoader classLoader,
                                        Map<String, LoadedPluginJar> jarByPath,
                                        String basePackage,
                                        Class<?> baseType,
                                        String pluginType,
                                        String label,
                                        Map<String, PluginInfo> registry) {
        registry.clear();
        ClassScanner scanner = new ClassScanner(basePackage,
                clazz -> baseType.isAssignableFrom(clazz)
                        && !clazz.isInterface()
                        && !Modifier.isAbstract(clazz.getModifiers())
                        && clazz.getClassLoader() == classLoader);
        scanner.setClassLoader(classLoader);
        for (Class<?> clazz : scanner.scan()) {
            Object bean = ReflectUtil.newInstance(clazz);
            SpringUtil.getConfigurableBeanFactory().autowireBean(bean);
            String beanName = clazz.getSimpleName();
            SpringUtil.registerBean(beanName, bean);
            PluginInfo meta = resolveClassPluginInfo(clazz, jarByPath, beanName, pluginType);
            registry.put(beanName, meta);
            log.info("注册{}插件 {} ({})", label, meta.getName(), beanName);
        }
    }

    /**
     * 获取已加载的全部下载器插件元信息（供前端动态渲染插件参数表单）
     */
    public static List<PluginInfo> listLoadedDownloadPlugins() {
        return new ArrayList<>(LOADED_DOWNLOAD_PLUGINS.values());
    }

    /**
     * 获取已加载的全部通知插件元信息（供前端下拉与动态表单渲染）
     */
    public static List<PluginInfo> listLoadedNotificationPlugins() {
        return new ArrayList<>(LOADED_NOTIFICATION_PLUGINS.values());
    }

    /**
     * 按名称获取已注册的通知插件 Bean
     */
    @Nullable
    public static BaseNotification getNotificationPlugin(@Nullable String pluginName) {
        if (StrUtil.isBlank(pluginName)) {
            return null;
        }
        return SpringUtil.getBeansOfType(BaseNotification.class)
                .values()
                .stream()
                .filter(n -> n.getClass().getSimpleName().equals(pluginName))
                .findFirst()
                .orElse(null);
    }

    private static PluginInfo resolveClassPluginInfo(Class<?> clazz, Map<String, LoadedPluginJar> jarByPath,
                                                     String beanName, String type) {
        PluginInfo sourceInfo = null;
        try {
            if (Objects.nonNull(clazz.getProtectionDomain())
                    && Objects.nonNull(clazz.getProtectionDomain().getCodeSource())
                    && Objects.nonNull(clazz.getProtectionDomain().getCodeSource().getLocation())) {
                File jar = new File(clazz.getProtectionDomain().getCodeSource().getLocation().toURI());
                LoadedPluginJar matched = jarByPath.get(jar.toPath().toAbsolutePath().normalize().toString());
                if (Objects.nonNull(matched)) {
                    sourceInfo = matched.info();
                }
            }
        } catch (Exception ignored) {
        }
        PluginInfo meta = new PluginInfo();
        if (Objects.nonNull(sourceInfo)) {
            meta.setName(sourceInfo.getName())
                    .setDescription(sourceInfo.getDescription())
                    .setVersion(sourceInfo.getVersion())
                    .setFilename(sourceInfo.getFilename())
                    .setType(type)
                    .setParams(sourceInfo.getParams());
        } else {
            meta.setName(beanName)
                    .setType(type);
        }
        // id 固定设为实现类名，便于下载器 downloadToolType / 通知 NotificationConfig.pluginName 精准绑定
        meta.setId(beanName);
        return meta;
    }

    /**
     * 扫描 plugins 目录下的全部 JAR 文件
     */
    private static List<File> listPluginJars() {
        File pluginsDir = getPluginsDir();
        if (!FileUtil.isDirectory(pluginsDir)) {
            return Collections.emptyList();
        }
        return FileUtil.loopFiles(pluginsDir, f -> "jar".equalsIgnoreCase(FileUtil.extName(f)));
    }

    /**
     * 扫描并过滤出包含有效 plugin.json 且满足当前 ani-rss 最低版本要求的插件 JAR 列表
     */
    private static List<LoadedPluginJar> listCompatiblePluginJars(boolean logSkipped) {
        List<File> jarFiles = listPluginJars();
        if (CollUtil.isEmpty(jarFiles)) {
            return Collections.emptyList();
        }

        String currentVersion = MavenUtils.getVersion();
        List<LoadedPluginJar> result = new ArrayList<>();
        for (File jarFile : jarFiles) {
            LoadedPluginJar plugin = inspectJar(jarFile);
            if (Objects.isNull(plugin)) {
                continue;
            }
            PluginInfo info = plugin.info();
            if (StrUtil.isNotBlank(currentVersion) && !isCompatible(currentVersion, info.getMinVersion())) {
                if (logSkipped) {
                    log.warn("跳过插件 {} ({}): 需要 ani-rss >= {}, 当前版本 {}",
                            info.getName(),
                            info.getVersion(),
                            info.getMinVersion(),
                            currentVersion);
                }
                continue;
            }
            result.add(plugin);
        }
        return result;
    }

    /**
     * 读取并统一校验插件 JAR 内的 plugin.json（包含存在性、必填字段与字段规范化）
     */
    @Nullable
    private static LoadedPluginJar inspectJar(@Nullable File jarFile) {
        if (Objects.isNull(jarFile) || !jarFile.isFile()) {
            return null;
        }
        try {
            @Cleanup
            ZipFile zipFile = new ZipFile(jarFile);
            ZipEntry manifest = zipFile.getEntry(PLUGIN_MANIFEST);
            if (Objects.isNull(manifest)) {
                log.warn("忽略插件 {}: 缺少 {}", jarFile.getName(), PLUGIN_MANIFEST);
                return null;
            }

            @Cleanup
            InputStream in = zipFile.getInputStream(manifest);
            PluginInfo info = GsonStatic.fromJson(IoUtil.readUtf8(in), PluginInfo.class);
            if (!validateAndNormalizePluginInfo(info, jarFile)) {
                return null;
            }

            boolean hasWebUI = TYPE_WEBUI.equals(info.getType());
            boolean hasPlayer = TYPE_PLAYER.equals(info.getType());
            return new LoadedPluginJar(jarFile, info, hasWebUI, hasPlayer);
        } catch (Exception e) {
            log.warn("解析插件 {} 失败: {}", jarFile.getName(), e.getMessage());
            return null;
        }
    }

    /**
     * 统一校验 plugin.json 必填字段并规范化默认值
     */
    private static boolean validateAndNormalizePluginInfo(@Nullable PluginInfo info, File jarFile) {
        if (Objects.isNull(info)) {
            log.warn("忽略插件 {}: {} 内容为空", jarFile.getName(), PLUGIN_MANIFEST);
            return false;
        }
        String name = StrUtil.trim(info.getName());
        String version = StrUtil.trim(info.getVersion());
        String type = StrUtil.trimToEmpty(info.getType()).toLowerCase(Locale.ROOT);
        if (StrUtil.isBlank(name)) {
            log.warn("忽略插件 {}: {} 缺少 name", jarFile.getName(), PLUGIN_MANIFEST);
            return false;
        }
        if (StrUtil.isBlank(version)) {
            log.warn("忽略插件 {}: {} 缺少 version", jarFile.getName(), PLUGIN_MANIFEST);
            return false;
        }
        if (!VALID_TYPES.contains(type)) {
            log.warn("忽略插件 {}: {} 的 type({}) 无效，仅支持 {}", jarFile.getName(), PLUGIN_MANIFEST, type, VALID_TYPES);
            return false;
        }

        info.setName(name)
                .setVersion(version)
                .setType(type)
                .setMinVersion(StrUtil.trim(info.getMinVersion()));
        if (StrUtil.isBlank(info.getId())) {
            info.setId(FileUtil.mainName(jarFile));
        }
        if (StrUtil.isBlank(info.getFilename())) {
            info.setFilename(jarFile.getName());
        }
        return true;
    }

    /**
     * 获取插件市场列表并合并本地已安装状态与更新状态
     *
     * @param refresh 是否强制刷新远程插件源缓存
     * @return 插件源及合并后的插件列表
     */
    public PluginSource list(@Nullable Boolean refresh) {
        PluginSource source = fetchRemoteSource(BooleanUtil.isTrue(refresh));
        String currentAniVersion = MavenUtils.getVersion();
        Map<String, PluginInfo> localMap = scanLocalPlugins();

        List<String> tags = new ArrayList<>(CollUtil.emptyIfNull(source.getTags()));
        List<PluginInfo> merged = new ArrayList<>();
        Set<String> matchedFilenames = new HashSet<>();

        for (PluginInfo remote : CollUtil.emptyIfNull(source.getPlugins())) {
            String filename = remote.getFilename();
            PluginInfo local = localMap.get(filename);
            boolean installed = Objects.nonNull(local);
            String installedVersion = installed ? local.getVersion() : "";
            boolean hasUpdate = installed
                    && StrUtil.isNotBlank(remote.getVersion())
                    && VersionComparator.INSTANCE.compare(remote.getVersion(), installedVersion) > 0;
            boolean compatible = isCompatible(currentAniVersion, remote.getMinVersion());

            if (installed && StrUtil.isBlank(remote.getType())) {
                remote.setType(local.getType());
            }
            remote.setInstalled(installed)
                    .setInstalledVersion(installedVersion)
                    .setHasUpdate(hasUpdate)
                    .setCompatible(compatible);
            merged.add(remote);

            if (installed) {
                matchedFilenames.add(filename);
            }
        }

        // 将本地手动放置但不在插件源中的插件也展示出来，方便统一管理
        for (Map.Entry<String, PluginInfo> entry : localMap.entrySet()) {
            if (matchedFilenames.contains(entry.getKey())) {
                continue;
            }
            PluginInfo local = entry.getValue();
            local.setInstalled(true)
                    .setInstalledVersion(local.getVersion())
                    .setHasUpdate(false)
                    .setCompatible(isCompatible(currentAniVersion, local.getMinVersion()));
            if (CollUtil.isEmpty(local.getTags())) {
                local.setTags(List.of("本地"));
            }
            merged.add(local);
        }

        return new PluginSource()
                .setTags(tags)
                .setPlugins(merged)
                .setCurrentAniVersion(currentAniVersion);
    }

    /**
     * 获取插件源配置（内置官方源 + 第三方插件源）
     */
    public PluginSources getSources() {
        return PluginSourceUtil.buildPluginSources(
                aniRssProperties.getPluginsSource(),
                ConfigUtil.CONFIG.getCustomPluginSources()
        );
    }

    /**
     * 保存第三方插件源列表并失效本地缓存
     */
    public List<CustomPluginSource> saveSources(List<CustomPluginSource> sources) {
        String officialUrl = aniRssProperties.getPluginsSource();
        List<CustomPluginSource> normalized = PluginSourceUtil.normalizeSources(sources, officialUrl);
        ConfigUtil.update(cfg -> cfg.setCustomPluginSources(normalized));
        FileUtil.del(new File(ConfigUtil.getConfigDir(), CACHE_FILE_NAME));
        return normalized;
    }

    /**
     * 安装或更新插件（从 GitHub Release 拉取并校验大小、SHA-256 与 plugin.json）
     */
    public void install(PluginInfo plugin) {
        Assert.notNull(plugin, "插件信息不能为空");
        String owner = StrUtil.trim(plugin.getOwner());
        String repo = StrUtil.trim(plugin.getRepo());
        String filename = StrUtil.trim(plugin.getFilename());
        String version = StrUtil.trim(plugin.getVersion());

        Assert.isTrue(StrUtil.isAllNotBlank(owner, repo), "插件缺少 GitHub 仓库信息");
        Assert.notBlank(version, "插件缺少版本号信息");
        validateFilename(filename);

        String currentAniVersion = MavenUtils.getVersion();
        Assert.isTrue(isCompatible(currentAniVersion, plugin.getMinVersion()),
                "当前 ani-rss 版本（{}）低于插件最低要求（{}）", currentAniVersion, plugin.getMinVersion());

        String tag = StrUtil.startWithIgnoreCase(version, "v") ? version : "v" + version;
        UpdateInfo updateInfo = githubService.getReleaseInfoByTag(owner, repo, tag, filename);
        Assert.isTrue(Objects.nonNull(updateInfo) && StrUtil.isNotBlank(updateInfo.getDownloadUrl()),
                "未在 GitHub Release ({}) 中找到附件 {}", tag, filename);

        log.info("下载插件 {} -> {}", filename, updateInfo.getDownloadUrl());

        File tempFile = FileUtil.createTempFile("ani-rss-plugin-", ".jar", true);
        try {
            String downloadUrl = updateInfo.getDownloadUrl();
            long size = Objects.nonNull(updateInfo.getSize()) ? updateInfo.getSize() : 0L;
            String sha256 = StrUtil.nullToEmpty(updateInfo.getSha256());

            HttpReq.get(downloadUrl)
                    .then(res -> {
                        HttpReq.assertStatus(res);
                        FileUtil.writeFromStream(res.bodyStream(), tempFile, true);
                        if (size > 0) {
                            Assert.isTrue(tempFile.length() == size, "插件文件大小校验失败");
                        }
                        if (StrUtil.isNotBlank(sha256)) {
                            Assert.isTrue(SecureUtil.sha256(tempFile).equalsIgnoreCase(sha256), "插件文件 SHA-256 校验不匹配");
                        }
                    });

            LoadedPluginJar inspected = inspectJar(tempFile);
            Assert.notNull(inspected, "无效的插件文件：{} 缺失或字段不合法", PLUGIN_MANIFEST);

            savePluginJar(tempFile, filename, inspected);
            log.info("插件 {} 安装/更新完成，重启后生效", filename);
        } finally {
            FileUtil.del(tempFile);
        }
    }

    /**
     * 一键更新所有存在新版本且兼容当前 ani-rss 版本的已安装插件
     *
     * @return 本次成功更新的插件名称列表
     */
    public List<String> updateAll() {
        PluginSource source = list(true);
        List<PluginInfo> targets = source.getPlugins()
                .stream()
                .filter(p -> p.getInstalled() && p.getHasUpdate() && p.getCompatible()
                        && StrUtil.isAllNotBlank(p.getOwner(), p.getRepo(), p.getFilename()))
                .toList();

        List<String> updated = new ArrayList<>();
        List<String> failed = new ArrayList<>();

        for (PluginInfo plugin : targets) {
            String displayName = StrUtil.blankToDefault(plugin.getName(), plugin.getFilename());
            try {
                install(plugin);
                updated.add(displayName);
            } catch (Exception e) {
                log.error("更新插件 {} 失败: {}", displayName, e.getMessage());
                failed.add(displayName + "(" + e.getMessage() + ")");
            }
        }

        if (CollUtil.isNotEmpty(failed) && CollUtil.isEmpty(updated)) {
            throw new IllegalStateException("插件更新失败: " + StrUtil.join("；", failed));
        }
        return updated;
    }

    /**
     * 上传本地插件 JAR 到 plugins 目录（必须为合法 JAR 且包含有效的 plugin.json）
     */
    public void upload(MultipartFile file) {
        Assert.notNull(file, "请选择插件文件");
        String originalFilename = StrUtil.trim(file.getOriginalFilename());
        validateFilename(originalFilename);

        File tempFile = FileUtil.createTempFile("ani-rss-plugin-upload-", ".jar", true);
        try {
            try {
                @Cleanup
                InputStream in = file.getInputStream();
                FileUtil.writeFromStream(in, tempFile, true);
            } catch (Exception e) {
                throw new IllegalArgumentException("上传插件失败: " + e.getMessage());
            }

            LoadedPluginJar inspected = inspectJar(tempFile);
            Assert.notNull(inspected, "无效的插件文件：必须是合法的 JAR 且 {} 字段完整有效", PLUGIN_MANIFEST);

            PluginInfo info = inspected.info();
            String currentVersion = MavenUtils.getVersion();
            Assert.isTrue(isCompatible(currentVersion, info.getMinVersion()),
                    "当前 ani-rss 版本（{}）低于插件最低要求（{}）", currentVersion, info.getMinVersion());

            savePluginJar(tempFile, originalFilename, inspected);
            log.info("插件 {} 上传完成，重启后生效", originalFilename);
        } finally {
            FileUtil.del(tempFile);
        }
    }

    /**
     * 将校验通过的临时插件 JAR 落盘到 plugins 目录，并处理 WebUI 插件互斥替换
     */
    private void savePluginJar(File tempFile, String filename, LoadedPluginJar inspected) {
        File pluginsDir = getPluginsDir();
        FileUtil.mkdir(pluginsDir);
        File targetFile = new File(pluginsDir, filename);
        FileUtil.move(tempFile, targetFile, true);
        replaceOtherWebUIPluginsIfNeeded(new LoadedPluginJar(targetFile, inspected.info(), inspected.hasWebUI(), inspected.hasPlayer()));
    }

    /**
     * WebUI 插件互斥保护：安装或上传新 WebUI 插件后，自动移除其他已安装的旧 WebUI 插件
     */
    private void replaceOtherWebUIPluginsIfNeeded(LoadedPluginJar current) {
        if (!current.hasWebUI()) {
            return;
        }
        for (File jarFile : listPluginJars()) {
            if (jarFile.getName().equals(current.jarFile().getName())) {
                continue;
            }
            LoadedPluginJar other = inspectJar(jarFile);
            if (Objects.nonNull(other) && other.hasWebUI()) {
                FileUtil.del(jarFile);
                log.info("已自动移除旧 WebUI 插件 {}，以启用新 WebUI 插件 {}", jarFile.getName(), current.jarFile().getName());
            }
        }
    }

    /**
     * 卸载本地插件 JAR
     */
    public void delete(String filename) {
        String cleanName = StrUtil.trim(filename);
        validateFilename(cleanName);
        File targetFile = new File(getPluginsDir(), cleanName);
        Assert.isTrue(FileUtil.exist(targetFile), "插件文件不存在: {}", cleanName);
        FileUtil.del(targetFile);
        log.info("已卸载插件 {}，重启后生效", cleanName);
    }

    /**
     * 拉取远程插件源索引，非强制刷新时优先复用一天内的本地缓存
     */
    private PluginSource fetchRemoteSource(boolean refresh) {
        File configDir = ConfigUtil.getConfigDir();
        File cacheFile = new File(configDir, CACHE_FILE_NAME);

        if (!refresh && cacheFile.lastModified() >= DateUtil.offsetDay(new Date(), -1).getTime()) {
            // 空缓存按未命中处理，拉取成功后重新写入索引。
            PluginSource cached = JsonReader.getInstance(cacheFile).toObject(PluginSource.class, null);
            if (cached != null) {
                return cached;
            }
        }

        PluginSource merged = fetchAndMergeSources();
        JsonWriter.getInstance(cacheFile).writer(merged);
        return merged;
    }

    /**
     * 并发拉取官方源与已启用的第三方插件源并按优先级去重聚合
     */
    private PluginSource fetchAndMergeSources() {
        List<PluginSource> sources = PluginSourceUtil.fetchSources(
                aniRssProperties.getPluginsSource(),
                ConfigUtil.CONFIG.getCustomPluginSources()
        );
        PluginSource merged = new PluginSource().merge(sources);
        List<PluginInfo> validPlugins = merged.getPlugins().stream()
                .filter(this::isValidRemotePlugin)
                .map(plugin -> plugin.setFilename(StrUtil.trim(plugin.getFilename())))
                .toList();
        return merged.setPlugins(validPlugins).distinct();
    }

    private boolean isValidRemotePlugin(PluginInfo plugin) {
        String filename = StrUtil.trim(plugin.getFilename());
        if (!isValidFilename(filename)) {
            log.warn("忽略来源 [{}] 中的非法插件文件名: {}", plugin.getSourceName(), filename);
            return false;
        }
        // 仅支持 GitHub Release 下载，过滤缺少仓库/版本信息的条目
        if (StrUtil.hasBlank(plugin.getOwner(), plugin.getRepo(), plugin.getVersion())) {
            log.warn("忽略来源 [{}] 中缺少 GitHub Release 信息的插件: {}", plugin.getSourceName(), filename);
            return false;
        }
        return true;
    }

    /**
     * 扫描本地 plugins 目录下所有包含有效 plugin.json 的插件 JAR
     */
    private Map<String, PluginInfo> scanLocalPlugins() {
        Map<String, PluginInfo> map = new LinkedHashMap<>();
        for (File jarFile : listPluginJars()) {
            PluginInfo info = readPluginInfo(jarFile);
            if (Objects.isNull(info)) {
                continue;
            }
            map.put(jarFile.getName(), info);
        }
        return map;
    }

    private static boolean isCompatible(String currentVersion, @Nullable String minVersion) {
        if (StrUtil.isBlank(minVersion)) {
            return true;
        }
        return VersionComparator.INSTANCE.compare(currentVersion, minVersion) >= 0;
    }

    private boolean isValidFilename(@Nullable String filename) {
        return StrUtil.isNotBlank(filename)
                && !FileNameUtil.containsInvalid(filename)
                && !filename.contains("..")
                && filename.toLowerCase(Locale.ROOT).endsWith(".jar");
    }

    private void validateFilename(@Nullable String filename) {
        Assert.isTrue(isValidFilename(filename), "非法的插件文件名: {}", filename);
    }
}
