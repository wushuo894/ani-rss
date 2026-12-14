package ani.rss.service;

import ani.rss.commons.FileUtils;
import ani.rss.download.qBittorrent;
import ani.rss.entity.Ani;
import ani.rss.entity.CollectionInfo;
import ani.rss.entity.Config;
import ani.rss.entity.Item;
import ani.rss.entity.torrent.TorrentsInfo;
import ani.rss.entity.torrent.qBittorrentTorrentsInfo;
import ani.rss.enums.StringEnum;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.*;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CollectionService {

    private static final Config CONFIG = ConfigUtil.CONFIG;

    /**
     * 开始下载合集
     *
     * @param collectionInfo 合集信息
     */
    public void startCollection(CollectionInfo collectionInfo) {
        File tempFile = FileUtil.createTempFile();
        try {
            Base64.decodeToFile(collectionInfo.getTorrent(), tempFile);
            startCollection(collectionInfo, tempFile);
        } finally {
            FileUtil.del(tempFile);
        }
    }

    private void startCollection(CollectionInfo collectionInfo, File tempFile) {
        TorrentMetadata torrentFile;
        try {
            torrentFile = TorrentMetadata.from(tempFile);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        Ani ani = collectionInfo.getAni();
        String title = ani.getTitle();
        String subgroup = ani.getSubgroup();
        String downloadPath = ani.getCustomDownloadPathTemplate();

        String name = StrFormatter.format("[{}] {} 第{}季", subgroup, title, ani.getSeason());
        var downloader = TorrentUtil.getDownload(CONFIG.getDownloadToolType());
        if (downloader.supportsCollections()) {
            Assert.isTrue(TorrentUtil.login(), "下载器登录失败");
            try {
                downloader.downloadCollection(name, tempFile, downloadPath, preview(collectionInfo),
                        List.of("ANI-RSS合集下载", subgroup), ani);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            return;
        }
        download(name, tempFile, downloadPath, List.of("ANI-RSS合集下载", subgroup));

        TorrentsInfo torrentsInfo = new TorrentsInfo()
                .setHash(torrentFile.getHash());

        List<qBittorrentTorrentsInfo.FileEntity> files = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ThreadUtil.sleep(500);
            try {
                files.addAll(qBittorrent.files(torrentsInfo, false));
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
            if (!files.isEmpty()) {
                // 添加下载完成
                break;
            }
        }

        Map<String, String> reNameMap = preview(collectionInfo)
                .stream()
                .map(item -> {
                    Optional<qBittorrentTorrentsInfo.FileEntity> fileEntity = files.stream()
                            .filter(f -> new File(f.getName()).getName().equals(new File(item.getTitle()).getName()))
                            .filter(f -> f.getSize().longValue() == item.getLength())
                            .findFirst();
                    if (fileEntity.isEmpty()) {
                        return null;
                    }
                    String oldPath = fileEntity.get().getName();
                    return item.setTitle(oldPath);
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(
                        Item::getTitle,
                        Item::getReName
                ));

        for (int i = 0; i < 30; i++) {
            for (qBittorrentTorrentsInfo.FileEntity file : files) {
                String oldPath = file.getName();
                String newPath = reNameMap.get(oldPath);

                if (!reNameMap.containsKey(oldPath)) {
                    if (!reNameMap.containsValue(oldPath) && file.getPriority() > 0) {
                        qBittorrent.postApi("/api/v2/torrents/filePrio")
                                .form("hash", torrentFile.getHash())
                                .form("id", file.getIndex())
                                .form("priority", 0)
                                .thenFunction(HttpResponse::isOk);
                    }
                    continue;
                }
                log.info("重命名 {} ==> {}", oldPath, newPath);
                qBittorrent.postApi("/api/v2/torrents/renameFile")
                        .form("hash", torrentFile.getHash())
                        .form("oldPath", oldPath)
                        .form("newPath", newPath)
                        .thenFunction(HttpResponse::isOk);
            }
            files.clear();
            files.addAll(qBittorrent.files(torrentsInfo, false));

            if (CollUtil.containsAll(files.stream()
                    .map(qBittorrentTorrentsInfo.FileEntity::getName)
                    .toList(), reNameMap.values())) {
                // 所有命名已完成
                break;
            }
            // 命名有遗漏 继续
            ThreadUtil.sleep(1000);
        }

        qBittorrent.start(torrentsInfo);
    }

    /**
     * 合集预览
     *
     * @param collectionInfo 合集信息
     * @return 预览的条目列表
     */
    public List<Item> previewCollection(CollectionInfo collectionInfo) {
        List<Item> preview = preview(collectionInfo);
        return CollUtil.sort(new ArrayList<>(preview), Comparator.comparingDouble(it -> {
            Double episode = it.getEpisode();
            return ObjectUtil.defaultIfNull(episode, 0.0);
        }));
    }

    /**
     * 获取合集字幕组
     *
     * @param collectionInfo 合集信息
     * @return 字幕组名称
     */
    public String getCollectionSubgroup(CollectionInfo collectionInfo) {
        List<Item> items = previewCollection(collectionInfo);
        return ItemsUtil.getSubgroup(items);
    }

    /**
     * 下载
     *
     * @param name        任务名称
     * @param torrentFile 种子
     * @param savePath    保存位置
     * @param tags        标签
     */
    public void download(String name, File torrentFile, String savePath, List<String> tags) {
        String download = CONFIG.getDownloadToolType();
        Assert.isTrue("qBittorrent".equals(download), "该下载器不支持合集下载");

        Assert.isTrue(TorrentUtil.login(), "下载器登录失败");

        Integer ratioLimit = CONFIG.getRatioLimit();
        Integer seedingTimeLimit = CONFIG.getSeedingTimeLimit();
        Integer inactiveSeedingTimeLimit = CONFIG.getInactiveSeedingTimeLimit();

        Long upLimit = CONFIG.getUpLimit() * 1024;
        Long dlLimit = CONFIG.getDlLimit() * 1024;

        Boolean qbUseDownloadPath = CONFIG.getQbUseDownloadPath();

        String qbContentLayout = CONFIG.getQbContentLayout();

        qBittorrent.postApi("/api/v2/torrents/add")
                .form("torrents", torrentFile)
                .form("addToTopOfQueue", false)
                .form("autoTMM", false)
                .form("category", "")
                .form("contentLayout", qbContentLayout)
                .form("dlLimit", dlLimit)
                .form("firstLastPiecePrio", false)
                .form("paused", true)
                .form("stopped", true)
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
                .form("inactiveSeedingTimeLimit", inactiveSeedingTimeLimit)
                .then(HttpReq::assertStatus);
    }

    /**
     * 预览
     *
     * @param collectionInfo 合集信息
     * @return 项目列表
     */
    public List<Item> preview(CollectionInfo collectionInfo) {
        File tempFile = FileUtil.createTempFile();
        try {
            Base64.decodeToFile(collectionInfo.getTorrent(), tempFile);
            return preview(collectionInfo, tempFile);
        } finally {
            FileUtil.del(tempFile);
        }
    }

    private List<Item> preview(CollectionInfo collectionInfo, File tempFile) {
        TorrentMetadata torrentFile;
        try {
            torrentFile = TorrentMetadata.from(tempFile);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        Ani ani = collectionInfo.getAni();
        long[] lengths = torrentFile.getLengths();
        AtomicInteger index = new AtomicInteger(0);

        List<String> match = ani.getMatch();
        List<String> exclude = ani.getExclude();
        Boolean globalExclude = ani.getGlobalExclude();
        List<String> globalExcludeList = CONFIG.getExclude();

        Function<String, String> map = s -> {
            String subgroup = ReUtil.get(StringEnum.SUBGROUP_REG_STR, s, 1);
            if (StrUtil.isBlank(subgroup)) {
                return s;
            }
            if (subgroup.equals(ani.getSubgroup())) {
                return ReUtil.get(StringEnum.SUBGROUP_REG_STR, s, 2);
            }
            return "";
        };

        return Arrays.stream(torrentFile.getFilenames())
                .map(name -> {
                    name = ReUtil.replaceAll(name, "[\\\\/]$", "");
                    name = name.replace("\\", "/");
                    Item item = new Item();
                    return item.setTitle(name)
                            .setLength(lengths[index.getAndIncrement()]);
                })
                .filter(item -> {
                    String name = item.getTitle();

                    if (name.startsWith("_____padding_file_") && name.contains("BitComet")) {
                        return false;
                    }

                    // 排除
                    if (!exclude.isEmpty()) {
                        if (exclude.stream().map(map).filter(StrUtil::isNotBlank).anyMatch(s -> ReUtil.contains(s, name))) {
                            return false;
                        }
                    }

                    // 匹配
                    if (!match.isEmpty()) {
                        if (match.stream().map(map).filter(StrUtil::isNotBlank).anyMatch(s -> !ReUtil.contains(s, name))) {
                            return false;
                        }
                    }

                    // 全局排除
                    if (globalExclude) {
                        return globalExcludeList.stream().map(map).filter(StrUtil::isNotBlank).noneMatch(s -> ReUtil.contains(s, name));
                    }
                    return true;
                })
                .map(item -> {
                    long length = item.getLength();

                    String formatSize = FileUtils.formatSize(length, true);

                    item
                            .setFormatSize(formatSize)
                            .setSubgroup(ani.getSubgroup());

                    RenameUtil.rename(ani, item);

                    String reName = item.getReName();

                    if (StrUtil.isBlank(reName)) {
                        return null;
                    }

                    String title = item.getTitle();

                    String extName = FileUtil.extName(title);

                    if (FileUtils.isSubtitleFormat(extName)) {
                        String lang = FileUtil.extName(FileUtil.mainName(title));
                        if (StrUtil.isNotBlank(lang)) {
                            reName += "." + lang;
                        }
                    }

                    reName = reName + "." + extName;

                    return item.setReName(reName)
                            .setLength(length);
                })
                .filter(Objects::nonNull)
                .toList();
    }

}
