package ani.rss.entity.source;

import ani.rss.entity.AniBT;
import ani.rss.entity.AnimeGarden;
import ani.rss.entity.Mikan;
import ani.rss.entity.MikanInfo;
import ani.rss.enums.RssSourceTypeEnum;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 统一 RSS 数据源转换层与枚举解析测试
 */
class RssSourceConverterTest {

    @Test
    void shouldResolveSourceAliasesAndRejectUnknown() {
        assertEquals(RssSourceTypeEnum.MIKAN, RssSourceTypeEnum.from("mikan"));
        assertEquals(RssSourceTypeEnum.ANIBT, RssSourceTypeEnum.from("anibt"));
        assertEquals(RssSourceTypeEnum.ANIBT, RssSourceTypeEnum.from("ani-bt"));
        assertEquals(RssSourceTypeEnum.ANIME_GARDEN, RssSourceTypeEnum.from("ag"));
        assertEquals(RssSourceTypeEnum.ANIME_GARDEN, RssSourceTypeEnum.from("anime-garden"));
        assertThrows(IllegalArgumentException.class, () -> RssSourceTypeEnum.from("unknown"));
        assertThrows(IllegalArgumentException.class, () -> RssSourceTypeEnum.from(""));
    }

    @Test
    void shouldConvertMikanCatalogAndGroups() {
        Mikan mikan = new Mikan()
                .setTotalItem(1)
                .setSeasons(List.of(
                        new Mikan.Season().setYear(2026).setSeason("春").setSeasonLabel("2026 春").setSelect(true),
                        new Mikan.Season().setYear(2026).setSeason("冬").setSeasonLabel("2026 冬").setSelect(false)
                ))
                .setWeeks(List.of(
                        new Mikan.Week()
                                .setWeekLabel("星期五")
                                .setItems(List.of(
                                        new MikanInfo()
                                                .setBgmId("544109")
                                                .setTitle("测试番剧")
                                                .setUrl("https://mikanani.me/Home/Bangumi/3828")
                                                .setCover("https://mikanani.me/images/1.jpg")
                                                .setScore(8.4)
                                                .setExists(true)
                                ))
                ));

        RssSourceCatalog catalog = RssSourceConverter.fromMikan(mikan);
        assertEquals("mikan", catalog.getSource());
        assertEquals("mikan", catalog.getRssType());
        assertEquals("2026 春", catalog.getCurrentSeason());
        assertEquals(2, catalog.getSeasons().size());
        assertEquals(1, catalog.getTotalItem());

        RssSourceCatalog.AnimeItem anime = catalog.getWeeks().get(0).getItems().get(0);
        assertEquals("https://mikanani.me/Home/Bangumi/3828", anime.getId());
        assertEquals("https://bgm.tv/subject/544109", anime.getBgmUrl());
        assertEquals(8.4, anime.getScore());
        assertTrue(anime.getExists());

        Date createdAt = new Date(1700000000000L);
        Mikan.Group mikanGroup = new Mikan.Group()
                .setLabel("喵萌奶茶屋")
                .setRss("https://mikanani.me/RSS/Bangumi?bangumiId=3828&subgroupid=370")
                .setBgmUrl("https://bgm.tv/subject/544109")
                .setUpdateDay("2026/04/10")
                .setItems(List.of(
                        new Mikan.Item()
                                .setTitle("[Nekomoe] Test - 01.mkv")
                                .setMagnet("magnet:?xt=urn:btih:abc")
                                .setTorrent("https://mikanani.me/Download/1.torrent")
                                .setFormatSize("512 MB")
                                .setCreatedAt(createdAt)
                ));

        List<RssSourceGroup> groups = RssSourceConverter.fromMikanGroups(List.of(mikanGroup));
        assertEquals(1, groups.size());
        RssSourceGroup group = groups.get(0);
        assertEquals("370", group.getId());
        assertEquals("喵萌奶茶屋", group.getName());
        assertEquals("544109", group.getBgmId());
        assertEquals("3828", group.getAnimeKey());
        assertEquals("2026/04/10", group.getUpdateDay());
        assertEquals(createdAt, group.getLastUpdatedAt());
        assertEquals("https://mikanani.me/Download/1.torrent", group.getItems().get(0).getTorrent());
    }

    /**
     * 两个源的季度格式和返回顺序不同，排序后仍应保留原始查询值和选中项。
     */
    @Test
    void shouldOrderSeasonsNewestFirstAcrossSources() {
        AniBT aniBT = new AniBT()
                .setCurrentSeason("2026秋")
                .setRequestedSeason("2026春")
                .setAvailableSeasons(List.of("2025秋", "2026冬", "2026夏", "2027冬", "2026春", "2026秋"));
        RssSourceCatalog catalog = RssSourceConverter.fromAniBT(aniBT);
        assertEquals(List.of("2027冬", "2026秋", "2026夏", "2026春", "2026冬", "2025秋"),
                catalog.getSeasons().stream().map(RssSourceCatalog.Season::getValue).toList());
        assertEquals("2026春", catalog.getCurrentSeason());
        assertTrue(catalog.getSeasons().get(3).getSelected());

        Mikan mikan = new Mikan().setSeasons(List.of(
                new Mikan.Season().setSeasonLabel("2026 秋").setSelect(true),
                new Mikan.Season().setSeasonLabel("2027 冬"),
                new Mikan.Season().setSeasonLabel("2026 春")));
        RssSourceCatalog mikanCatalog = RssSourceConverter.fromMikan(mikan);
        assertEquals(List.of("2027 冬", "2026 秋", "2026 春"),
                mikanCatalog.getSeasons().stream().map(RssSourceCatalog.Season::getValue).toList());
        assertEquals("2026 秋", mikanCatalog.getCurrentSeason());
    }

