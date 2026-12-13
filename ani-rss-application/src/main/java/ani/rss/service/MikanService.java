package ani.rss.service;

import ani.rss.commons.GroupRegexUtils;
import ani.rss.config.AniRssProperties;
import ani.rss.entity.*;
import ani.rss.entity.dto.RssSourceGroupQueryDTO;
import ani.rss.entity.dto.RssSourceQueryDTO;
import ani.rss.entity.source.RssSourceCatalog;
import ani.rss.entity.source.RssSourceConverter;
import ani.rss.entity.source.RssSourceGroup;
import ani.rss.enums.RssSourceTypeEnum;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.BgmUtil;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.URLUtil;
import cn.hutool.http.HttpUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MikanService implements RssSourceProvider {

    @Resource
    private CacheService cacheService;

    @Override
    public RssSourceTypeEnum type() {
        return RssSourceTypeEnum.MIKAN;
    }

    @Override
    public RssSourceCatalog listCatalog(RssSourceQueryDTO query) {
        String text = StrUtil.blankToDefault(query.getText(), "");
        Mikan.Season season = resolveSeason(query);
        return RssSourceConverter.fromMikan(list(text, season));
    }

    @Override
    public List<RssSourceGroup> listGroups(RssSourceGroupQueryDTO query) {
        return RssSourceConverter.fromMikanGroups(getGroups(query.getId()));
    }

    /**
     * 解析统一查询参数中的季度信息，兼容 "2026 春" 组合写法与 year/season 独立传参
     */
    private static Mikan.Season resolveSeason(RssSourceQueryDTO query) {
        Mikan.Season season = new Mikan.Season();
        Integer year = query.getYear();
        String seasonStr = StrUtil.trimToEmpty(query.getSeason());
        if (Objects.isNull(year) && StrUtil.isNotBlank(seasonStr)) {
            List<String> parts = StrUtil.splitTrim(seasonStr, ' ');
            if (parts.size() >= 2 && parts.get(0).matches("\\d{4}")) {
                year = Integer.parseInt(parts.get(0));
                seasonStr = parts.get(1);
            }
        }
        return season.setYear(year).setSeason(seasonStr);
    }

    public static String getMikanHost() {
        Config config = ConfigUtil.CONFIG;
        String defaultHost = AniRssProperties.current().getSources().getMikan().normalizedHost();
        String mikanHost = config.getMikanHost();
        return AniRssProperties.trimTrailingSlash(mikanHost, defaultHost);
    }

    /**
     * 搜索mikan番剧列表
     *
     * @param text   关键字
     * @param season 集度
     * @return Mikan
     */
    public Mikan list(String text, Mikan.Season season) {
        AtomicReference<Map<String, MikanBgm>> mikanBgmAtomicReference = new AtomicReference<>(new HashMap<>());
        AtomicReference<Mikan> mikanAtomicReference = new AtomicReference<>();

        // 并行获取 mikan 番剧列表及其评分
        CompletableFuture.allOf(
                CompletableFuture.runAsync(() -> {
                    Map<String, MikanBgm> mikanBgm = cacheService.getMikanBgm();
                    mikanBgmAtomicReference.set(mikanBgm);
                }),
                CompletableFuture.runAsync(() -> {
                    Mikan mikan = search(text, season);
                    mikanAtomicReference.set(mikan);
                })
        ).join();

        Map<String, MikanBgm> mikanBgmMap = mikanBgmAtomicReference.get();
        Mikan mikan = mikanAtomicReference.get();

        List<String> bgmIdList = AniUtil.ANI_LIST
                .stream()
                .map(Ani::getBgmUrl)
                .filter(StrUtil::isNotBlank)
                .map(BgmUtil::getSubjectId)
                .distinct()
                .toList();

        List<Mikan.Week> weeks = mikan.getWeeks();
        for (Mikan.Week week : weeks) {
            List<MikanInfo> mikanInfos = week.getItems();
            for (MikanInfo mikanInfo : mikanInfos) {
                String url = mikanInfo.getUrl();
                String mikanId = ReUtil.get("\\d+(/)?$", url, 0);
                if (StrUtil.isBlank(mikanId)) {
                    continue;
                }
                if (!mikanBgmMap.containsKey(mikanId)) {
                    continue;
                }

                MikanBgm mikanBgm = mikanBgmMap.get(mikanId);
                Double score = mikanBgm.getScore();
                String bgmId = mikanBgm.getBgmId();
                mikanInfo.setScore(score)
                        .setBgmId(bgmId);

                if (bgmIdList.contains(bgmId)) {
                    mikanInfo.setExists(true);
                }
            }
            ListUtil.sort(mikanInfos, Comparator.comparingDouble(MikanInfo::getScore).reversed());
        }

        return mikan;
    }

    public Mikan search(String text, Mikan.Season season) {
        Set<String> bangumiIdSet = AniUtil.ANI_LIST.stream()
                .map(AniUtil::getBangumiId)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toSet());

        Mikan mikan = new Mikan();
        List<Mikan.Week> weeks = new ArrayList<>();
        List<Mikan.Season> seasons = new ArrayList<>();

        String regex = "^id: (\\d+)$";

        if (ReUtil.contains(regex, text)) {
            String mikanId = ReUtil.get(regex, text, 1);

            MikanInfo mikanInfo = getMikanInfo(mikanId);

            weeks.add(
                    new Mikan.Week()
                            .setWeekLabel("Search")
                            .setItems(Collections.singletonList(mikanInfo))
            );

            return mikan
                    .setTotalItem(1)
                    .setWeeks(weeks)
                    .setSeasons(seasons);
        }

        String url = getMikanHost();
        if (StrUtil.isNotBlank(text)) {
            url = url + "/Home/Search?searchstr=" + URLUtil.encodeBlank(text);
        } else {
            Integer year = season.getYear();
            String seasonStr = season.getSeason();
            if (Objects.nonNull(year) && StrUtil.isNotBlank(seasonStr)) {
                url = StrUtil.format(
                        "{}/Home/BangumiCoverFlowByDayOfWeek?year={}&seasonStr={}",
                        url, year, seasonStr
                );
            }
        }

        HttpReq.get(url)
                .then(res -> {
                    Document document = Jsoup.parse(res.body());
                    Elements dateSelects = document.select(".date-select");
                    if (!dateSelects.isEmpty()) {
                        Element dateSelect = dateSelects.get(0);
                        String dateText = dateSelects.get(0).select(".date-text").text().trim();
                        Element dropdownMenu = dateSelect.selectFirst(".dropdown-menu");
                        for (Element child : dropdownMenu.children()) {
                            Elements seasonItems = child.select("li");
                            for (Element seasonItem : seasonItems.subList(1, seasonItems.size())) {
                                Element a = seasonItem.selectFirst("a");
                                String dataYear = a.attr("data-year");
                                String dataSeason = a.attr("data-season");
                                String selectLabel = StrUtil.format("{} {}", dataYear, dataSeason);
                                seasons.add(
                                        new Mikan.Season()
                                                .setYear(Integer.parseInt(dataYear))
                                                .setSeason(dataSeason)
                                                .setSeasonLabel(selectLabel)
                                                .setSelect(dateText.startsWith(selectLabel))
                                );
                            }
                        }
                    }

                    Function<Element, List<MikanInfo>> get = (el) -> {
                        List<MikanInfo> mikanInfos = new ArrayList<>();
                        if (Objects.isNull(el)) {
                            return mikanInfos;
                        }
                        Elements lis = el.select("li");
                        for (Element li : lis) {
                            // 列表为 460 缩略图，改用详情页海报尺寸
                            String img = getMikanHost() + li.selectFirst("span")
                                    .attr("data-src");
                            img = StrUtil.subBefore(img, "?", false) + "?width=460&height=640&format=webp";
                            Elements aa = li.select("a");
                            if (aa.isEmpty()) {
                                continue;
                            }
                            String href = getMikanHost() + aa.get(0).attr("href");
                            String title = aa.get(0).text();

                            String id = ReUtil.get("\\d+(/)?$", href, 0);
                            id = StrUtil.blankToDefault(id, "");
                            mikanInfos.add(
                                    new MikanInfo()
                                            .setCover(img)
                                            .setTitle(title)
                                            .setUrl(href)
                                            .setExists(bangumiIdSet.contains(id))
                                            .setScore(0.0)
                            );
                        }
                        return mikanInfos;
                    };

                    Elements skBangumis = document.select(".sk-bangumi");

                    if (skBangumis.isEmpty()) {
                        List<MikanInfo> mikanInfos = get.apply(document.selectFirst(".an-ul"));

                        Mikan.Week item = new Mikan.Week();
                        item.setItems(mikanInfos)
                                .setWeekLabel("Search");

                        weeks.add(item);
                    } else {
                        for (Element skBangumi : skBangumis) {
                            List<MikanInfo> mikanInfos = get.apply(skBangumi);
                            if (mikanInfos.isEmpty()) {
                                // 番剧为空
                                continue;
                            }

                            // 星期
                            String label = skBangumi.children().get(0).text().trim();

                            Mikan.Week week = new Mikan.Week();
                            week.setWeekLabel(label)
                                    .setItems(mikanInfos);
                            weeks.add(week);
                        }
                    }
                });

        int totalItems = weeks
                .stream()
                .mapToInt(it -> it.getItems().size())
                .sum();

        return mikan
                .setWeeks(weeks)
                .setTotalItem(totalItems)
                .setSeasons(seasons);
    }

    /**
     * 获取番剧字幕组
     *
     * @param url 链接
     * @return 字幕组列表
     */
    public List<Mikan.Group> getGroups(String url) {
        List<Mikan.Group> groupList = HttpReq.get(url)
                .thenFunction(res -> {
                    Document document = Jsoup.parse(res.body());
                    List<Mikan.Group> groups = new ArrayList<>();

                    String bgmUrl = "";
                    Elements bangumiInfos = document.select(".bangumi-info");
                    for (Element bangumiInfo : bangumiInfos) {
                        String string = bangumiInfo.ownText();
                        if (string.equals("Bangumi番组计划链接：")) {
                            bgmUrl = bangumiInfo.selectFirst("a")
                                    .attr("href");
                        }
                    }

                    Elements subgroupTitles = document.select(".leftbar-item");

                    for (Element subgroupText : subgroupTitles) {
                        Mikan.Group group = new Mikan.Group();
                        List<Mikan.Item> items = new ArrayList<>();
                        group.setItems(items)
                                .setBgmUrl(bgmUrl);
                        String label = subgroupText.select("a.subgroup-name").text().trim();
                        // id锚点，例如 #213
                        String id = subgroupText.select("a.subgroup-name").attr("data-anchor");
                        String attr = document.selectFirst(id).selectFirst(".mikan-rss").attr("href");
                        group.setLabel(label)
                                .setRss(getMikanHost() + attr);
                        groups.add(group);
                        // 字幕组更新日期
                        String day = subgroupText.select(".date").text().trim();
                        group.setUpdateDay(day);

                        Element table = document.selectFirst(id).nextElementSibling();
                        Element tbody = table.selectFirst("tbody");
                        for (Element tr : tbody.children()) {
                            String title = tr.select("a").get(0).ownText();
                            String magnet = tr.select("a").get(1).attr("data-clipboard-text");
                            String formatSize = tr.select("td").get(2).text().trim();
                            String dateStr = tr.select("td").get(3).text().trim();

                            String torrent = tr.select("a").get(2).attr("href");

                            String mikanHost = getMikanHost();

                            items.add(
                                    new Mikan.Item()
                                            .setTitle(title)
                                            .setMagnet(magnet)
                                            .setFormatSize(formatSize)
                                            .setCreatedAt(DateUtil.parse(dateStr))
                                            .setTorrent(mikanHost + torrent)
                            );
                        }
                    }

                    return groups;
                });


        for (Mikan.Group group : groupList) {
            List<Mikan.Item> items = group.getItems();
            GroupRegex groupRegx = GroupRegexUtils.toGroupRegx(items, Mikan.Item::getTitle);

            group.setGroupRegex(groupRegx);
        }

        return groupList;
    }

    public static MikanInfo getMikanInfo(String bangumiId) {
        URI host = URLUtil.getHost(URLUtil.url(getMikanHost()));
        String url = host + "/Home/Bangumi/" + bangumiId;
        return HttpReq.get(url)
                .thenFunction(res -> {
                    MikanInfo mikanInfo = new MikanInfo();

                    mikanInfo.setUrl(url);

                    Document html = Jsoup.parse(res.body());

                    Element cover = html.selectFirst(".content > img");
                    if (Objects.nonNull(cover)) {
                        mikanInfo.setCover(host + cover.attr("src"));
                    }

                    Element bangumiTitle = html.selectFirst(".bangumi-title");
                    if (Objects.nonNull(bangumiTitle)) {
                        mikanInfo.setTitle(bangumiTitle.text().trim());
                    }

                    Elements bangumiInfos = html.select(".bangumi-info");
                    for (Element bangumiInfo : bangumiInfos) {
                        String string = bangumiInfo.ownText();
                        if (string.equals("Bangumi番组计划链接：")) {
                            String bgmUrl = bangumiInfo.selectFirst("a")
                                    .attr("href");
                            mikanInfo.setBgmUrl(bgmUrl);
                        }
                    }

                    // 获取字幕组
                    List<Mikan.Group> groups = new ArrayList<>();

                    Elements subgroupTitles = html.select(".leftbar-item");

                    for (Element subgroupText : subgroupTitles) {
                        Mikan.Group group = new Mikan.Group();
                        groups.add(group);

                        List<Mikan.Item> items = new ArrayList<>();
                        group.setItems(items);

                        String label = subgroupText.select("a.subgroup-name").text().trim();

                        // id锚点，例如 #213
                        String id = subgroupText.select("a.subgroup-name").attr("data-anchor");

                        String attr = html.selectFirst(id)
                                .selectFirst(".mikan-rss")
                                .attr("href");

                        group.setLabel(label)
                                .setSubgroupId(id.replace("#", "").trim())
                                .setRss(getMikanHost() + attr);

                        // 字幕组更新日期
                        String day = subgroupText.select(".date").text().trim();

                        group.setUpdateDay(day);

                        Element table = html.selectFirst(id).nextElementSibling();
                        Element tbody = table.selectFirst("tbody");
                        for (Element tr : tbody.children()) {
                            String title = tr.select("a").get(0).ownText();
                            String magnet = tr.select("a").get(1).attr("data-clipboard-text");
                            String formatSize = tr.select("td").get(2).text().trim();
                            String dateStr = tr.select("td").get(3).text().trim();

                            String torrent = tr.select("a").get(2).attr("href");

                            String mikanHost = getMikanHost();

                            items.add(
                                    new Mikan.Item()
                                            .setTitle(title)
                                            .setMagnet(magnet)
                                            .setFormatSize(formatSize)
                                            .setCreatedAt(DateUtil.parse(dateStr))
                                            .setTorrent(mikanHost + torrent)
                            );
                        }
                    }

                    mikanInfo.setGroups(groups);
                    return mikanInfo;
                });
    }

    public static void getMikanInfo(Ani ani, String subgroupId) {
        String bangumiId = AniUtil.getBangumiId(ani);
        if (StrUtil.isBlank(bangumiId)) {
            return;
        }

        MikanInfo mikanInfo = getMikanInfo(bangumiId);
        Assert.notNull(mikanInfo, "未获取到 Mikan 信息");

        String title = mikanInfo.getTitle();
        String bgmUrl = mikanInfo.getBgmUrl();
        List<Mikan.Group> groups = mikanInfo.getGroups();

        ani
                .setMikanTitle(title)
                .setBgmUrl(bgmUrl);

        for (Mikan.Group group : groups) {
            String id = group.getSubgroupId();
            String label = group.getLabel();
            if (subgroupId.equals(id)) {
                ani.setSubgroup(label);
            }
        }
    }

    /**
     * 从rss中获得字幕组id
     *
     * @param url 链接
     * @return 字幕组id
     */
    public static String getSubgroupId(String url) {
        Map<String, String> decodeParamMap = HttpUtil.decodeParamMap(url, StandardCharsets.UTF_8);

        for (String k : decodeParamMap.keySet()) {
            String v = decodeParamMap.get(k);
            if (k.equalsIgnoreCase("subgroupid")) {
                return v;
            }
        }
        return "";
    }

}
