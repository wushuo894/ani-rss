package ani.rss.util.other;

import ani.rss.entity.Ani;
import ani.rss.entity.Config;
import ani.rss.entity.Item;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RenameUtilTest {

    private String originalRenameTemplate;
    private Boolean originalSkip5;
    private Integer originalMaxFileNameBytes;
    private Boolean originalRenameDelYear;
    private Boolean originalRenameDelTmdbId;

    @BeforeEach
    void setUp() {
        Config config = ConfigUtil.CONFIG;
        originalRenameTemplate = config.getRenameTemplate();
        originalSkip5 = config.getSkip5();
        originalMaxFileNameBytes = config.getMaxFileNameBytes();
        originalRenameDelYear = config.getRenameDelYear();
        originalRenameDelTmdbId = config.getRenameDelTmdbId();

        config.setRenameTemplate("${title} S${seasonFormat}E${episodeFormat}");
        config.setSkip5(true);
        config.setMaxFileNameBytes(0);
        config.setRenameDelYear(false);
        config.setRenameDelTmdbId(false);
    }

    @AfterEach
    void tearDown() {
        Config config = ConfigUtil.CONFIG;
        config.setRenameTemplate(originalRenameTemplate);
        config.setSkip5(originalSkip5);
        config.setMaxFileNameBytes(originalMaxFileNameBytes);
        config.setRenameDelYear(originalRenameDelYear);
        config.setRenameDelTmdbId(originalRenameDelTmdbId);
    }

    private Ani baseAni() {
        return new Ani()
                .setTitle("葬送的芙莉莲")
                .setSeason(1)
                .setOffset(0)
                .setOva(false)
                .setBgmUrl("https://bgm.tv/subject/400602")
                .setCustomEpisode(false)
                .setCustomRenameTemplateEnable(false);
    }

    @Test
    void renameMatchesCommonFansubFormats() {
        Ani ani = baseAni();
        List<String[]> cases = List.of(
                new String[]{"[LoliHouse] Sousou no Frieren - 01 [WebRip 1080p][ABCDEF12]", "1.0", "葬送的芙莉莲 S01E01"},
                new String[]{"[ANi] 葬送的芙莉莲 - 12 [1080P][Baha]", "12.0", "葬送的芙莉莲 S01E12"},
                new String[]{"[字幕组] 葬送的芙莉莲 [06v2][1080p]", "6.0", "葬送的芙莉莲 S01E06"},
                new String[]{"[字幕组] 葬送的芙莉莲 【08】", "8.0", "葬送的芙莉莲 S01E08"},
                new String[]{"[字幕组] 葬送的芙莉莲 第09话 1080p", "9.0", "葬送的芙莉莲 S01E09"},
                new String[]{"[字幕组] 葬送的芙莉莲 EP11 [1080p]", "11.0", "葬送的芙莉莲 S01E11"}
        );

        for (String[] tc : cases) {
            Item item = new Item().setTitle(tc[0]).setSubgroup("LoliHouse");
            assertTrue(RenameUtil.rename(ani, item), "应成功匹配标题: " + tc[0]);
            assertEquals(Double.parseDouble(tc[1]), item.getEpisode(), "集数不匹配: " + tc[0]);
            assertEquals(tc[2], item.getReName(), "重命名结果不匹配: " + tc[0]);
        }
    }

    @Test
    void renameAppliesOffsetAndCustomTemplate() {
        Ani ani = baseAni()
                .setSeason(2)
                .setOffset(-12)
                .setCustomRenameTemplateEnable(true)
                .setCustomRenameTemplate("[${subgroup}] ${title} S${seasonFormat}E${episodeFormat} ${resolution}");
        Item item = new Item()
                .setTitle("[桜都字幕组] 葬送的芙莉莲 - 15 [1080p]")
                .setSubgroup("桜都字幕组");

        assertTrue(RenameUtil.rename(ani, item));
        assertEquals(3.0, item.getEpisode());
        assertEquals("[桜都字幕组] 葬送的芙莉莲 S02E03 1080p", item.getReName());
    }

    @Test
    void renameRespectsSkipHalfEpisodeConfig() {
        Ani ani = baseAni();
        Item half = new Item().setTitle("[LoliHouse] 葬送的芙莉莲 - 12.5 [1080p]").setSubgroup("LoliHouse");

        ConfigUtil.CONFIG.setSkip5(true);
        assertFalse(RenameUtil.rename(ani, half));

        ConfigUtil.CONFIG.setSkip5(false);
        assertTrue(RenameUtil.rename(ani, half));
        assertEquals(12.5, half.getEpisode());
        assertEquals("葬送的芙莉莲 S01E12.5", half.getReName());
    }

    @Test
    void renameSupportsCustomEpisodeRegexAndOva() {
        Ani customAni = baseAni()
                .setCustomEpisode(true)
                .setCustomEpisodeStr("Episode_(\\d+)")
                .setCustomEpisodeGroupIndex(1);
        Item customItem = new Item().setTitle("Frieren_Episode_07_HEVC").setSubgroup("Test");
        assertTrue(RenameUtil.rename(customAni, customItem));
        assertEquals(7.0, customItem.getEpisode());
        assertEquals("葬送的芙莉莲 S01E07", customItem.getReName());

        Ani ovaAni = baseAni().setOva(true).setTitle("剧场版 铃芽之旅");
        Item ovaItem = new Item().setTitle("Suzume.2022.1080p");
        assertTrue(RenameUtil.rename(ovaAni, ovaItem));
        assertEquals("剧场版 铃芽之旅", ovaItem.getReName());
    }

    @Test
    void renameTruncatesByUtf8BytesSafely() {
        Ani ani = baseAni().setTitle("葬送的芙莉莲");
        Item item = new Item().setTitle("[LoliHouse] 葬送的芙莉莲 - 01 [1080p]").setSubgroup("LoliHouse");

        // "葬送的芙莉莲" 共 18 字节，限制 19 字节（落到空格后），应去尾空格得 "葬送的芙莉莲"
        ConfigUtil.CONFIG.setMaxFileNameBytes(19);
        assertTrue(RenameUtil.rename(ani, item));
        assertEquals("葬送的芙莉莲", item.getReName());

        // 限制 10 字节（落到第 4 个汉字中间），应退回到第 3 个汉字末尾（9 字节）避免乱码
        ConfigUtil.CONFIG.setMaxFileNameBytes(10);
        assertTrue(RenameUtil.rename(ani, item));
        assertEquals("葬送的", item.getReName());
    }
}
