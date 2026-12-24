package ani.rss.service;

import ani.rss.commons.FileUtils;
import ani.rss.entity.Ani;
import ani.rss.entity.PlayDetail;
import ani.rss.entity.PlayItem;
import ani.rss.enums.StringEnum;
import ani.rss.util.other.AniUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.XmlUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 番剧播放列表与本地刮削详情聚合服务（纯本地读取，不调用外部接口）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlayService {

    private static final List<String> IMAGE_EXTS = List.of("jpg", "png", "webp", "jpeg");

    private final DownloadService downloadService;

    /**
     * 获取订阅下已下载的视频列表
     */
    public List<PlayItem> getPlayList(Ani query) {
        Ani ani = findAni(query);
        if (Objects.isNull(ani)) {
            return new ArrayList<>();
        }
        String downloadPath = downloadService.getDownloadPath(ani);
        return scanPlayItems(new File(downloadPath));
    }

    /**
     * 获取番剧播放详情（优先读取本地刮削 NFO 与图片，缺失字段回退到订阅数据）
     */
    public PlayDetail getPlayDetail(Ani query) {
        Ani ani = findAni(query);
        if (Objects.isNull(ani)) {
            return null;
        }

        File downloadDir = new File(downloadService.getDownloadPath(ani));
        List<PlayItem> items = scanPlayItems(downloadDir);

        File showDir = resolveShowDir(downloadDir, ani.getOva());
        Element showRoot = readXmlRoot(findShowNfo(showDir, ani.getOva(), items));
        Element seasonRoot = readXmlRoot(new File(downloadDir, "season.nfo"));

        String title = StrUtil.blankToDefault(textOf(showRoot, "title"), ani.getTitle());
        String plot = StrUtil.blankToDefault(textOf(showRoot, "plot"), textOf(seasonRoot, "plot"));
        Double rating = parseDouble(textOf(showRoot, "rating"), ani.getScore());
        Integer year = parseInteger(textOf(showRoot, "year"), DateUtil.year(ani.getReleaseDate()));
        String defaultPremiered = Objects.nonNull(ani.getReleaseDate()) ? DateUtil.formatDate(ani.getReleaseDate()) : "";
        String nfoPremiered = StrUtil.blankToDefault(textOf(showRoot, "premiered"), textOf(showRoot, "releasedate"));
        String premiered = StrUtil.blankToDefault(nfoPremiered, defaultPremiered);
        Integer runtime = parseInteger(textOf(showRoot, "runtime"), null);
        List<String> genres = textsOf(showRoot, "genre");

        int season = ani.getSeason();
        // 本地刮削图片优先，缺失时 poster 回退订阅封面
        File posterFile = findImage(showDir, "poster");
        if (Objects.isNull(posterFile)) {
            posterFile = findImage(downloadDir, String.format("season%02d-poster", season));
        }
        String poster = Objects.nonNull(posterFile) ? FileUtils.getAbsolutePath(posterFile) : ani.getCover();

        File backdropFile = findImage(showDir, "fanart", "fanart1", "backdrop");
        String backdrop = Objects.nonNull(backdropFile) ? FileUtils.getAbsolutePath(backdropFile) : "";

        File logoFile = findImage(showDir, "clearlogo", "logo");
        String logo = Objects.nonNull(logoFile) ? FileUtils.getAbsolutePath(logoFile) : "";

        String defaultSeasonTitle = ani.getOva() ? "剧场版 / OVA" : "第 " + season + " 季";
        String seasonTitle = StrUtil.blankToDefault(textOf(seasonRoot, "title"), defaultSeasonTitle);

        return new PlayDetail()
                .setAni(ani)
                .setTitle(title)
                .setPlot(plot)
                .setRating(rating)
                .setYear(year)
                .setPremiered(premiered)
                .setRuntime(runtime)
                .setSeason(season)
                .setSeasonTitle(seasonTitle)
                .setGenres(genres)
                .setPoster(poster)
                .setBackdrop(backdrop)
                .setLogo(logo)
                .setItems(items)
                .setPlayerInstalled(PluginService.hasPlayerPlugin());
    }

    /**
     * 扫描目录下的已下载视频，并合并同目录的本地刮削 NFO 与缩略图
     */
    public List<PlayItem> scanPlayItems(File dir) {
        List<PlayItem> playItems = new ArrayList<>();
        collectPlayItems(dir, playItems);
        playItems = CollUtil.distinct(playItems, PlayItem::getTitle, false);
        CollUtil.sort(playItems, Comparator.comparingDouble(PlayItem::getEpisode));
        return playItems;
    }

    private void collectPlayItems(File file, List<PlayItem> playItems) {
        if (!file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            for (File child : FileUtils.listFiles(file)) {
                collectPlayItems(child, playItems);
            }
            return;
        }
        // 视频文件小于 20MB 跳过
        if (file.length() < 1024L * 1024 * 20) {
            return;
        }
        String extName = FileUtil.extName(file);
        if (StrUtil.isBlank(extName) || !FileUtils.isVideoFormat(extName)) {
            return;
        }

        String videoFileName = file.getName();
        String mainName = FileUtil.mainName(file);
        PlayItem playItem = new PlayItem()
                .setFilename(FileUtils.getAbsolutePath(file))
                .setName(videoFileName)
                .setTitle(videoFileName)
                .setLastModify(file.lastModified())
                .setEpisode(1.0)
                .setFormatSize(FileUtils.formatSize(file))
                .setExtName(extName);

        boolean matchedEpisode = false;
        if (ReUtil.contains(StringEnum.SEASON_REG, videoFileName)) {
            String title = ReUtil.get(StringEnum.SEASON_REG, videoFileName, 0);
            String episode = ReUtil.get(StringEnum.SEASON_REG, videoFileName, 2);
            playItem.setTitle(title)
                    .setEpisode(Double.parseDouble(episode));
            matchedEpisode = true;
        }

        // 读取同目录单集刮削 NFO 与缩略图
        File parentDir = file.getParentFile();
        Element epRoot = readXmlRoot(new File(parentDir, mainName + ".nfo"));
        if (Objects.nonNull(epRoot)) {
            playItem.setEpisodeTitle(textOf(epRoot, "title"))
                    .setOverview(textOf(epRoot, "plot"))
                    .setAired(textOf(epRoot, "aired"))
                    .setRuntime(textOf(epRoot, "runtime"));
            if (!matchedEpisode) {
                Double nfoEpisode = parseDouble(textOf(epRoot, "episode"), null);
                if (Objects.nonNull(nfoEpisode)) {
                    playItem.setEpisode(nfoEpisode);
                }
            }
        }
        File thumbFile = findImage(parentDir, mainName + "-thumb");
        if (Objects.nonNull(thumbFile)) {
            playItem.setThumb(FileUtils.getAbsolutePath(thumbFile));
        }

        playItems.add(playItem);
    }

    private Ani findAni(Ani query) {
        if (StrUtil.isNotBlank(query.getId())) {
            return AniUtil.ANI_LIST.stream()
                    .filter(it -> query.getId().equals(it.getId()))
                    .findFirst()
                    .orElse(null);
        }
        if (StrUtil.isNotBlank(query.getUrl())) {
            return AniUtil.ANI_LIST.stream()
                    .filter(it -> query.getUrl().equals(it.getUrl()))
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    /**
     * 定位番剧根目录（普通番剧刮削文件通常位于季目录的父目录）
     */
    private File resolveShowDir(File downloadDir, boolean ova) {
        if (ova) {
            return downloadDir;
        }
        if (Objects.nonNull(findFirstExisting(downloadDir, "tvshow.nfo", "movie.nfo"))) {
            return downloadDir;
        }
        File parent = downloadDir.getParentFile();
        if (Objects.nonNull(parent) && parent.exists()) {
            return parent;
        }
        return downloadDir;
    }

    /**
     * 查找主元数据 NFO：优先 tvshow.nfo / movie.nfo，剧场版 / OVA 兼容按最大视频文件命名的 &lt;mainName&gt;.nfo
     */
    private File findShowNfo(File showDir, boolean ova, List<PlayItem> items) {
        File nfo = findFirstExisting(showDir, "tvshow.nfo", "movie.nfo");
        if (Objects.nonNull(nfo) || !ova || CollUtil.isEmpty(items)) {
            return nfo;
        }
        return items.stream()
                .map(it -> new File(it.getFilename()))
                .filter(File::isFile)
                .sorted(Comparator.comparingLong(File::length).reversed())
                .map(video -> new File(video.getParentFile(), FileUtil.mainName(video) + ".nfo"))
                .filter(File::isFile)
                .findFirst()
                .orElse(null);
    }

    private File findFirstExisting(File dir, String... names) {
        if (!dir.isDirectory()) {
            return null;
        }
        for (String name : names) {
            File file = new File(dir, name);
            if (file.isFile()) {
                return file;
            }
        }
        return null;
    }

    private File findImage(File dir, String... baseNames) {
        if (!dir.isDirectory()) {
            return null;
        }
        for (String baseName : baseNames) {
            for (String ext : IMAGE_EXTS) {
                File file = new File(dir, baseName + "." + ext);
                if (file.isFile()) {
                    return file;
                }
            }
        }
        return null;
    }

    private Element readXmlRoot(File nfoFile) {
        if (Objects.isNull(nfoFile) || !nfoFile.isFile()) {
            return null;
        }
        try {
            Document doc = XmlUtil.readXML(nfoFile);
            return XmlUtil.getRootElement(doc);
        } catch (Exception e) {
            log.debug("解析本地 NFO 失败 {}: {}", nfoFile, e.getMessage());
            return null;
        }
    }

    private String textOf(Element root, String tagName) {
        if (Objects.isNull(root)) {
            return "";
        }
        return StrUtil.trimToEmpty(XmlUtil.elementText(root, tagName));
    }

    private List<String> textsOf(Element root, String tagName) {
        if (Objects.isNull(root)) {
            return new ArrayList<>();
        }
        return XmlUtil.getElements(root, tagName).stream()
                .map(Element::getTextContent)
                .map(StrUtil::trimToEmpty)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .toList();
    }

    private Double parseDouble(String raw, Double fallback) {
        if (StrUtil.isBlank(raw) || !NumberUtil.isNumber(raw)) {
            return fallback;
        }
        double value = Double.parseDouble(raw);
        if (value > 0) {
            return value;
        }
        return fallback;
    }

    private Integer parseInteger(String raw, Integer fallback) {
        if (StrUtil.isBlank(raw) || !NumberUtil.isInteger(raw)) {
            return fallback;
        }
        int value = Integer.parseInt(raw);
        if (value > 0) {
            return value;
        }
        return fallback;
    }
}
