package ani.rss.service;

import ani.rss.commons.GroupRegexUtils;
import ani.rss.config.AniRssProperties;
import ani.rss.entity.Ani;
import ani.rss.entity.Mikan;
import ani.rss.entity.MikanBgm;
import ani.rss.entity.MikanInfo;
import ani.rss.entity.dto.RssSourceGroupQueryDTO;
import ani.rss.entity.dto.RssSourceQueryDTO;
import ani.rss.entity.source.RssSourceCatalog;
import ani.rss.entity.source.RssSourceConverter;
import ani.rss.entity.source.RssSourceGroup;
import ani.rss.enums.RssSourceTypeEnum;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.BgmUtil;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** 蜜柑番剧目录、字幕组与 RSS 元数据查询。 */
@Service
public class MikanService implements RssSourceProvider {

    private static final int FIRST_YEAR = 2020;
    private static final List<String> SEASONS = List.of("冬", "春", "夏", "秋");

    @Resource
    private CacheService cacheService;

    /** 供统一 RSS 服务按数据源分发。 */
    @Override
    public RssSourceTypeEnum type() {
        return RssSourceTypeEnum.MIKAN;
    }

    /** 将蜜柑查询结果转换为前端和 MCP 共用的目录。 */
    @Override
    public RssSourceCatalog listCatalog(RssSourceQueryDTO query) {
        return RssSourceConverter.fromMikan(list(query.getText(), resolveSeason(query)));
    }

    /** 保持使用目录返回的番剧详情页 URL 查询字幕组。 */
    @Override
    public List<RssSourceGroup> listGroups(RssSourceGroupQueryDTO query) {
        return RssSourceConverter.fromMikanGroups(getGroups(query.getId()));
    }

    /** 兼容“2026 春”组合写法与 year/season 独立传参。 */
    private static Mikan.Season resolveSeason(RssSourceQueryDTO query) {
        Integer year = query.getYear();
        String season = StrUtil.trimToEmpty(query.getSeason());
        List<String> parts = StrUtil.splitTrim(season, ' ');
        if (parts.size() == 2 && parts.getFirst().matches("\\d{4}")) {
            year = Integer.parseInt(parts.getFirst());
            season = parts.getLast();
        }
        // API 支持英文季度，统一为下拉框使用的中文值以便回显。
        String name = switch (season.toLowerCase(Locale.ROOT)) {
            case "winter" -> "冬";
            case "spring" -> "春";
            case "summer" -> "夏";
            case "autumn", "fall" -> "秋";
            default -> season;
        };
        return new Mikan.Season().setYear(year).setSeason(name);
    }

    /** 从下一季度倒序生成至 2020 年冬季，默认仍选中当前季度。 */
    static List<Mikan.Season> buildSeasons(YearMonth now, Mikan.Season requested) {
        boolean useCurrent = requested == null || requested.getYear() == null || StrUtil.isBlank(requested.getSeason());
        List<Mikan.Season> seasons = new ArrayList<>();
        // 提前开放下一季度，秋季时自动跨年到次年冬季。
        for (YearMonth month = now.plusMonths(3); month.getYear() >= FIRST_YEAR; month = month.minusMonths(3)) {
            // 一月冬、四月春、七月夏、十月秋。
            int year = month.getYear();
            String name = SEASONS.get((month.getMonthValue() - 1) / 3);
            boolean selected = useCurrent ? month.equals(now)
                    : requested.getYear() == year && name.equals(requested.getSeason());
            seasons.add(new Mikan.Season()
                    .setYear(year)
                    .setSeason(name)
                    .setSeasonLabel(year + " " + name)
                    .setSelect(selected));
        }
        return seasons;
    }

    /** 优先使用用户设置的蜜柑地址，未设置时回退到应用默认值。 */
    public static String getMikanHost() {
        String defaultHost = AniRssProperties.current().getSources().getMikan().normalizedHost();
        return AniRssProperties.trimTrailingSlash(ConfigUtil.CONFIG.getMikanHost(), defaultHost);
    }

