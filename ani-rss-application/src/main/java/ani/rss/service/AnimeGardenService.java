package ani.rss.service;

import ani.rss.commons.FileUtils;
import ani.rss.commons.GroupRegexUtils;
import ani.rss.commons.GsonStatic;
import ani.rss.comparator.WeekComparator;
import ani.rss.config.AniRssProperties;
import ani.rss.entity.Ani;
import ani.rss.entity.AnimeGarden;
import ani.rss.entity.BgmInfo;
import ani.rss.entity.GroupRegex;
import ani.rss.entity.dto.RssSourceGroupQueryDTO;
import ani.rss.entity.dto.RssSourceQueryDTO;
import ani.rss.entity.source.RssSourceCatalog;
import ani.rss.entity.source.RssSourceConverter;
import ani.rss.entity.source.RssSourceGroup;
import ani.rss.enums.RssSourceTypeEnum;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.BgmUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnimeGardenService implements RssSourceProvider {

    @Resource
    private CacheService cacheService;

    private String getApiHost() {
        return AniRssProperties.current().getSources().getAnimeGarden().normalizedApiHost();
    }

    private String getBgmHost() {
        return AniRssProperties.current().getSources().getAnimeGarden().normalizedBgmHost();
    }

    @Override
    public RssSourceTypeEnum type() {
        return RssSourceTypeEnum.ANIME_GARDEN;
    }

    @Override
    public RssSourceCatalog listCatalog(RssSourceQueryDTO query) {
        return RssSourceConverter.fromAnimeGarden(list(StrUtil.blankToDefault(query.getBgmUrl(), "")));
    }

    @Override
    public List<RssSourceGroup> listGroups(RssSourceGroupQueryDTO query) {
        return RssSourceConverter.fromAnimeGardenGroups(group(query.getId()));
    }

    public List<AnimeGarden.Week> list(String bgmUrl) {
        List<AnimeGarden.Week> weekList = new ArrayList<>();

        if (StrUtil.isNotBlank(bgmUrl)) {
            AnimeGarden.Week week = new AnimeGarden.Week();
            weekList.add(week);

            String bgmId = BgmUtil.getSubjectId(bgmUrl);
            BgmInfo bgmInfo = BgmUtil.getBgmInfo(bgmId);
            String name = BgmUtil.getFinalName(bgmInfo);
            BgmInfo.Images images = bgmInfo.getImages();

            AnimeGarden.Subject subject = new AnimeGarden.Subject();
            subject.setName(name)
                    .setId(bgmId)
                    .setCover(images.getCommon())
                    .setExists(true);

            week.setWeekLabel("搜索")
                    .setSubjects(List.of(subject));
            return weekList;
        }

        JsonObject bgmScore = cacheService.getBgmScore();

        List<String> bgmIdList = AniUtil.ANI_LIST
                .stream()
                .map(Ani::getBgmUrl)
                .filter(StrUtil::isNotBlank)
                .map(BgmUtil::getSubjectId)
                .distinct()
                .toList();

        String apiHost = getApiHost();
        String bgmHost = getBgmHost();

        List<AnimeGarden.Subject> subjectList = HttpReq.get(apiHost + "/subjects")
                .thenFunction(res -> {
                    HttpReq.assertStatus(res);
                    JsonObject jsonObject = GsonStatic.fromJson(res.body(), JsonObject.class);
                    JsonArray subjects = jsonObject.getAsJsonArray("subjects");
                    return GsonStatic.fromJsonList(subjects, AnimeGarden.Subject.class);
                });

        subjectList = subjectList.stream()
                .peek(subject -> {
                    String id = subject.getId();

                    Double score = Optional.ofNullable(bgmScore.get(id))
                            .map(JsonElement::getAsDouble)
                            .orElse(0.0);

                    String cover = StrUtil.format(
                            "{}/bangumi/subject/{}/poster.jpeg?quality=common", bgmHost, id);

                    boolean exists = bgmIdList.contains(subject.getId());

                    subject
                            .setScore(score)
                            .setCover(cover)
                            .setExists(exists);
                })
                .sorted(Comparator.comparingDouble(AnimeGarden.Subject::getScore).reversed())
                .toList();

        List<String> weeks = List.of("星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六");

        Map<String, List<AnimeGarden.Subject>> map = subjectList.stream()
                .peek(subject -> {
                    Date activedAt = subject.getActivedAt();
                    int i = DateUtil.dayOfWeek(activedAt) - 1;
                    String weekLabel = weeks.get(i);
                    subject.setWeekLabel(weekLabel);
                })
                .collect(Collectors.groupingBy(AnimeGarden.Subject::getWeekLabel));

        for (String weekLabel : weeks) {
            if (!map.containsKey(weekLabel)) {
                continue;
            }

            AnimeGarden.Week week = new AnimeGarden.Week();
            week.setWeekLabel(weekLabel)
                    .setSubjects(map.get(weekLabel));
            weekList.add(week);
        }

        WeekComparator weekComparator = new WeekComparator();
        weekList = weekList.stream()
                .sorted((a, b) ->
                        weekComparator.compare(a.getWeekLabel(), b.getWeekLabel())
                ).toList();

        return weekList;
    }

    public List<AnimeGarden.Group> group(String bgmId) {
        String apiHost = getApiHost();
        List<AnimeGarden.Item> items = HttpReq.get(apiHost + "/resources")
                .form("subject", bgmId)
                .form("pageSize", 200)
                .form("duplicate", false)
                .thenFunction(res -> {
                    HttpReq.assertStatus(res);
                    JsonObject jsonObject = GsonStatic.fromJson(res.body(), JsonObject.class);
                    JsonArray resources = jsonObject.getAsJsonArray("resources");
                    return GsonStatic.fromJsonList(resources, AnimeGarden.Item.class);
                });

        items = items
                .stream()
                .filter(it -> {
                    AnimeGarden.Fansub fansub = it.getFansub();
                    return Objects.nonNull(fansub);
                })
                .peek(it -> {
                    Long size = it.getSize();
                    String formatSize = FileUtils.formatSize(size, true);
                    it.setFormatSize(formatSize);
                })
                .toList();


        Map<String, List<AnimeGarden.Item>> groupIdMap = items.stream()
                .collect(Collectors.groupingBy(it -> it.getFansub().getId()));

        List<AnimeGarden.Group> list = items
                .stream()
                .map(it -> {
                    AnimeGarden.Fansub fansub = it.getFansub();
                    String id = fansub.getId();
                    String name = fansub.getName();
                    Date createdAt = it.getCreatedAt();

                    String rss = StrUtil.format(
                            "{}/feed.xml?subject={}&fansub={}",
                            apiHost,
                            bgmId,
                            name.replace("&", "%26")
                    );

                    return new AnimeGarden.Group()
                            .setId(id)
                            .setName(name)
                            .setLastUpdatedAt(createdAt)
                            .setRss(rss)
                            .setBgmId(bgmId);
                })
                .sorted(Comparator.comparing(AnimeGarden.Group::getLastUpdatedAt).reversed())
                .toList();

        list = CollUtil.distinct(list, AnimeGarden.Group::getId, false);

        for (AnimeGarden.Group group : list) {
            String id = group.getId();
            List<AnimeGarden.Item> itemList = groupIdMap.get(id);
            GroupRegex groupRegx = GroupRegexUtils.toGroupRegx(itemList, AnimeGarden.Item::getTitle);

            group.setItems(itemList)
                    .setGroupRegex(groupRegx);
        }

        return list;
    }
}
