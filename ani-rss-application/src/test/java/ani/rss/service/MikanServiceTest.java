package ani.rss.service;

import ani.rss.entity.Ani;
import ani.rss.entity.Mikan;
import ani.rss.entity.MikanBgm;
import ani.rss.entity.dto.RssSourceGroupQueryDTO;
import ani.rss.entity.dto.RssSourceQueryDTO;
import ani.rss.entity.source.RssSourceCatalog;
import ani.rss.entity.source.RssSourceGroup;
import ani.rss.util.other.BgmUtil;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.util.ReflectUtil;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** 使用本地 HTTP 响应覆盖蜜柑 API、搜索页和统一订阅接口。 */
class MikanServiceTest {
    private final MikanService service = new MikanService();
    private HttpServer server;
    private String previousHost;
    private String host;

    /** 模拟带路径前缀的反向代理，隔离外部评分服务。 */
    @BeforeEach
    void setUp() throws IOException {
        previousHost = ConfigUtil.CONFIG.getMikanHost();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        host = "http://127.0.0.1:" + server.getAddress().getPort() + "/mikan";
        ConfigUtil.CONFIG.setMikanHost(host + "/");
        ReflectUtil.setFieldValue(service, "cacheService", new CacheService() {
            /** 固定番剧评分，用于验证目录排序。 */
            @Override
            public Map<String, MikanBgm> getMikanBgm() {
                return Map.of("3887", new MikanBgm("3887", "551918", 8.5));
            }
        });
    }

    /** 恢复共享配置，避免影响其他数据源测试。 */
    @AfterEach
    void tearDown() {
        ConfigUtil.CONFIG.setMikanHost(previousHost);
        server.stop(0);
    }

