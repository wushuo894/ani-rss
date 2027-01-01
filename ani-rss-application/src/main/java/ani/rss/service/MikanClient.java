package ani.rss.service;

import ani.rss.commons.GsonStatic;
import ani.rss.comparator.WeekComparator;
import ani.rss.entity.Mikan;
import ani.rss.entity.MikanInfo;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.BgmUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 蜜柑公开 API v1 客户端。只有按番名搜索仍使用网页的相关推荐。
 */
final class MikanClient {
    static final ZoneId SITE_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter API_TIME = DateTimeFormatter.ISO_DATE_TIME.withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter UPDATE_DAY = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(SITE_ZONE);

    private final String host;
    private final String bangumiApi;

    /** 单次查询的所有请求和站内链接使用同一个配置地址。 */
    MikanClient(String host) {
        this.host = host;
        this.bangumiApi = host + "/api/v1/bangumi";
    }

    /** 季度目录一次返回全部番剧，详情额外提供 Bangumi 链接和字幕组。 */
    private record Catalog(List<Bangumi> items) {}

    private record Bangumi(String id, String title, String coverUrl, String type, String dayOfWeek,
                           String updatedAt, String bangumiUrl, List<SubtitleGroup> subtitleGroups) {
        /** 季度接口通常省略字幕组列表，用最近一次资源发布时间判断，避免逐部查询详情。 */
        boolean hasSubtitleGroups() {
            return subtitleGroups != null ? !subtitleGroups.isEmpty() : StrUtil.isNotBlank(updatedAt);
        }
    }

    private record SubtitleGroup(String id, String name, String latestPublishedAt) {}

    /** 资源接口的 bangumiUrl 指向蜜柑站内，不能用作 Bangumi 条目链接。 */
    private record EpisodePage(int page, boolean hasMore, List<Episode> items) {}

    private record Episode(String subtitleGroupId, String subtitleGroupName, String title, String size,
                           String publishedAt, String magnetUrl, String torrentUrl) {}

    /** 先校验 HTTP 状态，避免将上游错误响应当作空目录。 */
    private static <T> T read(HttpRequest request, Class<T> type) {
        return request.thenFunction(response -> {
            HttpReq.assertStatus(response);
            return GsonStatic.fromJson(response.body(), type);
        });
    }

    /** 兼容目录返回的详情页 URL 和纯数字 ID，只用编号构造 API 请求。 */
    static String bangumiId(String value) {
        String id = ReUtil.get("(?:^|/Home/Bangumi/)([1-9]\\d*)/?(?:[?#].*)?$", value, 1);
        return Assert.notBlank(id, "蜜柑番剧编号无效");
    }

    /** 站内资源可能是相对路径或指向主站的 HTTP 绝对地址，保留用户配置的协议和反代路径。 */
    private String siteUrl(String url) {
        if (StrUtil.isBlank(url)) {
            return "";
        }
        String path = url.replaceFirst("(?i)^(?:https?:)?//[^/]+", "");
        return host + StrUtil.addPrefixIfNot(path, "/");
    }

    /** 统一目录、详情和搜索的番剧凭证，并沿用原有海报尺寸。 */
    private MikanInfo toInfo(String id, String title, String coverUrl) {
        String cover = siteUrl(coverUrl);
        if (StrUtil.isNotBlank(cover)) {
            cover = StrUtil.subBefore(cover, "?", false) + "?width=460&height=640&format=webp";
        }
        return new MikanInfo()
                .setTitle(title)
                .setCover(cover)
                .setUrl(host + "/Home/Bangumi/" + id)
                .setScore(0.0)
                .setExists(false);
    }

    /** 按放送日分组，剧场版和 OVA 仍使用独立页签。 */
    List<Mikan.Week> listSeason(Mikan.Season season) {
        Catalog catalog = read(HttpReq.get(bangumiApi)
                .form("year", season.getYear())
                .form("season", season.getSeason()), Catalog.class);

        Map<String, Mikan.Week> weeks = new LinkedHashMap<>();
        for (Bangumi item : catalog.items()) {
            // 分组前过滤，避免留下没有番剧的星期页签。
            if (!item.hasSubtitleGroups()) {
                continue;
            }
            String label = switch (item.type()) {
                case "剧场版", "OVA" -> item.type();
                case null, default -> StrUtil.blankToDefault(item.dayOfWeek(), "其他");
            };
            Mikan.Week week = weeks.computeIfAbsent(label, key ->
                    new Mikan.Week().setWeekLabel(key).setItems(new ArrayList<>()));
            week.getItems().add(toInfo(item.id(), item.title(), item.coverUrl()));
        }
        return weeks.values().stream()
                .sorted(Comparator.comparing(Mikan.Week::getWeekLabel, new WeekComparator()))
                .toList();
    }

