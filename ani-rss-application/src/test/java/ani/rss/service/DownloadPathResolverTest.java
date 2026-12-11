package ani.rss.service;

import ani.rss.config.DefaultConfigFactory;
import ani.rss.entity.Ani;
import ani.rss.entity.Config;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.date.DateUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DownloadPathResolverTest {

    private final DownloadPathResolver resolver = new DownloadPathResolver();

    @Test
    void resolveHandlesQuarterRolloverInDecember() {
        Config config = DefaultConfigFactory.create()
                .setDownloadPathTemplate("/Media/Anime/${year}-${quarterFormat}-${quarterName}/${title}/Season ${season}");
        Ani ani = new Ani()
                .setTitle("葬送的芙莉莲")
                .setSeason(2)
                .setOva(false)
                .setCustomDownloadPath(false)
                .setBgmUrl("https://bgm.tv/subject/400602")
                .setReleaseDate(DateUtil.parseDate("2025-12-28"));

        // 12 月先行播出的番剧归入次年冬季（2026-01-冬）
        String path = resolver.resolve(ani, config);
        assertEquals("/Media/Anime/2026-01-冬/葬送的芙莉莲/Season 2", path);
    }

    @Test
    void resolveSupportsOvaAndCustomPath() {
        Config config = DefaultConfigFactory.create()
                .setDownloadPathTemplate("/Media/TV/${title}")
                .setOvaDownloadPathTemplate("/Media/Movies/${title} (${year})");

        Ani ova = new Ani()
                .setTitle("铃芽之旅")
                .setSeason(1)
                .setOva(true)
                .setCustomDownloadPath(false)
                .setBgmUrl("https://bgm.tv/subject/362577")
                .setReleaseDate(DateUtil.parseDate("2022-11-11"));
        assertEquals("/Media/Movies/铃芽之旅 (2022)", resolver.resolve(ova, config));

        Ani custom = new Ani()
                .setTitle("自定义番剧")
                .setSeason(1)
                .setOva(false)
                .setCustomDownloadPath(true)
                .setCustomDownloadPathTemplate("/Custom/${letter}/${title}/S${seasonFormat}")
                .setBgmUrl("https://bgm.tv/subject/100001")
                .setReleaseDate(DateUtil.parseDate("2026-04-05"));
        String customPath = resolver.resolve(custom, config);
        assertTrue(customPath.startsWith("/Custom/"));
        assertTrue(customPath.endsWith("/自定义番剧/S01"));
    }

    @Test
    void configSnapshotIsIsolatedFromGlobalMutation() {
        Config snapshot = ConfigUtil.snapshot();
        assertNotSame(ConfigUtil.CONFIG, snapshot);
        String original = ConfigUtil.CONFIG.getDownloadPathTemplate();
        snapshot.setDownloadPathTemplate("/tmp/mutated-in-snapshot");
        assertEquals(original, ConfigUtil.CONFIG.getDownloadPathTemplate());
    }
}
