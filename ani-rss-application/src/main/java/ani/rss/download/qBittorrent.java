package ani.rss.download;

import ani.rss.commons.ExceptionUtils;
import ani.rss.commons.FileUtils;
import ani.rss.commons.GsonStatic;
import ani.rss.entity.Ani;
import ani.rss.entity.Config;
import ani.rss.entity.Item;
import ani.rss.entity.torrent.TorrentsInfo;
import ani.rss.entity.torrent.qBittorrentTorrentsInfo;
import ani.rss.enums.StringEnum;
import ani.rss.enums.TorrentsStateEnum;
import ani.rss.enums.TorrentsTagEnum;
import ani.rss.service.DownloadService;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.Header;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.google.gson.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * qBittorrent
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class qBittorrent implements BaseDownload {

    private static final Config CONFIG = ConfigUtil.CONFIG;

    private final DownloadService downloadService;


    /**
     * 获取对应任务的文件列表
     *
     * @param torrentsInfo 种子信息
     * @param filter       过滤出视频与字幕
     * @return 文件列表
     */
    public static List<qBittorrentTorrentsInfo.FileEntity> files(TorrentsInfo torrentsInfo, Boolean filter) {
        String hash = torrentsInfo.getHash();

        return getApi("/api/v2/torrents/files")
                .form("hash", hash)
                .thenFunction(res -> {
                    HttpReq.assertStatus(res);
                    List<qBittorrentTorrentsInfo.FileEntity> list = GsonStatic.fromJsonList(res.body(), qBittorrentTorrentsInfo.FileEntity.class);
                    return list.stream()
                            .filter(fileEntity -> {
                                if (!filter) {
                                    return true;
                                }
                                String name = fileEntity.getName();
                                String extName = FileUtil.extName(name);
                                if (StrUtil.isBlank(extName)) {
                                    return false;
                                }
                                extName = extName.toLowerCase();
                                Long size = fileEntity.getSize();
                                if (size < 1) {
                                    return false;
                                }
                                return FileUtils.isVideoFormat(extName) || FileUtils.isSubtitleFormat(extName);
                            })
                            .sorted((fileEntity1, fileEntity2) -> Long.compare(fileEntity2.getSize(), fileEntity1.getSize()))
                            .toList();
                });
    }

    @Override
    public Boolean login(Boolean test, Config config) {
        String host = config.getDownloadToolHost();
        String password = config.getDownloadToolPassword();

        if (StrUtil.isBlank(host) || StrUtil.isBlank(password)) {
            log.warn("qBittorrent 未配置完成");
            return false;
        }

        if (!password.startsWith("qbt_")) {
            log.warn("qBittorrent 未正确配置 ApiKey");
            return false;
        }

        try {
            // 校验当前登录状态
            return HttpReq.post(host + "/api/v2/app/version")
                    .header(Header.AUTHORIZATION, "Bearer " + password)
                    .thenFunction(HttpResponse::isOk);
        } catch (Exception e) {
            String message = ExceptionUtils.getMessage(e);
            log.error("登录 qBittorrent 失败 {}", message);
        }
        return false;
    }

    @Override
    public Boolean download(Ani ani, Item item, String savePath, File torrentFile) {
        String name = item.getReName();
        Boolean qbUseDownloadPath = CONFIG.getQbUseDownloadPath();

        List<String> tags = newTags(ani, item);

        Integer ratioLimit = CONFIG.getRatioLimit();
        Integer seedingTimeLimit = CONFIG.getSeedingTimeLimit();
        Integer inactiveSeedingTimeLimit = CONFIG.getInactiveSeedingTimeLimit();
        Boolean rename = CONFIG.getRename();

        Long upLimit = CONFIG.getUpLimit() * 1024;
        Long dlLimit = CONFIG.getDlLimit() * 1024;

        String qbContentLayout = CONFIG.getQbContentLayout();

        HttpRequest httpRequest = postApi("/api/v2/torrents/add")
                .form("addToTopOfQueue", false)
                .form("autoTMM", false)
                .form("category", TorrentsTagEnum.ANI_RSS.getValue())
                .form("contentLayout", qbContentLayout)
                .form("dlLimit", dlLimit)
                .form("firstLastPiecePrio", false)
                .form("rename", name)
                .form("savepath", savePath)
                .form("sequentialDownload", false)
                .form("skip_checking", false)
                .form("stopCondition", "None")
                .form("upLimit", upLimit)
                .form("useDownloadPath", qbUseDownloadPath)
                .form("tags", CollUtil.join(tags, ","))
                .form("ratioLimit", ratioLimit)
                .form("seedingTimeLimit", seedingTimeLimit)
                .form("inactiveSeedingTimeLimit", inactiveSeedingTimeLimit);

        String extName = FileUtil.extName(torrentFile);
        if ("txt".equals(extName)) {
            httpRequest
                    .form("paused", false)
                    .form("stopped", false)
                    .form("urls", FileUtil.readUtf8String(torrentFile));
        } else {
            if (torrentFile.length() > 0) {
                // 开启了重命名则在重命名后再开始下载
                httpRequest.form("paused", rename)
                        .form("stopped", rename)
                        .form("torrents", torrentFile);
            } else {
                httpRequest
                        .form("paused", false)
                        .form("stopped", false)
                        .form("urls", "magnet:?xt=urn:btih:" + FileUtil.mainName(torrentFile));
            }
        }
        httpRequest.thenFunction(HttpResponse::isOk);

        String hash = FileUtil.mainName(torrentFile);

        for (int i = 0; i < 3; i++) {
            ThreadUtil.sleep(1000 * 10);
            List<TorrentsInfo> torrentsInfos = getTorrentsInfos();
            Optional<TorrentsInfo> optionalTorrentsInfo = torrentsInfos
                    .stream()
                    .filter(torrentsInfo ->
                            torrentsInfo.getHash().equals(hash) ||
                                    torrentsInfo.getName().equals(name)
                    )
                    .findFirst();
            if (optionalTorrentsInfo.isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * 开始下载
     *
     * @param torrentsInfo 种子信息
     * @return 下载是否成功
     */
    public static Boolean start(TorrentsInfo torrentsInfo) {
        return postApi("/api/v2/torrents/start")
                .form("hashes", torrentsInfo.getHash())
                .thenFunction(HttpResponse::isOk);
    }

    @Override
    public List<TorrentsInfo> getTorrentsInfos() {
        String host = CONFIG.getDownloadToolHost();
        String password = CONFIG.getDownloadToolPassword();

        if (StrUtil.isBlank(host) || StrUtil.isBlank(password)) {
            return new ArrayList<>();
        }

        try {
            return fetchTorrents().stream()
                    .filter(qBittorrent::isAniRssTorrent)
                    .map(qBittorrentTorrentsInfo::toTorrentsInfo)
                    .toList();
        } catch (Exception ignored) {
        }
        return new ArrayList<>();
    }

    /** 获取任务快照。完结迁移依赖它区分空列表和查询失败。 */
    private static List<qBittorrentTorrentsInfo> fetchTorrents() {
        return getApi("/api/v2/torrents/info").thenFunction(response -> {
            HttpReq.assertStatus(response);
            return GsonStatic.fromJsonList(response.body(), qBittorrentTorrentsInfo.class);
        });
    }

    /** 识别有 ANI-RSS 标签或分类的下载任务。 */
    private static boolean isAniRssTorrent(qBittorrentTorrentsInfo torrent) {
        String label = TorrentsTagEnum.ANI_RSS.getValue();
        return label.equals(torrent.getCategory()) || StrUtil.split(torrent.getTags(), ",", true, true).contains(label);
    }

    @Override
    public Boolean delete(TorrentsInfo torrentsInfo, Boolean deleteFiles) {
        String name = torrentsInfo.getName();
        String hash = torrentsInfo.getHash();
        try {
            List<qBittorrentTorrentsInfo.FileEntity> files = files(torrentsInfo, false);
            boolean b = postApi("/api/v2/torrents/delete")
                    .form("hashes", hash)
                    .form("deleteFiles", deleteFiles)
                    .thenFunction(HttpResponse::isOk);
            if (!b) {
                return false;
            }

            // 剧场版不用进行残留的文件夹清理
            if (!ReUtil.contains(StringEnum.SEASON_REG, name)) {
                return true;
            }

            String downloadDir = torrentsInfo.getSavePath();

            List<File> dirList = files.stream()
                    .map(qBittorrentTorrentsInfo.FileEntity::getName)
                    .map(File::new)
                    .map(File::getParent)
                    .filter(StrUtil::isNotBlank)
                    .map(s -> downloadDir + "/" + s)
                    .distinct()
                    .map(File::new)
                    .filter(File::exists)
                    .filter(File::isDirectory)
                    .toList();

            Boolean subtitleIndependentFolderEnabled = CONFIG.getSubtitleIndependentFolderEnabled();
            String subtitleIndependentFolderName = CONFIG.getSubtitleIndependentFolderName();

            // 清空剩余文件夹
            for (File file : dirList) {
                if (subtitleIndependentFolderEnabled) {
                    if (subtitleIndependentFolderName.equals(file.getName())) {
                        // 字幕独立文件夹 不进行删除
                        continue;
                    }
                }

                log.info("删除剩余文件夹: {}", file);
                try {
                    FileUtil.del(file);
                } catch (Exception e) {
                    log.info("删除失败: {}", file);
                    log.error(e.getMessage(), e);
                }
            }

            return true;
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            return false;
        }
    }

    @Override
    public Boolean rename(TorrentsInfo torrentsInfo) {
        String reName = torrentsInfo.getName();

        if (StrUtil.isBlank(reName) || !ReUtil.contains(StringEnum.SEASON_REG, reName)) {
            // 剧场版 OR OVA 直接开始任务
            Boolean start = start(torrentsInfo);
            Assert.isTrue(start, "开始任务失败 {}", reName);
            if (start) {
                log.info("开始任务 {}", reName);
            }
            return true;
        }

        String hash = torrentsInfo.getHash();

        Optional<Ani> aniOpt = downloadService.findAniByDownloadPath(torrentsInfo);

        if (aniOpt.isEmpty()) {
            log.error("未能获取番剧对象: {}", torrentsInfo.getName());
            return false;
        }

        Ani ani = aniOpt.get();

        List<String> priorityKeywords = getPriorityKeywords(ani);

        List<qBittorrentTorrentsInfo.FileEntity> files = files(torrentsInfo, true);

        if (!priorityKeywords.isEmpty()) {
            files = files.stream()
                    .sorted(Comparator.comparingInt(file -> {
                        String fileName = file.getName();
                        String mainName = FileUtil.mainName(fileName);
                        int minIndex = Integer.MAX_VALUE;
                        for (int i = 0; i < priorityKeywords.size(); i++) {
                            String priorityKeyword = priorityKeywords.get(i);
                            if (!mainName.contains(priorityKeyword)) {
                                continue;
                            }
                            minIndex = Math.min(minIndex, i);
                        }
                        return minIndex;
                    }))
                    .toList();
        }

        List<String> names = files.stream()
                .map(qBittorrentTorrentsInfo.FileEntity::getName)
                .toList();

        if (files.isEmpty()) {
            log.debug("{} 磁力链接还在获取原数据中", hash);
            return false;
        }

        Boolean subtitleIndependentFolderEnabled = CONFIG.getSubtitleIndependentFolderEnabled();
        String subtitleIndependentFolderName = CONFIG.getSubtitleIndependentFolderName();

        List<String> newNames = new ArrayList<>();

        for (qBittorrentTorrentsInfo.FileEntity fileEntity : files) {
            String name = fileEntity.getName();
            String newPath = getFileReName(name, reName);

            if (
                    FileUtils.isSubtitleFormat(newPath) &&
                            subtitleIndependentFolderEnabled &&
                            StrUtil.isNotBlank(subtitleIndependentFolderName)
            ) {
                // 字幕独立文件夹
                newPath = subtitleIndependentFolderName + "/" + newPath;
            }

            if (names.contains(newPath)) {
                continue;
            }
            if (newNames.contains(newPath)) {
                // 停止不必要的文件下载
                postApi("/api/v2/torrents/filePrio")
                        .form("hash", hash)
                        .form("id", fileEntity.getIndex())
                        .form("priority", 0)
                        .thenFunction(HttpResponse::isOk);
                continue;
            }
            newNames.add(newPath);

            // 文件名未发生改变
            if (name.equals(newPath)) {
                continue;
            }

            log.info("重命名 {} ==> {}", name, newPath);

            Boolean b = postApi("/api/v2/torrents/renameFile")
                    .form("hash", hash)
                    .form("oldPath", name)
                    .form("newPath", newPath)
                    .thenFunction(HttpResponse::isOk);
            Assert.isTrue(b, "重命名失败 {} ==> {}", name, newPath);
        }

        Boolean start = start(torrentsInfo);
        Assert.isTrue(start, "开始任务失败 {}", reName);
        log.info("开始任务 {}", reName);

        if (newNames.isEmpty()) {
            return true;
        }

        // qb重命名具有延迟，等待重命名完成
        for (int i = 0; i < 10; i++) {
            ThreadUtil.sleep(1000);
            names = torrentsInfo.getFilesSupplier().get();
            if (new HashSet<>(names).containsAll(newNames)) {
                return true;
            }
        }

        log.warn("重命名貌似出现了问题？{}", reName);
        return false;
    }

    @Override
    public Boolean addTags(TorrentsInfo torrentsInfo, String tags) {
        String hash = torrentsInfo.getHash();
        return postApi("/api/v2/torrents/addTags")
                .form("hashes", hash)
                .form("tags", tags)
                .thenFunction(res -> {
                    boolean ok = res.isOk();
                    if (!ok) {
                        log.error(res.body());
                    }
                    return ok;
                });
    }

    @Override
    public void updateTrackers(Set<String> trackers) {
        JsonObject preferences = getApi("/api/v2/app/preferences")
                .thenFunction(res -> {
                    int status = res.getStatus();
                    boolean ok = res.isOk();
                    Assert.isTrue(ok, "更新trackers失败 {}", status);
                    String body = res.body();
                    return GsonStatic.fromJson(body, JsonObject.class);
                });

        preferences.addProperty("add_trackers", CollUtil.join(trackers, "\n"));
        preferences.addProperty("add_trackers_enabled", true);

        postApi("/api/v2/app/setPreferences")
                .form("json", GsonStatic.toJson(preferences))
                .then(res -> {
                    if (res.isOk()) {
                        log.info("qBittorrent 更新Trackers完成 共{}条", trackers.size());
                        return;
                    }
                    log.error("qBittorrent 更新Trackers失败 {}", res.getStatus());
                });

    }

    @Override
    public void setSavePath(TorrentsInfo torrentsInfo, String path) {
        postApi("/api/v2/torrents/setAutoManagement")
                .form("hashes", torrentsInfo.getHash())
                .form("enable", false)
                .then(HttpReq::assertStatus);
        postApi("/api/v2/torrents/setSavePath")
                .form("id", torrentsInfo.getHash())
                .form("path", path)
                .then(HttpReq::assertStatus);
    }

    /** 先让 qBittorrent 搬运种子文件，确认下载器状态与磁盘文件一致后才允许处理源目录。 */
    public void moveCompletedTorrents(String oldPath, String newPath) {
        Path source = Path.of(oldPath).toAbsolutePath().normalize();
        Path target = Path.of(newPath).toAbsolutePath().normalize();
        List<qBittorrentTorrentsInfo> torrents = new ArrayList<>();
        Set<Path> torrentFiles = new HashSet<>();
        Set<Path> filesToVerifyAtTarget = new HashSet<>();

        for (qBittorrentTorrentsInfo torrent : fetchTorrents()) {
            Path savePath = torrentPath(torrent.getSavePath());
            Path contentPath = torrentPath(torrent.getContentPath());
            boolean inSource = source.equals(savePath) || (contentPath != null && contentPath.startsWith(source));
            // 重试时，目标目录中已有的任务也可能在源目录留下同名文件。
            boolean inTarget = target.equals(savePath) && isAniRssTorrent(torrent);
            if (!inSource && !inTarget) {
                continue;
            }
            // 同目录中存在其他任务时，保留目录，避免把其文件当成附属文件搬走。
            Assert.isTrue(isAniRssTorrent(torrent) && (source.equals(savePath) || target.equals(savePath)),
                    "源目录仍有其他 qBittorrent 任务: {}", torrent.getName());
            torrents.add(torrent);

            List<qBittorrentTorrentsInfo.FileEntity> files = files(torrent, false);
            Assert.notEmpty(files, "无法确认 qBittorrent 任务文件: {}", torrent.getName());
            for (qBittorrentTorrentsInfo.FileEntity file : files) {
                String name = file.getName();
                Assert.notBlank(name, "qBittorrent 任务包含空文件路径: {}", torrent.getName());
                Path sourceFile = source.resolve(name).normalize();
                Assert.isTrue(sourceFile.startsWith(source) && !sourceFile.equals(source),
                        "qBittorrent 任务文件不在源目录下: {}", name);
                Path relative = source.relativize(sourceFile);
                torrentFiles.add(relative);
                torrentFiles.add(partialFile(relative));
                if (!Files.notExists(sourceFile, LinkOption.NOFOLLOW_LINKS)
                        || !Files.notExists(source.resolve(partialFile(relative)), LinkOption.NOFOLLOW_LINKS)) {
                    filesToVerifyAtTarget.add(relative);
                }
            }
        }

        if (torrents.isEmpty()) {
            return;
        }

        for (qBittorrentTorrentsInfo torrent : torrents) {
            // 重试时，已经排队或正在移动的任务继续由 qBittorrent 处理。
            if (torrent.getState() != TorrentsStateEnum.moving && !target.equals(torrentPath(torrent.getSavePath()))) {
                log.info("修改保存位置 {} ==> {}", torrent.getName(), newPath);
                setSavePath(torrent, newPath);
            }
        }

        // 设置保存位置的响应只确认请求已受理。跨卷复制期间源文件可能仍然存在。
        Set<String> hashes = torrents.stream().map(TorrentsInfo::getHash).collect(Collectors.toSet());
        long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(5);
        do {
            long moved = fetchTorrents().stream()
                    .filter(torrent -> hashes.contains(torrent.getHash()))
                    .filter(torrent -> hasMovedTo(torrent, target))
                    .count();
            if (moved == hashes.size()
                    && torrentFiles.stream().allMatch(relative -> Files.notExists(source.resolve(relative), LinkOption.NOFOLLOW_LINKS))
                    && filesToVerifyAtTarget.stream().allMatch(relative ->
                    Files.exists(target.resolve(relative)) || Files.exists(target.resolve(partialFile(relative))))) {
                return;
            }
            ThreadUtil.sleep(2000);
        } while (!Thread.currentThread().isInterrupted() && System.nanoTime() < deadline);
        throw new IllegalStateException("未能确认 qBittorrent 已完成迁移，保留源目录: " + oldPath);
    }

    /** 获取启用未完成文件后缀时的文件路径。 */
    private static Path partialFile(Path path) {
        return path.resolveSibling(path.getFileName() + ".!qB");
    }

    /** 同时检查配置的保存路径和下载器报告的实际内容位置。 */
    private static boolean hasMovedTo(qBittorrentTorrentsInfo torrent, Path target) {
        Path content = torrentPath(torrent.getContentPath());
        return torrent.getState() != TorrentsStateEnum.moving && target.equals(torrentPath(torrent.getSavePath()))
                && content != null && content.startsWith(target);
    }

    /** 将下载器返回的路径转换成可比较的本地路径。没有元数据时内容路径可能为空。 */
    private static Path torrentPath(String path) {
        return StrUtil.isBlank(path) ? null : Path.of(FileUtils.getAbsolutePath(path)).normalize();
    }

    private static List<String> getPriorityKeywords(Ani ani) {
        Boolean priorityKeywordsEnable = CONFIG.getPriorityKeywordsEnable();
        Boolean customPriorityKeywordsEnable = ani.getCustomPriorityKeywordsEnable();

        if (customPriorityKeywordsEnable) {
            return ani.getCustomPriorityKeywords();
        }

        if (priorityKeywordsEnable) {
            return CONFIG.getPriorityKeywords();
        }

        return new ArrayList<>();
    }

    public static HttpRequest postApi(String path) {
        String downloadToolHost = CONFIG.getDownloadToolHost();
        String downloadToolPassword = CONFIG.getDownloadToolPassword();
        return HttpReq.post(downloadToolHost + path)
                .header(Header.AUTHORIZATION, "Bearer " + downloadToolPassword);
    }

    public static HttpRequest getApi(String path) {
        String downloadToolHost = CONFIG.getDownloadToolHost();
        String downloadToolPassword = CONFIG.getDownloadToolPassword();
        return HttpReq.get(downloadToolHost + path)
                .header(Header.AUTHORIZATION, "Bearer " + downloadToolPassword);
    }

}