    @Test
    void shouldConvertAniBTCatalogAndGroups() {
        AniBT aniBT = new AniBT()
                .setRequestedSeason("2026-spring")
                .setAvailableSeasons(List.of("2026-spring", "2026-winter"))
                .setByWeekday(List.of(
                        new AniBT.ByWeekday()
                                .setWeekdayLabel("星期六")
                                .setAnimes(List.of(
                                        new AniBT.Anime()
                                                .setBgmId("12345")
                                                .setRating(7.9)
                                                .setCover("https://anibt.net/cover.jpg")
                                                .setExists(false)
                                                .setTitle(new AniBT.Title().setChinese("中文标题"))
                                ))
                ));

        RssSourceCatalog catalog = RssSourceConverter.fromAniBT(aniBT);
        assertEquals("anibt", catalog.getSource());
        assertEquals("ani-bt", catalog.getRssType());
        assertEquals("2026-spring", catalog.getCurrentSeason());
        assertTrue(catalog.getSeasons().get(0).getSelected());
        assertEquals(1, catalog.getTotalItem());

        RssSourceCatalog.AnimeItem anime = catalog.getWeeks().get(0).getItems().get(0);
        assertEquals("12345", anime.getId());
        assertEquals("中文标题", anime.getTitle());
        assertEquals("https://anibt.net/anime/12345", anime.getUrl());
        assertEquals("https://bgm.tv/subject/12345", anime.getBgmUrl());

        AniBT.Group aniBTGroup = new AniBT.Group()
                .setGroupId("g-1")
                .setName("LoliHouse")
                .setBgmId("12345")
                .setRss("https://anibt.net/rss/anime.xml?bgmId=12345&groupSlug=lolihouse")
                .setLastUpdatedAt(1700000000L) // 秒级时间戳
                .setItems(List.of(
                        new AniBT.Item()
                                .setTitle("[LoliHouse] Ep 01")
                                .setMagnet("magnet:?xt=urn:btih:def")
                                .setSize(1024L * 1024L * 500L)
                                .setPublishedAt(1700000000000L) // 毫秒级时间戳
                ));

        List<RssSourceGroup> groups = RssSourceConverter.fromAniBTGroups(List.of(aniBTGroup));
        RssSourceGroup group = groups.get(0);
        assertEquals("12345", group.getAnimeKey());
        assertEquals("https://bgm.tv/subject/12345", group.getBgmUrl());
        assertEquals(new Date(1700000000000L), group.getLastUpdatedAt());
        assertEquals(new Date(1700000000000L), group.getItems().get(0).getPublishedAt());
        assertNotNull(group.getItems().get(0).getFormatSize());
        assertFalse(group.getItems().get(0).getFormatSize().isBlank());
    }

    @Test
    void shouldConvertAnimeGardenCatalogAndGroups() {
        AnimeGarden.Week week = new AnimeGarden.Week()
                .setWeekLabel("星期日")
                .setSubjects(List.of(
                        new AnimeGarden.Subject()
                                .setId("67890")
                                .setName("AG 番剧")
                                .setCover("https://bgm.animes.garden/poster.jpg")
                                .setScore(8.8)
                                .setExists(true)
                ));

        RssSourceCatalog catalog = RssSourceConverter.fromAnimeGarden(List.of(week));
        assertEquals("ag", catalog.getSource());
        assertEquals("anime-garden", catalog.getRssType());
        assertEquals(1, catalog.getTotalItem());
        RssSourceCatalog.AnimeItem anime = catalog.getWeeks().get(0).getItems().get(0);
        assertEquals("67890", anime.getId());
        assertEquals("https://animes.garden/subject/67890", anime.getUrl());
        assertEquals("https://bgm.tv/subject/67890", anime.getBgmUrl());

        Date now = new Date(1700000000000L);
        AnimeGarden.Group agGroup = new AnimeGarden.Group()
                .setId("fansub-1")
                .setName("樱都字幕组")
                .setBgmId("67890")
                .setRss("https://api.animes.garden/feed.xml?subject=67890&fansub=樱都字幕组")
                .setLastUpdatedAt(now)
                .setItems(List.of(
                        new AnimeGarden.Item()
                                .setTitle("[Sakurato] Ep 01")
                                .setMagnet("magnet:?xt=urn:btih:ghi")
                                .setSize(1024L * 1024L * 300L)
                                .setCreatedAt(now)
                ));

        List<RssSourceGroup> groups = RssSourceConverter.fromAnimeGardenGroups(List.of(agGroup));
        RssSourceGroup group = groups.get(0);
        assertEquals("67890", group.getAnimeKey());
        assertEquals("https://bgm.tv/subject/67890", group.getBgmUrl());
        assertEquals(now, group.getLastUpdatedAt());
        assertEquals(now, group.getItems().get(0).getPublishedAt());
        assertNotNull(group.getItems().get(0).getFormatSize());
    }
}
