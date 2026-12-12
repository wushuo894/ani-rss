package ani.rss.service;

import ani.rss.commons.FileUtils;
import ani.rss.commons.GroupRegexUtils;
import ani.rss.commons.GsonStatic;
import ani.rss.comparator.WeekComparator;
import ani.rss.config.AniRssProperties;
import ani.rss.entity.Ani;
import ani.rss.entity.AniBT;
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
import cn.hutool.core.util.StrUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class AniBTService implements RssSourceProvider {

    private String getHost() {
        return AniRssProperties.current().getSources().getAnibt().normalizedHost();
    }

    @Override
    public RssSourceTypeEnum type() {
        return RssSourceTypeEnum.ANIBT;
    }

    @Override
    public RssSourceCatalog listCatalog(RssSourceQueryDTO query) {
        return RssSourceConverter.fromAniBT(list(query));
    }

    @Override
    public List<RssSourceGroup> listGroups(RssSourceGroupQueryDTO query) {
        return RssSourceConverter.fromAniBTGroups(getGroups(query.getId()));
    }

    public AniBT list(RssSourceQueryDTO dto) {
        String title = StrUtil.blankToDefault(dto.getText(), "");

        List<String> bgmIdList = AniUtil.ANI_LIST
                .stream()
                .map(Ani::getBgmUrl)
                .filter(StrUtil::isNotBlank)
                .map(BgmUtil::getSubjectId)
                .distinct()
                .toList();

        String bgmUrl = StrUtil.blankToDefault(dto.getBgmUrl(), "");
        String season = StrUtil.blankToDefault(dto.getSeason(), "");

        String bgmId = "";
        if (StrUtil.isNotBlank(bgmUrl)) {
            bgmId = BgmUtil.getSubjectId(bgmUrl);
        }

        if (StrUtil.isNotBlank(title)) {
            season = "";
            bgmId = "";
        }

        AniBT aniBT = HttpReq.get(getHost() + "/api/seasons/anime")
                .form("season", season)
                .form("bgmId", bgmId)
                .form("query", title)
                .thenFunction(res -> {
                    HttpReq.assertStatus(res);
                    JsonObject jsonObject = GsonStatic.fromJson(res.body(), JsonObject.class);
                    JsonObject data = jsonObject.getAsJsonObject("data");
                    return GsonStatic.fromJson(data, AniBT.class);
                });

        List<AniBT.ByWeekday> byWeekday = aniBT.getByWeekday();

        for (AniBT.ByWeekday weekday : byWeekday) {
            List<AniBT.Anime> animeList = weekday.getAnimes();
            animeList = animeList.stream()
                    .filter(anime -> {
                        if (StrUtil.isBlank(title)) {
                            return anime.getRssReleaseCount() > 0;
                        }
                        return true;
                    })
                    .sorted(Comparator.comparingDouble(AniBT.Anime::getRating).reversed())
                    .peek(anime -> {
                        boolean exists = bgmIdList.contains(anime.getBgmId());
                        anime.setExists(exists);
                    })
                    .toList();
            weekday.setAnimes(animeList);
        }

        WeekComparator weekComparator = new WeekComparator();
        byWeekday = byWeekday.stream()
                .filter(weekday -> CollUtil.isNotEmpty(weekday.getAnimes()))
                .sorted((a, b) ->
                        weekComparator.compare(a.getWeekdayLabel(), b.getWeekdayLabel())
                )
                .toList();
        aniBT.setByWeekday(byWeekday);

        return aniBT;
    }

    public List<AniBT.Group> getGroups(String bgmId) {
        String host = getHost();
        return HttpReq.get(host + "/api/anime/groups")
                .form("bgmId", bgmId)
                .thenFunction(res -> {
                    HttpReq.assertStatus(res);
                    JsonObject jsonObject = GsonStatic.fromJson(res.body(), JsonObject.class);
                    JsonArray groups = jsonObject.getAsJsonObject("data")
                            .getAsJsonArray("groups");
                    List<AniBT.Group> groupList = GsonStatic.fromJsonList(groups, AniBT.Group.class);
                    for (AniBT.Group group : groupList) {
                        String slug = group.getSlug();
                        String rss = StrUtil.format("{}/rss/anime.xml?bgmId={}&groupSlug={}", host, bgmId, slug);
                        group.setRss(rss);

                        List<AniBT.Item> items = group.getItems();
                        GroupRegex groupRegx = GroupRegexUtils.toGroupRegx(items, AniBT.Item::getTitle);

                        for (AniBT.Item item : items) {
                            Long size = item.getSize();
                            String formatSize = FileUtils.formatSize(size, true);
                            item.setFormatSize(formatSize);
                        }

                        group.setBgmId(bgmId)
                                .setGroupRegex(groupRegx);
                    }
                    return groupList;
                });
    }
}
