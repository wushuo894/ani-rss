package ani.rss.service;

import ani.rss.entity.Ani;
import ani.rss.entity.PlayDetail;
import ani.rss.entity.PlayItem;
import ani.rss.util.other.AniUtil;
import cn.hutool.core.date.DateUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * PlayService 本地刮削优先与订阅数据回退测试
 */
class PlayServiceTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void tearDown() {
        AniUtil.ANI_LIST.clear();
    }

    @Test
    void shouldPreferScrapedMetadataAndImages() throws Exception {
        Path showDir = tempDir.resolve("葬送的芙莉莲");
        Path seasonDir = showDir.resolve("Season 1");
        Files.createDirectories(seasonDir);

        Files.writeString(showDir.resolve("tvshow.nfo"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <tvshow>
                    <title>葬送的芙莉莲</title>
                    <plot>打倒魔王的勇者一行人凯旋归来，身为精灵的魔法使芙莉莲踏上了重新认识人类的旅程。</plot>
                    <rating>9.1</rating>
                    <year>2023</year>
                    <runtime>0</runtime>
                    <genre>动画</genre>
                    <genre>奇幻</genre>
                    <genre>冒险</genre>
                </tvshow>
                """);
        Files.writeString(showDir.resolve("poster.jpg"), "poster");
        Files.writeString(showDir.resolve("fanart.jpg"), "fanart");
        Files.writeString(showDir.resolve("clearlogo.png"), "logo");

        Files.writeString(seasonDir.resolve("season.nfo"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <season>
                    <title>第 1 季</title>
                </season>
                """);

        Path video = seasonDir.resolve("葬送的芙莉莲 S01E01.mkv");
        createSparseVideo(video);
        Files.writeString(seasonDir.resolve("葬送的芙莉莲 S01E01-thumb.jpg"), "thumb");
        Files.writeString(seasonDir.resolve("葬送的芙莉莲 S01E01.nfo"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <episodedetails>
                    <title>冒险的终点</title>
                    <plot>历经十年冒险打倒魔王后，芙莉莲与伙伴们约定五十年后再度一同观赏流星雨。</plot>
                    <aired>2023-09-29</aired>
                    <runtime>24</runtime>
                    <episode>1</episode>
                    <season>1</season>
                </episodedetails>
                """);

        Ani ani = new Ani()
                .setId("ani-1")
                .setTitle("订阅原始标题")
                .setSeason(1)
                .setOva(false)
                .setScore(7.5)
                .setCover("cover-fallback.jpg")
                .setReleaseDate(DateUtil.parse("2022-01-01"));
        AniUtil.ANI_LIST.add(ani);

        DownloadService downloadService = Mockito.mock(DownloadService.class);
        when(downloadService.getDownloadPath(ani)).thenReturn(seasonDir.toString());

        PlayService playService = new PlayService(downloadService);
        PlayDetail detail = playService.getPlayDetail(new Ani().setId("ani-1"));

        assertNotNull(detail);
        assertEquals("葬送的芙莉莲", detail.getTitle());
        assertEquals("打倒魔王的勇者一行人凯旋归来，身为精灵的魔法使芙莉莲踏上了重新认识人类的旅程。", detail.getPlot());
        assertEquals(9.1, detail.getRating());
        assertEquals(2023, detail.getYear());
        assertNull(detail.getRuntime());
        assertEquals(List.of("动画", "奇幻", "冒险"), detail.getGenres());
        assertTrue(detail.getPoster().endsWith("poster.jpg"));
        assertTrue(detail.getBackdrop().endsWith("fanart.jpg"));
        assertTrue(detail.getLogo().endsWith("clearlogo.png"));
        assertEquals("第 1 季", detail.getSeasonTitle());

        assertEquals(1, detail.getItems().size());
        PlayItem item = detail.getItems().get(0);
        assertEquals(1.0, item.getEpisode());
        assertEquals("冒险的终点", item.getEpisodeTitle());
        assertEquals("历经十年冒险打倒魔王后，芙莉莲与伙伴们约定五十年后再度一同观赏流星雨。", item.getOverview());
        assertEquals("2023-09-29", item.getAired());
        assertEquals("24", item.getRuntime());
        assertTrue(item.getThumb().endsWith("葬送的芙莉莲 S01E01-thumb.jpg"));
    }

    @Test
    void shouldFallbackToAniDataWhenNotScraped() throws Exception {
        Path seasonDir = tempDir.resolve("无刮削番剧").resolve("Season 2");
        Files.createDirectories(seasonDir);
        createSparseVideo(seasonDir.resolve("Demo S02E03.mp4"));

        Ani ani = new Ani()
                .setId("ani-2")
                .setTitle("无刮削番剧")
                .setSeason(2)
                .setOva(false)
                .setScore(8.4)
                .setCover("local-cover.jpg")
                .setReleaseDate(DateUtil.parse("2026-04-01"));
        AniUtil.ANI_LIST.add(ani);

        DownloadService downloadService = Mockito.mock(DownloadService.class);
        when(downloadService.getDownloadPath(ani)).thenReturn(seasonDir.toString());

        PlayService playService = new PlayService(downloadService);
        PlayDetail detail = playService.getPlayDetail(new Ani().setId("ani-2"));

        assertNotNull(detail);
        assertEquals("无刮削番剧", detail.getTitle());
        assertEquals("", detail.getPlot());
        assertEquals(8.4, detail.getRating());
        assertEquals(2026, detail.getYear());
        assertTrue(detail.getGenres().isEmpty());
        assertEquals("local-cover.jpg", detail.getPoster());
        assertEquals("", detail.getBackdrop());
        assertEquals("", detail.getLogo());
        assertEquals("第 2 季", detail.getSeasonTitle());
        assertEquals(1, detail.getItems().size());
        assertEquals(3.0, detail.getItems().get(0).getEpisode());
        assertNull(detail.getItems().get(0).getThumb());
    }

    @Test
    void shouldReadVideoNamedNfoForOvaMovie() throws Exception {
        Path movieDir = tempDir.resolve("剧场版测试");
        Files.createDirectories(movieDir);

        Path mainVideo = movieDir.resolve("葬送的芙莉莲 剧场版.mkv");
        createSparseVideo(mainVideo);
        Files.writeString(movieDir.resolve("葬送的芙莉莲 剧场版.nfo"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <movie>
                    <title>葬送的芙莉莲 剧场版</title>
                    <plot>剧场版专属简介内容。</plot>
                    <rating>8.9</rating>
                    <year>2025</year>
                    <genre>动画</genre>
                    <genre>奇幻</genre>
                </movie>
                """);
        Files.writeString(movieDir.resolve("poster.jpg"), "poster");

        Ani ani = new Ani()
                .setId("ani-ova")
                .setTitle("订阅原始剧场版名")
                .setSeason(1)
                .setOva(true)
                .setScore(7.0)
                .setCover("fallback.jpg")
                .setReleaseDate(DateUtil.parse("2024-01-01"));
        AniUtil.ANI_LIST.add(ani);

        DownloadService downloadService = Mockito.mock(DownloadService.class);
        when(downloadService.getDownloadPath(ani)).thenReturn(movieDir.toString());

        PlayService playService = new PlayService(downloadService);
        PlayDetail detail = playService.getPlayDetail(new Ani().setId("ani-ova"));

        assertNotNull(detail);
        assertEquals("葬送的芙莉莲 剧场版", detail.getTitle());
        assertEquals("剧场版专属简介内容。", detail.getPlot());
        assertEquals(8.9, detail.getRating());
        assertEquals(2025, detail.getYear());
        assertEquals(List.of("动画", "奇幻"), detail.getGenres());
        assertEquals("剧场版 / OVA", detail.getSeasonTitle());
        assertTrue(detail.getPoster().endsWith("poster.jpg"));
    }

    private void createSparseVideo(Path path) throws Exception {
        try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "rw")) {
            raf.setLength(21L * 1024 * 1024);
        }
    }
}