    /** API 搜索按资源分页且有条数上限，直接读取网页的番剧卡片以免遗漏同名系列。 */
    List<MikanInfo> searchTitles(String keyword) {
        Document document = HttpReq.get(host + "/Home/Search")
                .form("searchstr", keyword)
                .thenFunction(response -> {
                    HttpReq.assertStatus(response);
                    return Jsoup.parse(response.body());
                });
        Map<String, MikanInfo> results = new LinkedHashMap<>();
        // 排除新版页面标记为暂无作品的卡片，兼容旧版镜像的搜索列表。
        for (Element card : document.select(".yz-search__bangumi .yz-card:not(.yz-card--none), .an-ul li")) {
            Element link = card.selectFirst("a[href*=/Home/Bangumi/]");
            if (link == null) {
                continue;
            }
            String id = bangumiId(link.attr("href"));
            String title = StrUtil.blankToDefault(link.attr("title"), link.text()).trim();
            Element image = card.selectFirst("img[src], [data-src]");
            String cover = image == null ? "" : StrUtil.blankToDefault(image.attr("data-src"), image.attr("src"));
            results.putIfAbsent(id, toInfo(id, title, cover));
        }
        return new ArrayList<>(results.values());
    }

    /** 详情已包含字幕组，精确搜索和从 RSS 补全元数据时无需请求资源分页。 */
    MikanInfo getDetail(String id) {
        Bangumi detail = read(HttpReq.get(bangumiApi + "/" + id), Bangumi.class);
        MikanInfo info = toInfo(detail.id(), detail.title(), detail.coverUrl());
        String bgmUrl = StrUtil.nullToEmpty(detail.bangumiUrl());
        if (StrUtil.isNotBlank(bgmUrl)) {
            info.setBgmId(BgmUtil.getSubjectId(bgmUrl));
        }
        List<Mikan.Group> groups = new ArrayList<>();
        if (detail.subtitleGroups() != null) {
            for (SubtitleGroup group : detail.subtitleGroups()) {
                Mikan.Group result = newGroup(id, bgmUrl, group.id(), group.name());
                if (StrUtil.isNotBlank(group.latestPublishedAt())) {
                    result.setUpdateDay(UPDATE_DAY.format(parseTime(group.latestPublishedAt())));
                }
                groups.add(result);
            }
        }
        return info.setBgmUrl(bgmUrl).setGroups(groups);
    }

    /** API 中的 subtitleGroupId 对应 RSS 链接里的 subgroupid。 */
    private Mikan.Group newGroup(String id, String bgmUrl, String groupId, String name) {
        return new Mikan.Group()
                .setSubgroupId(groupId)
                .setLabel(name)
                .setBgmUrl(bgmUrl)
                .setRss(host + "/RSS/Bangumi?bangumiId=" + id + "&subgroupid=" + groupId)
                .setItems(new ArrayList<>());
    }

    /** 无偏移量的时间按 UTC 解读，同时兼容携带偏移量和小数秒的 ISO 时间。 */
    private static Instant parseTime(String value) {
        return API_TIME.parse(value, Instant::from);
    }

    /** 按番剧翻页获取所有资源，再按字幕组归集，避免逐组发起请求。 */
    List<Mikan.Group> listGroups(String id) {
        MikanInfo detail = getDetail(id);
        Map<String, Mikan.Group> groups = new LinkedHashMap<>();
        for (Mikan.Group group : detail.getGroups()) {
            groups.put(group.getSubgroupId(), group);
        }

        for (int page = 1; ; page++) {
            EpisodePage result = read(HttpReq.get(bangumiApi + "/" + id + "/episodes")
                    .form("page", page)
                    .form("pageSize", 100), EpisodePage.class);
            // 镜像若忽略分页参数，不重复加载同一页。
            Assert.isTrue(result.page() == page, "蜜柑资源分页异常，请求第 {} 页，返回第 {} 页", page, result.page());
            for (Episode item : result.items()) {
                // 详情和资源缓存可能不同步，保留刚发布首条资源的字幕组。
                Mikan.Group group = groups.computeIfAbsent(item.subtitleGroupId(), groupId ->
                        newGroup(id, detail.getBgmUrl(), groupId, item.subtitleGroupName()));
                group.getItems().add(new Mikan.Item()
                        .setTitle(item.title())
                        .setFormatSize(item.size())
                        .setMagnet(item.magnetUrl())
                        .setTorrent(siteUrl(item.torrentUrl()))
                        .setCreatedAt(StrUtil.isBlank(item.publishedAt()) ? null : Date.from(parseTime(item.publishedAt()))));
            }
            if (!result.hasMore() || result.items().isEmpty()) {
                break;
            }
        }
        return new ArrayList<>(groups.values());
    }
}