    /** 并行查询评分缓存与目录，按 Bangumi 条目补充跨源订阅状态和评分。 */
    public Mikan list(String text, Mikan.Season season) {
        CompletableFuture<Map<String, MikanBgm>> scores = CompletableFuture.supplyAsync(cacheService::getMikanBgm);
        Mikan mikan = search(text, season);
        Map<String, MikanBgm> ratings = scores.join();
        Set<String> bgmIds = AniUtil.ANI_LIST.stream()
                .map(Ani::getBgmUrl)
                .filter(StrUtil::isNotBlank)
                .map(BgmUtil::getSubjectId)
                .collect(Collectors.toSet());

        for (Mikan.Week week : mikan.getWeeks()) {
            for (MikanInfo info : week.getItems()) {
                MikanBgm rating = ratings.get(MikanClient.bangumiId(info.getUrl()));
                if (rating != null) {
                    info.setScore(Objects.requireNonNullElse(rating.getScore(), 0.0));
                    // 精确查询的详情已包含真实条目，缓存只补齐缺失的关联。
                    if (StrUtil.isBlank(info.getBgmId())) {
                        info.setBgmId(rating.getBgmId());
                    }
                }
                if (StrUtil.isNotBlank(info.getBgmId()) && bgmIds.contains(info.getBgmId())) {
                    info.setExists(true);
                }
            }
            week.getItems().sort(Comparator.comparingDouble(MikanInfo::getScore).reversed());
        }
        return mikan;
    }

    /** 关键词和精确 ID 搜索不限制季度，清空搜索时仍可回到之前选择的季度。 */
    public Mikan search(String text, Mikan.Season season) {
        MikanClient client = new MikanClient(getMikanHost());
        List<Mikan.Season> seasons = buildSeasons(YearMonth.now(MikanClient.SITE_ZONE), season);
        List<Mikan.Week> weeks;
        if (StrUtil.isBlank(text)) {
            // 下拉框仅展示 2020 年起的季度，仍允许调用方显式查询更早的年份。
            Mikan.Season selected = seasons.stream().filter(Mikan.Season::getSelect).findFirst().orElse(season);
            weeks = client.listSeason(selected);
        } else {
            String keyword = text.trim();
            String id = ReUtil.get("^id:\\s*([1-9]\\d*)$", keyword, 1);
            List<MikanInfo> results = new ArrayList<>();
            if (id != null) {
                // 只过滤搜索结果，已有订阅仍可通过详情接口补全元数据。
                MikanInfo detail = client.getDetail(id);
                if (!detail.getGroups().isEmpty()) {
                    results.add(detail);
                }
            } else {
                results = client.searchTitles(keyword);
            }
            weeks = results.isEmpty() ? List.of() : List.of(new Mikan.Week().setWeekLabel("Search").setItems(results));
        }

        // 无评分缓存时也可以按蜜柑 RSS 中的番剧编号识别已订阅项。
        Set<String> ids = AniUtil.ANI_LIST.stream()
                .map(AniUtil::getBangumiId)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toSet());
        int total = 0;
        for (Mikan.Week week : weeks) {
            total += week.getItems().size();
            for (MikanInfo info : week.getItems()) {
                info.setExists(ids.contains(MikanClient.bangumiId(info.getUrl())));
            }
        }
        return new Mikan().setWeeks(weeks).setTotalItem(total).setSeasons(seasons);
    }

    /** 全部资源分页合并后再生成字幕组匹配规则，避免漏掉后续页中的版本。 */
    public List<Mikan.Group> getGroups(String url) {
        MikanClient client = new MikanClient(getMikanHost());
        List<Mikan.Group> groups = client.listGroups(MikanClient.bangumiId(url));
        for (Mikan.Group group : groups) {
            group.setGroupRegex(GroupRegexUtils.toGroupRegx(group.getItems(), Mikan.Item::getTitle));
        }
        return groups;
    }

    /** 按蜜柑编号获取番剧详情和字幕组元数据。 */
    public static MikanInfo getMikanInfo(String bangumiId) {
        return new MikanClient(getMikanHost()).getDetail(MikanClient.bangumiId(bangumiId));
    }

    /** 从现有 RSS 地址补全蜜柑标题、Bangumi 链接和指定字幕组名称。 */
    public static void getMikanInfo(Ani ani, String subgroupId) {
        String bangumiId = AniUtil.getBangumiId(ani);
        if (StrUtil.isBlank(bangumiId)) {
            return;
        }
        MikanInfo info = getMikanInfo(bangumiId);
        ani.setMikanTitle(info.getTitle()).setBgmUrl(info.getBgmUrl());
        for (Mikan.Group group : info.getGroups()) {
            if (Objects.equals(subgroupId, group.getSubgroupId())) {
                ani.setSubgroup(group.getLabel());
                break;
            }
        }
    }

    /** 从 RSS 地址提取字幕组编号，兼容不同大小写的参数名。 */
    public static String getSubgroupId(String url) {
        Map<String, String> params = HttpUtil.decodeParamMap(url, StandardCharsets.UTF_8);
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if ("subgroupid".equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return "";
    }
}
