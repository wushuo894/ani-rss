package ani.rss.service;

import ani.rss.commons.GsonStatic;
import ani.rss.commons.MavenUtils;
import ani.rss.config.AniRssProperties;
import ani.rss.entity.PluginInfo;
import ani.rss.entity.PluginSource;
import ani.rss.entity.UpdateInfo;
import ani.rss.handle.JsonReader;
import ani.rss.handle.JsonWriter;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.comparator.VersionComparator;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.InputStream;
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

    private final AniRssProperties aniRssProperties;
    private final GithubService githubService;

    /**
     * 获取插件存放目录
     */
    public static File getPluginsDir() {
        return FileUtil.file(ConfigUtil.getConfigDir(), "plugins");
    }

    /**
     * 读取插件 JAR 根目录中的 plugin.json 元信息
     */
    public static PluginInfo readPluginInfo(File jarFile) {
        if (Objects.isNull(jarFile) || !jarFile.isFile()) {
            return null;
        }
        try (ZipFile zipFile = new ZipFile(jarFile)) {
            ZipEntry entry = zipFile.getEntry("plugin.json");
            if (Objects.isNull(entry)) {
                return null;
            }
            try (InputStream in = zipFile.getInputStream(entry)) {
                String json = IoUtil.read(in, StandardCharsets.UTF_8);
                return GsonStatic.fromJson(json, PluginInfo.class);
            }
        } catch (Exception e) {
            log.warn("读取插件 {} 的 plugin.json 失败: {}", jarFile.getName(), e.getMessage());
            return null;
        }
    }

    /**
     * 扫描 plugins 目录下兼容当前版本的 WebUI 插件（JAR 内包含 META-INF/resources/）
     *
     * @return Spring MVC 可直接挂载的 jar:file:.../META-INF/resources/ 资源路径列表
     */
    public static List<String> listWebUIResourceLocations() {
        File pluginsDir = getPluginsDir();
        if (!FileUtil.isDirectory(pluginsDir)) {
            return Collections.emptyList();
        }
        List<File> jarFiles = FileUtil.loopFiles(pluginsDir, f -> "jar".equalsIgnoreCase(FileUtil.extName(f)));
        if (CollUtil.isEmpty(jarFiles)) {
            return Collections.emptyList();
        }

        String currentVersion = "";
        try {
            currentVersion = MavenUtils.getVersion();
        } catch (Exception ignored) {
        }

        List<String> locations = new ArrayList<>();
        for (File jarFile : jarFiles) {
            PluginInfo info = readPluginInfo(jarFile);
            if (Objects.nonNull(info)
                    && StrUtil.isNotBlank(currentVersion)
                    && StrUtil.isNotBlank(info.getMinVersion())
                    && VersionComparator.INSTANCE.compare(currentVersion, info.getMinVersion()) < 0) {
                continue;
            }
            if (!hasWebUIResources(jarFile)) {
                continue;
            }
            String location = "jar:" + jarFile.toURI() + "!/META-INF/resources/";
            locations.add(location);
            log.info("加载 WebUI 插件 {} ({})",
                    Objects.nonNull(info) ? StrUtil.blankToDefault(info.getName(), jarFile.getName()) : jarFile.getName(),
                    jarFile.getName());
        }
        return locations;
    }

    /**
     * 判断插件 JAR 内是否包含 WebUI 静态资源（META-INF/resources/）
     */
    private static boolean hasWebUIResources(File jarFile) {
        try (ZipFile zipFile = new ZipFile(jarFile)) {
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.startsWith("META-INF/resources/") && !entry.isDirectory()) {
                    return true;
                }
            }
        } catch (Exception e) {
            log.warn("检查插件 {} 的 WebUI 资源失败: {}", jarFile.getName(), e.getMessage());
        }
        return false;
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

        Assert.isTrue(StrUtil.isNotBlank(owner) && StrUtil.isNotBlank(repo), "插件缺少 GitHub 仓库信息");
        validateFilename(filename);

        String currentAniVersion = MavenUtils.getVersion();
        Assert.isTrue(isCompatible(currentAniVersion, plugin.getMinVersion()),
                "当前 ani-rss 版本（{}）低于插件最低要求（{}）", currentAniVersion, plugin.getMinVersion());

        UpdateInfo updateInfo = githubService.getUpdateInfo(owner, repo, filename, "0.0.0");
        Assert.isTrue(Objects.nonNull(updateInfo) && StrUtil.isNotBlank(updateInfo.getDownloadUrl()),
                "未在 GitHub Release 中找到附件 {}", filename);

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
            log.info("插件 {} 上传完成，重启后生效", originalFilename);
        } finally {
            FileUtil.del(tempFile);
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
        File cacheFile = new File(configDir, "plugins-source.json");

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
        File pluginsDir = getPluginsDir();
        if (!FileUtil.isDirectory(pluginsDir)) {
            return map;
        }
        List<File> jarFiles = FileUtil.loopFiles(pluginsDir, f -> "jar".equalsIgnoreCase(FileUtil.extName(f)));
        for (File jarFile : jarFiles) {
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

    private boolean isCompatible(String currentVersion, String minVersion) {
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
