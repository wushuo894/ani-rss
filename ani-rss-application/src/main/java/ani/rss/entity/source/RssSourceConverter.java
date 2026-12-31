package ani.rss.entity.source;

import ani.rss.config.AniRssProperties;
import ani.rss.entity.AniBT;
import ani.rss.entity.AnimeGarden;
import ani.rss.entity.Mikan;
import ani.rss.entity.MikanInfo;
import ani.rss.enums.RssSourceTypeEnum;
import ani.rss.util.other.BgmUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * RSS 数据源统一转换层（将 Mikan / AniBT / AnimeGarden 原始模型转换为统一结构）
 */
public final class RssSourceConverter {

    private static final String BGM_SUBJECT_PREFIX = "https://bgm.tv/subject/";
    private static final String ANIBT_COVER_VARIANT = "/v4/w360.webp";
    private static final Pattern SEASON_PATTERN = Pattern.compile("(\\d{4})[\\s-]*(\\p{L}+)");
    private static final Comparator<RssSourceCatalog.Season> NEWEST_SEASON_FIRST =
            Comparator.comparingInt(RssSourceConverter::seasonOrder).reversed();

    private RssSourceConverter() {
    }

    /**
     * 兼容蜜柑的“2026 春”和 AniBT 的“2026春”等季度值，不改变查询参数。
     */
    private static int seasonOrder(RssSourceCatalog.Season season) {
        Matcher matcher = SEASON_PATTERN.matcher(StrUtil.trimToEmpty(season.getValue()));
        if (!matcher.matches()) {
            return -1;
        }
        // 新番季度从一月冬季开始，无法识别的选项按上游相对顺序排在末尾。
        int quarter = switch (matcher.group(2).toLowerCase(Locale.ROOT)) {
            case "冬", "winter" -> 1;
            case "春", "spring" -> 2;
            case "夏", "summer" -> 3;
            case "秋", "fall", "autumn" -> 4;
            default -> 0;
        };
        return quarter == 0 ? -1 : Integer.parseInt(matcher.group(1)) * 10 + quarter;
    }

    /**
     * 将 Mikan 原始番剧目录转换为统一目录结构
     */
    public static RssSourceCatalog fromMikan(Mikan mikan) {
        RssSourceCatalog catalog = new RssSourceCatalog()
                .setSource(RssSourceTypeEnum.MIKAN.getCode())
                .setRssType(RssSourceTypeEnum.MIKAN.getRssType());
        if (Objects.isNull(mikan)) {
            return catalog;
        }

        List<RssSourceCatalog.Season> seasons = CollUtil.emptyIfNull(mikan.getSeasons())
                .stream()
                .map(s -> new RssSourceCatalog.Season()
                        .setValue(s.getSeasonLabel())
                        .setLabel(s.getSeasonLabel())
                        .setYear(s.getYear())
                        .setSeason(s.getSeason())
                        .setSelected(Boolean.TRUE.equals(s.getSelect())))
                .sorted(NEWEST_SEASON_FIRST)
                .toList();

        String currentSeason = seasons.stream()
                .filter(RssSourceCatalog.Season::getSelected)
                .map(RssSourceCatalog.Season::getValue)
                .findFirst()
                .orElse("");

        List<RssSourceCatalog.Week> weeks = CollUtil.emptyIfNull(mikan.getWeeks())
                .stream()
                .map(w -> {
                    List<RssSourceCatalog.AnimeItem> items = CollUtil.emptyIfNull(w.getItems())
                            .stream()
                            .map(RssSourceConverter::fromMikanInfo)
                            .toList();
                    return new RssSourceCatalog.Week()
                            .setWeekLabel(w.getWeekLabel())
                            .setItems(items);
                })
                .toList();

        int total = Objects.nonNull(mikan.getTotalItem())
                ? mikan.getTotalItem()
                : countTotalItems(weeks);

        return catalog
                .setCurrentSeason(currentSeason)
                .setSeasons(seasons)
                .setWeeks(weeks)
                .setTotalItem(total);
    }