    /** 按请求参数返回对应的 API 分页或搜索页面。 */
    private void respond(String path, Function<URI, String> body) {
        server.createContext("/mikan" + path, exchange -> {
            try (exchange) {
                byte[] bytes = body.apply(exchange.getRequestURI()).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
    }

    /** 跨年、季度边界和最早选项均不依赖系统当前时间。 */
    @Test
    void generatesSeasonsBackToWinter2020() {
        List<Mikan.Season> seasons = MikanService.buildSeasons(YearMonth.of(2021, 4), null);
        assertEquals(List.of("2021 夏", "2021 春", "2021 冬", "2020 秋", "2020 夏", "2020 春", "2020 冬"),
                seasons.stream().map(Mikan.Season::getSeasonLabel).toList());
        assertTrue(seasons.get(1).getSelect());
        assertEquals(1, seasons.stream().filter(Mikan.Season::getSelect).count());
        assertEquals(2, MikanService.buildSeasons(YearMonth.of(2020, 3), null).size());

        // 秋季可直接选择下一年的冬季。
        Mikan.Season nextWinter = new Mikan.Season().setYear(2021).setSeason("冬");
        List<Mikan.Season> autumn = MikanService.buildSeasons(YearMonth.of(2020, 12), nextWinter);
        assertEquals("2021 冬", autumn.getFirst().getSeasonLabel());
        assertTrue(autumn.getFirst().getSelect());
        assertFalse(autumn.get(1).getSelect());
    }

    /** 历史季度的请求、回显、剧场版分组和评分排序沿用现有目录协议。 */
    @Test
    void queriesSelectedSeasonAndKeepsTheWholeMenu() {
        respond("/api/v1/bangumi", uri -> uri.getQuery().contains("year=2020") && uri.getQuery().contains("season=冬")
                ? """
                {"items":[
                  {"id":5,"title":"番剧","type":"TV","dayOfWeek":"星期四","updatedAt":"2020-01-02T00:00:00"},
                  {"id":3887,"title":"番剧二","type":"TV","dayOfWeek":"星期四","coverUrl":"/images/test.jpg","updatedAt":"2020-01-02T12:00:00"},
                  {"id":6,"title":"电影","type":"剧场版","dayOfWeek":"星期日","updatedAt":"2020-02-01T10:00:00"},
                  {"id":7,"title":"尚无发布","dayOfWeek":"星期二","updatedAt":null},
                  {"id":8,"title":"无字幕组","dayOfWeek":"星期四","updatedAt":"2020-01-02T12:00:00","subtitleGroups":[]}
                ]}
                """ : """
                {"items":[]}
                """);
        RssSourceCatalog catalog = service.listCatalog(new RssSourceQueryDTO().setSeason("2020 冬"));
        assertEquals("2020 冬", catalog.getCurrentSeason());
        assertTrue(catalog.getSeasons().getLast().getSelected());
        assertTrue(catalog.getSeasons().size() > 1);
        assertEquals(3, catalog.getTotalItem());
        assertEquals(2, catalog.getWeeks().size());
        assertEquals("剧场版", catalog.getWeeks().getLast().getWeekLabel());
        RssSourceCatalog.AnimeItem first = catalog.getWeeks().getFirst().getItems().getFirst();
        assertEquals(host + "/Home/Bangumi/3887", first.getId());
        assertEquals(host + "/images/test.jpg?width=460&height=640&format=webp", first.getCover());
        assertEquals(8.5, first.getScore());
    }

    /** 搜索页按番剧卡片返回，忽略资源列表中的详情链接。 */
    @Test
    void searchesByTitle() {
        respond("/Home/Search", uri -> """
                <section class="yz-search__bangumi">
                  <li class="yz-card"><a href="/Home/Bangumi/3887" title="系列一"><img src="/1.jpg"></a></li>
                  <li class="yz-card"><a href="/Home/Bangumi/32" title="系列二"><img src="/2.jpg"></a></li>
                  <li class="yz-card yz-card--none"><a href="/Home/Bangumi/33" title="系列三"></a></li>
                </section>
                <a href="/Home/Bangumi/999">其他资源</a>
                """);
        RssSourceCatalog catalog = service.listCatalog(new RssSourceQueryDTO().setText("系列"));
        assertEquals(2, catalog.getTotalItem());
        assertEquals("系列一", catalog.getWeeks().getFirst().getItems().getFirst().getTitle());
    }

    /** 无字幕组的精确查询不显示番剧和空页签，也不删除季度选项。 */
    @Test
    void hidesTitlesWithoutSubtitleGroups() {
        respond("/api/v1/bangumi/4156", uri -> """
                {"id":4156,"title":"尚无字幕组","subtitleGroups":[]}
                """);
        RssSourceCatalog catalog = service.listCatalog(new RssSourceQueryDTO().setText("id: 4156"));
        assertEquals(0, catalog.getTotalItem());
        assertTrue(catalog.getWeeks().isEmpty());
        assertFalse(catalog.getSeasons().isEmpty());
    }

    /** 详情用于补全订阅，资源展开时跨页归组并统一时间、RSS 和种子地址。 */
    @Test
    void resolvesMetadataAndGroupsAllPages() {
        respond("/api/v1/bangumi/3887", uri -> """
                {"id":3887,"title":"测试番剧","bangumiUrl":"https://bgm.tv/subject/551918",
                 "subtitleGroups":[{"id":203,"name":"测试组","latestPublishedAt":"2026-03-19T17:00:00.123456"}]}
                """);
        String rss = host + "/RSS/Bangumi?bangumiId=3887&subgroupid=203";
        Ani ani = new Ani().setType("mikan").setUrl(rss);
        assertEquals("551918", BgmUtil.getSubjectId(ani));
        MikanService.getMikanInfo(ani, MikanService.getSubgroupId(rss));
        assertEquals("测试组", ani.getSubgroup());
        assertEquals("测试番剧", ani.getMikanTitle());
        RssSourceCatalog catalog = service.listCatalog(new RssSourceQueryDTO().setText("id: 3887"));
        String id = catalog.getWeeks().getFirst().getItems().getFirst().getId();

        respond("/api/v1/bangumi/3887/episodes", uri -> uri.getQuery().contains("page=1") ? """
                {"page":1,"hasMore":true,"items":[{"subtitleGroupId":203,"title":"02 1080P","size":"1.2GB",
                 "publishedAt":"2026-03-19T17:00:00.123456","torrentUrl":"http://mikanani.me/Download/a.torrent"}]}
                """ : """
                {"page":2,"hasMore":false,"items":[{"subtitleGroupId":203,"title":"01 720P","magnetUrl":"magnet:test"},
                 {"subtitleGroupId":370,"subtitleGroupName":"另一组","title":"01"}]}
                """);
        List<RssSourceGroup> groups = service.listGroups(new RssSourceGroupQueryDTO().setId(id));
        assertEquals(2, groups.size());
        RssSourceGroup group = groups.getFirst();
        assertEquals(rss, group.getRss());
        assertEquals("551918", group.getBgmId());
        assertEquals("2026/03/20", group.getUpdateDay());
        assertEquals(Instant.parse("2026-03-19T17:00:00.123Z"), group.getLastUpdatedAt().toInstant());
        assertEquals(2, group.getItems().size());
        assertEquals(host + "/Download/a.torrent", group.getItems().getFirst().getTorrent());
        assertEquals("magnet:test", group.getItems().getLast().getMagnet());
        assertTrue(group.getGroupRegex().getTags().contains("720P"));
    }
}
