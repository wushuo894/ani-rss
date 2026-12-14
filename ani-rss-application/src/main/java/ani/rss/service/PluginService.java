package ani.rss.service;

import ani.rss.commons.GsonStatic;
import ani.rss.commons.MavenUtils;
import ani.rss.config.AniRssProperties;
import ani.rss.download.BaseDownload;
import ani.rss.entity.PluginInfo;
import ani.rss.entity.PluginSource;
import ani.rss.entity.UpdateInfo;
import ani.rss.handle.JsonReader;
import ani.rss.handle.JsonWriter;
import ani.rss.notification.BaseNotification;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.comparator.VersionComparator;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.lang.ClassScanner;
import cn.hutool.core.lang.JarClassLoader;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.extra.spring.SpringUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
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
     * 插件 JAR 扫描结果（单次打开 ZipFile 同时提取 plugin.json 与 WebUI 资源标记）
     */
    private record LoadedPluginJar(File jarFile, PluginInfo info, boolean hasWebUI) {
    }

    /**
     * 读取插件 JAR 根目录中的 plugin.json 元信息
     */
    public static PluginInfo readPluginInfo(File jarFile) {
        return inspectJar(jarFile).info();
    }

    /**
     * 扫描 plugins 目录下兼容当前版本的 WebUI 插件（JAR 内包含 META-INF/resources/）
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
            log.info("加载 WebUI 插件 {} ({})",
                    displayName(plugin),
                    plugin.jarFile().getName());
        }
        return locations;
    }

    /**
     * 装载 plugins 目录下所有兼容当前版本的扩展插件 JAR（下载器与通知渠道）并注册为 Spring Bean
     */
    public static void loadPlugins() {
        List<LoadedPluginJar> runtimePlugins = listCompatiblePluginJars(true)
                .stream()
                .filter(PluginService::isRuntimePlugin)
                .toList();
        if (CollUtil.isEmpty(runtimePlugins)) {
            return;
        }

        // 使用独立 JarClassLoader 加载外部插件（兼容 JDK 25，避免强转 AppClassLoader）
        JarClassLoader classLoader = new JarClassLoader();
        Map<String, LoadedPluginJar> jarByPath = new LinkedHashMap<>();
        for (LoadedPluginJar plugin : runtimePlugins) {
            classLoader.addJar(plugin.jarFile());
            jarByPath.put(plugin.jarFile().toPath().toAbsolutePath().normalize().toString(), plugin);
            if (Objects.nonNull(plugin.info())) {
                log.info("已装载插件 {} v{} ({})",
                        displayName(plugin),
                        StrUtil.blankToDefault(plugin.info().getVersion(), "unknown"),
                        plugin.jarFile().getName());
            } else {
                log.warn("插件 {} 缺少 plugin.json，已按兼容模式装载", plugin.jarFile().getName());
            }
        }

        // 1. 扫描并注册下载器插件（BaseDownload）
        LOADED_DOWNLOAD_PLUGINS.clear();
        ClassScanner downloadScanner = new ClassScanner("ani.rss.download",
                clazz -> BaseDownload.class.isAssignableFrom(clazz)
                        && !clazz.isInterface()
                        && !Modifier.isAbstract(clazz.getModifiers())
                        && clazz.getClassLoader() == classLoader);
        downloadScanner.setClassLoader(classLoader);
        for (Class<?> clazz : downloadScanner.scan()) {
            Object bean = ReflectUtil.newInstance(clazz);
            SpringUtil.getConfigurableBeanFactory().autowireBean(bean);
            String beanName = clazz.getSimpleName();
            SpringUtil.registerBean(beanName, bean);
            PluginInfo meta = resolveClassPluginInfo(clazz, jarByPath, beanName, TYPE_DOWNLOAD);
            LOADED_DOWNLOAD_PLUGINS.put(beanName, meta);
            log.info("注册下载器插件 {} ({})", meta.getName(), beanName);
        }

        // 2. 扫描并注册通知插件（BaseNotification）
        LOADED_NOTIFICATION_PLUGINS.clear();
        ClassScanner notificationScanner = new ClassScanner("ani.rss.notification",
                clazz -> BaseNotification.class.isAssignableFrom(clazz)
                        && !clazz.isInterface()
                        && !Modifier.isAbstract(clazz.getModifiers())
                        && clazz.getClassLoader() == classLoader);
        notificationScanner.setClassLoader(classLoader);
        for (Class<?> clazz : notificationScanner.scan()) {
            Object bean = ReflectUtil.newInstance(clazz);
            SpringUtil.getConfigurableBeanFactory().autowireBean(bean);
            String beanName = clazz.getSimpleName();
            SpringUtil.registerBean(beanName, bean);
            PluginInfo meta = resolveClassPluginInfo(clazz, jarByPath, beanName, TYPE_NOTIFICATION);
            LOADED_NOTIFICATION_PLUGINS.put(beanName, meta);
            log.info("注册通知插件 {} ({})", meta.getName(), beanName);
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
    public static BaseNotification getNotificationPlugin(String pluginName) {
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
            meta.setName(StrUtil.blankToDefault(sourceInfo.getName(), beanName))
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
     * 扫描并过滤出满足当前 ani-rss 最低版本要求的插件 JAR 列表
     */
    private static List<LoadedPluginJar> listCompatiblePluginJars(boolean logSkipped) {
        List<File> jarFiles = listPluginJars();
        if (CollUtil.isEmpty(jarFiles)) {
            return Collections.emptyList();
        }

        String currentVersion = resolveCurrentVersion();
        List<LoadedPluginJar> result = new ArrayList<>();
        for (File jarFile : jarFiles) {
            LoadedPluginJar plugin = inspectJar(jarFile);
            PluginInfo info = plugin.info();
            if (Objects.nonNull(info) && StrUtil.isNotBlank(currentVersion)
                    && !isCompatible(currentVersion, info.getMinVersion())) {
                if (logSkipped) {
                    log.warn("跳过插件 {} ({}): 需要 ani-rss >= {}, 当前版本 {}",
                            displayName(plugin),
                            StrUtil.blankToDefault(info.getVersion(), "unknown"),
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
     * 单次打开 ZipFile，读取 plugin.json 并按 type 检测是否包含 WebUI 静态资源
     */
    private static LoadedPluginJar inspectJar(File jarFile) {
        if (Objects.isNull(jarFile) || !jarFile.isFile()) {
            return new LoadedPluginJar(jarFile, null, false);
        }
        PluginInfo info = null;
        boolean hasWebUI = false;
        try (ZipFile zipFile = new ZipFile(jarFile)) {
            ZipEntry manifest = zipFile.getEntry("plugin.json");
            if (Objects.nonNull(manifest)) {
                try (InputStream in = zipFile.getInputStream(manifest)) {
                    info = GsonStatic.fromJson(IoUtil.read(in, StandardCharsets.UTF_8), PluginInfo.class);
                }
            }
            // 仅 webui 类型或未声明 type 的兼容包才扫描静态资源目录，避免下载器 JAR 无谓遍历 ZipEntry
            String type = Objects.nonNull(info) ? StrUtil.trim(info.getType()) : "";
            if (StrUtil.isBlank(type) || TYPE_WEBUI.equalsIgnoreCase(type)) {
                Enumeration<? extends ZipEntry> entries = zipFile.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (!entry.isDirectory() && entry.getName().startsWith("META-INF/resources/")) {
                        hasWebUI = true;
                        break;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("解析插件 {} 失败: {}", jarFile.getName(), e.getMessage());
        }
        return new LoadedPluginJar(jarFile, info, hasWebUI);
    }

    /**
     * 判断是否为需要进入 JarClassLoader 扫描的后端扩展插件（下载器 / 通知渠道，排除纯 webui 插件）
     */
    private static boolean isRuntimePlugin(LoadedPluginJar plugin) {
        String type = Objects.nonNull(plugin.info()) ? StrUtil.trim(plugin.info().getType()) : "";
        if (StrUtil.isBlank(type)) {
            return true;
        }
        return TYPE_DOWNLOAD.equalsIgnoreCase(type) || TYPE_NOTIFICATION.equalsIgnoreCase(type);
    }

    private static String displayName(LoadedPluginJar plugin) {
        return Objects.nonNull(plugin.info())
                ? StrUtil.blankToDefault(plugin.info().getName(), plugin.jarFile().getName())
                : plugin.jarFile().getName();
    }

    private static String resolveCurrentVersion() {
        try {
            return MavenUtils.getVersion();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 获取插件市场列表并合并本地已安装状态与更新状态
     *
     * @param refresh 是否强制刷新远程插件源缓存
     * @return 插件源及合并后的插件列表
     */
    public PluginSource list(Boolean refresh) {
        PluginSource source = fetchRemoteSource(Boolean.TRUE.equals(refresh));
        String currentAniVersion = MavenUtils.getVersion();
        Map<String, PluginInfo> localMap = scanLocalPlugins();

        List<String> tags = new ArrayList<>(CollUtil.emptyIfNull(source.getTags()));
        List<PluginInfo> merged = new ArrayList<>();
        Set<String> matchedFilenames = new HashSet<>();

        for (PluginInfo remote : CollUtil.emptyIfNull(source.getPlugins())) {
            if (Objects.isNull(remote)) {
                continue;
            }
            String filename = StrUtil.nullToEmpty(remote.getFilename());
            PluginInfo local = localMap.get(filename);
            boolean installed = Objects.nonNull(local);
            String installedVersion = installed ? StrUtil.blankToDefault(local.getVersion(), "") : "";
            boolean hasUpdate = installed
                    && StrUtil.isNotBlank(remote.getVersion())
                    && (StrUtil.isBlank(installedVersion)
                    || VersionComparator.INSTANCE.compare(remote.getVersion(), installedVersion) > 0);
            boolean compatible = isCompatible(currentAniVersion, remote.getMinVersion());

            if (installed && StrUtil.isBlank(remote.getType()) && StrUtil.isNotBlank(local.getType())) {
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
                    .setInstalledVersion(StrUtil.blankToDefault(local.getVersion(), ""))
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
     * 安装或更新插件（从 GitHub Release 拉取并校验大小与 SHA-256）
     */
    public void install(PluginInfo plugin) {
        Objects.requireNonNull(plugin, "插件信息不能为空");
        String owner = StrUtil.trim(plugin.getOwner());
        String repo = StrUtil.trim(plugin.getRepo());
        String filename = StrUtil.trim(plugin.getFilename());
        String version = StrUtil.trim(plugin.getVersion());

        Assert.isTrue(StrUtil.isNotBlank(owner) && StrUtil.isNotBlank(repo), "插件缺少 GitHub 仓库信息");
        Assert.isTrue(StrUtil.isNotBlank(version), "插件缺少版本号信息");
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

            File pluginsDir = getPluginsDir();
            FileUtil.mkdir(pluginsDir);
            File targetFile = new File(pluginsDir, filename);
            FileUtil.move(tempFile, targetFile, true);
            replaceOtherWebUIPluginsIfNeeded(targetFile, plugin.getType());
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
        List<PluginInfo> targets = CollUtil.emptyIfNull(source.getPlugins())
                .stream()
                .filter(Objects::nonNull)
                .filter(p -> Boolean.TRUE.equals(p.getInstalled())
                        && Boolean.TRUE.equals(p.getHasUpdate())
                        && Boolean.TRUE.equals(p.getCompatible())
                        && StrUtil.isNotBlank(p.getOwner())
                        && StrUtil.isNotBlank(p.getRepo())
                        && StrUtil.isNotBlank(p.getFilename()))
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
     * 上传本地插件 JAR 到 plugins 目录
     */
    public void upload(MultipartFile file) {
        Objects.requireNonNull(file, "请选择插件文件");
        String originalFilename = StrUtil.trim(file.getOriginalFilename());
        validateFilename(originalFilename);

        File tempFile = FileUtil.createTempFile("ani-rss-plugin-upload-", ".jar", true);
        try {
            try (InputStream in = file.getInputStream()) {
                FileUtil.writeFromStream(in, tempFile, true);
            } catch (Exception e) {
                throw new IllegalArgumentException("上传插件失败: " + e.getMessage());
            }

            // 校验为有效 JAR 且若声明了 minVersion 需满足当前版本要求
            try (ZipFile ignored = new ZipFile(tempFile)) {
            } catch (Exception e) {
                throw new IllegalArgumentException("无效的 JAR 插件文件");
            }

            PluginInfo info = readPluginInfo(tempFile);
            if (Objects.nonNull(info)) {
                String currentVersion = MavenUtils.getVersion();
                Assert.isTrue(isCompatible(currentVersion, info.getMinVersion()),
                        "当前 ani-rss 版本（{}）低于插件最低要求（{}）", currentVersion, info.getMinVersion());
            }

            File pluginsDir = getPluginsDir();
            FileUtil.mkdir(pluginsDir);
            File targetFile = new File(pluginsDir, originalFilename);
            FileUtil.move(tempFile, targetFile, true);
            replaceOtherWebUIPluginsIfNeeded(targetFile, Objects.nonNull(info) ? info.getType() : null);
            log.info("插件 {} 上传完成，重启后生效", originalFilename);
        } finally {
            FileUtil.del(tempFile);
        }
    }

    /**
     * WebUI 插件互斥保护：安装或上传新 WebUI 插件后，自动移除其他已安装的旧 WebUI 插件
     */
    private void replaceOtherWebUIPluginsIfNeeded(File currentJar, String declaredType) {
        LoadedPluginJar current = inspectJar(currentJar);
        String actualType = StrUtil.blankToDefault(
                Objects.nonNull(current.info()) ? current.info().getType() : "",
                StrUtil.nullToEmpty(declaredType)
        );
        boolean isWebUI = TYPE_WEBUI.equalsIgnoreCase(actualType) || current.hasWebUI();
        if (!isWebUI) {
            return;
        }
        for (File jarFile : listPluginJars()) {
            if (jarFile.getName().equals(currentJar.getName())) {
                continue;
            }
            LoadedPluginJar other = inspectJar(jarFile);
            String otherType = Objects.nonNull(other.info()) ? StrUtil.trim(other.info().getType()) : "";
            if (TYPE_WEBUI.equalsIgnoreCase(otherType) || other.hasWebUI()) {
                FileUtil.del(jarFile);
                log.info("已自动移除旧 WebUI 插件 {}，以启用新 WebUI 插件 {}", jarFile.getName(), currentJar.getName());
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
        File cacheFile = new File(configDir, "plugins.json");

        if (cacheFile.exists()) {
            if (cacheFile.lastModified() < DateUtil.offsetDay(new Date(), -1).getTime()) {
                refresh = true;
            }
        } else {
            refresh = true;
        }

        if (refresh) {
            String pluginsSource = aniRssProperties.getPluginsSource();
            log.info("plugins-source: {}", pluginsSource);
            PluginSource source = HttpReq.get(pluginsSource)
                    .thenFunction(res -> {
                        HttpReq.assertStatus(res);
                        return GsonStatic.fromJson(res.body(), PluginSource.class);
                    });
            Assert.notNull(source, "插件源数据为空");
            JsonWriter.getInstance(cacheFile).writer(source);
            return source;
        }

        return JsonReader.getInstance(cacheFile).toObject(PluginSource.class);
    }

    /**
     * 扫描本地 plugins 目录下的全部 JAR 及其 plugin.json
     */
    private Map<String, PluginInfo> scanLocalPlugins() {
        Map<String, PluginInfo> map = new LinkedHashMap<>();
        for (File jarFile : listPluginJars()) {
            PluginInfo info = readPluginInfo(jarFile);
            if (Objects.isNull(info)) {
                info = new PluginInfo()
                        .setName(FileUtil.mainName(jarFile))
                        .setDescription("本地自定义插件（缺少 plugin.json）");
            }
            if (StrUtil.isBlank(info.getId())) {
                info.setId(FileUtil.mainName(jarFile));
            }
            if (StrUtil.isBlank(info.getFilename())) {
                info.setFilename(jarFile.getName());
            }
            map.put(jarFile.getName(), info);
        }
        return map;
    }

    private static boolean isCompatible(String currentVersion, String minVersion) {
        if (StrUtil.isBlank(minVersion)) {
            return true;
        }
        return VersionComparator.INSTANCE.compare(currentVersion, minVersion) >= 0;
    }

    private void validateFilename(String filename) {
        boolean valid = StrUtil.isNotBlank(filename)
                && !filename.contains("/")
                && !filename.contains("\\")
                && !filename.contains("..")
                && filename.toLowerCase().endsWith(".jar");
        Assert.isTrue(valid, "非法的插件文件名: {}", filename);
    }
}