    private static RssSourceCatalog.AnimeItem fromMikanInfo(MikanInfo info) {
        String bgmId = StrUtil.blankToDefault(info.getBgmId(), "");
        String bgmUrl = StrUtil.isNotBlank(info.getBgmUrl())
                ? info.getBgmUrl()
                : buildBgmUrl(bgmId);
        return new RssSourceCatalog.AnimeItem()
                .setId(info.getUrl())
                .setBgmId(bgmId)
                .setBgmUrl(bgmUrl)
                .setUrl(info.getUrl())
                .setTitle(info.getTitle())
                .setCover(info.getCover())
                .setScore(Optional.ofNullable(info.getScore()).orElse(0.0))
                .setExists(Boolean.TRUE.equals(info.getExists()));
    }

    /**
     * 将 Mikan 原始字幕组列表转换为统一字幕组结构
     */
    public static List<RssSourceGroup> fromMikanGroups(List<Mikan.Group> groups) {
        if (CollUtil.isEmpty(groups)) {
            return Collections.emptyList();
        }
        return groups.stream()
                .map(g -> {
                    String rss = g.getRss();
                    String bgmUrl = StrUtil.blankToDefault(g.getBgmUrl(), "");
                    String bgmId = StrUtil.isNotBlank(bgmUrl) ? BgmUtil.getSubjectId(bgmUrl) : "";
                    String id = StrUtil.isNotBlank(g.getSubgroupId())
                            ? g.getSubgroupId()
                            : extractQueryParam(rss, "subgroupid");
                    String bangumiId = extractQueryParam(rss, "bangumiId");
                    String animeKey = StrUtil.blankToDefault(bangumiId, StrUtil.blankToDefault(bgmId, rss));

                    List<RssSourceItem> items = CollUtil.emptyIfNull(g.getItems())
                            .stream()
                            .map(it -> new RssSourceItem()
                                    .setTitle(it.getTitle())
                                    .setMagnet(it.getMagnet())
                                    .setTorrent(it.getTorrent())
                                    .setSize(it.getSize())
                                    .setFormatSize(it.getFormatSize())
                                    .setPublishedAt(it.getCreatedAt())
                                    .normalizeSize())
                            .toList();

                    Date lastUpdatedAt = items.stream()
                            .map(RssSourceItem::getPublishedAt)
                            .filter(Objects::nonNull)
                            .max(Date::compareTo)
                            .orElse(null);

                    return new RssSourceGroup()
                            .setId(id)
                            .setName(g.getLabel())
                            .setRss(rss)
                            .setBgmId(bgmId)
                            .setBgmUrl(bgmUrl)
                            .setAnimeKey(animeKey)
                            .setUpdateDay(g.getUpdateDay())
                            .setLastUpdatedAt(lastUpdatedAt)
                            .setItems(items)
                            .setGroupRegex(g.getGroupRegex());
                })
                .toList();
    }

    /**
     * 将 AniBT 原始番剧目录转换为统一目录结构
     */
    public static RssSourceCatalog fromAniBT(AniBT aniBT) {
        RssSourceCatalog catalog = new RssSourceCatalog()
                .setSource(RssSourceTypeEnum.ANIBT.getCode())
                .setRssType(RssSourceTypeEnum.ANIBT.getRssType());
        if (Objects.isNull(aniBT)) {
            return catalog;
        }

        String currentSeason = StrUtil.blankToDefault(aniBT.getRequestedSeason(), aniBT.getCurrentSeason());
        List<RssSourceCatalog.Season> seasons = CollUtil.emptyIfNull(aniBT.getAvailableSeasons())
                .stream()
                .map(s -> new RssSourceCatalog.Season()
                        .setValue(s)
                        .setLabel(s)
                        .setSelected(Objects.equals(s, currentSeason)))
                .sorted(NEWEST_SEASON_FIRST)
                .toList();

        List<RssSourceCatalog.Week> weeks = CollUtil.emptyIfNull(aniBT.getByWeekday())
                .stream()
                .map(w -> {
                    List<RssSourceCatalog.AnimeItem> items = CollUtil.emptyIfNull(w.getAnimes())
                            .stream()
                            .map(RssSourceConverter::fromAniBTAnime)
                            .toList();
                    return new RssSourceCatalog.Week()
                            .setWeekLabel(w.getWeekdayLabel())
                            .setItems(items);
                })
                .toList();

        return catalog
                .setCurrentSeason(currentSeason)
                .setSeasons(seasons)
                .setWeeks(weeks)
                .setTotalItem(countTotalItems(weeks));
    }

    private static RssSourceCatalog.AnimeItem fromAniBTAnime(AniBT.Anime anime) {
        String bgmId = StrUtil.blankToDefault(anime.getBgmId(), "");
        AniBT.Title titleObj = anime.getTitle();
        String title = "";
        if (Objects.nonNull(titleObj)) {
            title = StrUtil.blankToDefault(
                    titleObj.getPrimary(),
                    StrUtil.blankToDefault(titleObj.getChinese(), titleObj.getRomaji())
            );
        }
        String aniBtHost = AniRssProperties.current().getSources().getAnibt().normalizedHost();
        return new RssSourceCatalog.AnimeItem()
                .setId(bgmId)
                .setBgmId(bgmId)
                .setBgmUrl(buildBgmUrl(bgmId))
                .setUrl(StrUtil.isNotBlank(bgmId) ? aniBtHost + "/anime/" + bgmId : "")
                .setTitle(title)
                .setCover(aniBTCoverUrl(anime.getCover()))
                .setScore(Optional.ofNullable(anime.getRating()).orElse(0.0))
                .setExists(Boolean.TRUE.equals(anime.getExists()));
    }

    // 改用官网海报的 360 宽缩放版本，原图过大导致缩小后断图
    private static String aniBTCoverUrl(String cover) {
        if (StrUtil.isBlank(cover) || cover.endsWith(ANIBT_COVER_VARIANT)) {
            return cover;
        }
        String path = StrUtil.subBefore(cover, "?", false);
        String query = cover.substring(path.length());
        String fileName = StrUtil.subAfter(path, "/", true);
        if (StrUtil.isBlank(fileName)) {
            return cover;
        }
        String scaled = StrUtil.subBefore(fileName, ".", true) + ANIBT_COVER_VARIANT;
        return path.replace(fileName, scaled) + query;
    }

    /**
     * 将 AniBT 原始字幕组列表转换为统一字幕组结构
     */
    public static List<RssSourceGroup> fromAniBTGroups(List<AniBT.Group> groups) {
        if (CollUtil.isEmpty(groups)) {
            return Collections.emptyList();
        }
        return groups.stream()
                .map(g -> {
                    String bgmId = StrUtil.blankToDefault(g.getBgmId(), "");
                    List<RssSourceItem> items = CollUtil.emptyIfNull(g.getItems())
                            .stream()
                            .map(it -> new RssSourceItem()
                                    .setTitle(it.getTitle())
                                    .setMagnet(it.getMagnet())
                                    .setSize(it.getSize())
                                    .setFormatSize(it.getFormatSize())
                                    .setPublishedAt(epochToDate(it.getPublishedAt()))
                                    .normalizeSize())
                            .toList();

                    return new RssSourceGroup()
                            .setId(g.getGroupId())
                            .setName(g.getName())
                            .setRss(g.getRss())
                            .setBgmId(bgmId)
                            .setBgmUrl(buildBgmUrl(bgmId))
                            .setAnimeKey(StrUtil.blankToDefault(bgmId, g.getRss()))
                            .setLastUpdatedAt(epochToDate(g.getLastUpdatedAt()))
                            .setItems(items)
                            .setGroupRegex(g.getGroupRegex());
                })
                .toList();
    }

    /**
     * 将 AnimeGarden 原始星期番剧列表转换为统一目录结构
     */
    public static RssSourceCatalog fromAnimeGarden(List<AnimeGarden.Week> weekList) {
        RssSourceCatalog catalog = new RssSourceCatalog()
                .setSource(RssSourceTypeEnum.ANIME_GARDEN.getCode())
                .setRssType(RssSourceTypeEnum.ANIME_GARDEN.getRssType())
                .setCurrentSeason("")
                .setSeasons(Collections.emptyList());
        if (CollUtil.isEmpty(weekList)) {
            return catalog;
        }

        List<RssSourceCatalog.Week> weeks = weekList.stream()
                .map(w -> {
                    List<RssSourceCatalog.AnimeItem> items = CollUtil.emptyIfNull(w.getSubjects())
                            .stream()
                            .map(RssSourceConverter::fromAnimeGardenSubject)
                            .toList();
                    return new RssSourceCatalog.Week()
                            .setWeekLabel(w.getWeekLabel())
                            .setItems(items);
                })
                .toList();

        return catalog
                .setWeeks(weeks)
                .setTotalItem(countTotalItems(weeks));
    }

    private static RssSourceCatalog.AnimeItem fromAnimeGardenSubject(AnimeGarden.Subject subject) {
        String id = StrUtil.blankToDefault(subject.getId(), "");
        String agWebHost = AniRssProperties.current().getSources().getAnimeGarden().normalizedWebHost();
        return new RssSourceCatalog.AnimeItem()
                .setId(id)
                .setBgmId(id)
                .setBgmUrl(buildBgmUrl(id))
                .setUrl(StrUtil.isNotBlank(id) ? agWebHost + "/subject/" + id : "")
                .setTitle(subject.getName())
                .setCover(subject.getCover())
                .setScore(Optional.ofNullable(subject.getScore()).orElse(0.0))
                .setExists(Boolean.TRUE.equals(subject.getExists()));
    }

    /**
     * 将 AnimeGarden 原始字幕组列表转换为统一字幕组结构
     */
    public static List<RssSourceGroup> fromAnimeGardenGroups(List<AnimeGarden.Group> groups) {
        if (CollUtil.isEmpty(groups)) {
            return Collections.emptyList();
        }
        return groups.stream()
                .map(g -> {
                    String bgmId = StrUtil.blankToDefault(g.getBgmId(), "");
                    List<RssSourceItem> items = CollUtil.emptyIfNull(g.getItems())
                            .stream()
                            .map(it -> new RssSourceItem()
                                    .setTitle(it.getTitle())
                                    .setMagnet(it.getMagnet())
                                    .setSize(it.getSize())
                                    .setFormatSize(it.getFormatSize())
                                    .setPublishedAt(it.getCreatedAt())
                                    .normalizeSize())
                            .toList();

                    return new RssSourceGroup()
                            .setId(g.getId())
                            .setName(g.getName())
                            .setRss(g.getRss())
                            .setBgmId(bgmId)
                            .setBgmUrl(buildBgmUrl(bgmId))
                            .setAnimeKey(StrUtil.blankToDefault(bgmId, g.getRss()))
                            .setLastUpdatedAt(g.getLastUpdatedAt())
                            .setItems(items)
                            .setGroupRegex(g.getGroupRegex());
                })
                .toList();
    }

    private static int countTotalItems(List<RssSourceCatalog.Week> weeks) {
        return weeks.stream()
                .mapToInt(w -> CollUtil.size(w.getItems()))
                .sum();
    }

    private static String buildBgmUrl(String bgmId) {
        return StrUtil.isNotBlank(bgmId) ? BGM_SUBJECT_PREFIX + bgmId : "";
    }

    /**
     * 将秒级或毫秒级时间戳转换为 Date
     */
    static Date epochToDate(Long timestamp) {
        if (Objects.isNull(timestamp) || timestamp <= 0) {
            return null;
        }
        long millis = timestamp < 1_000_000_000_000L ? timestamp * 1000L : timestamp;
        return new Date(millis);
    }

    private static String extractQueryParam(String url, String key) {
        if (StrUtil.isBlank(url)) {
            return "";
        }
        Map<String, String> params = HttpUtil.decodeParamMap(url, StandardCharsets.UTF_8);
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (key.equalsIgnoreCase(entry.getKey())) {
                return StrUtil.blankToDefault(entry.getValue(), "");
            }
        }
        return "";
    }
}
