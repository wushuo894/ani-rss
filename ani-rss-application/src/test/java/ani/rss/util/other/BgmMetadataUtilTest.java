package ani.rss.util.other;

import ani.rss.entity.BgmInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BgmMetadataUtilTest {

    private Boolean originalBgmJpName;

    @BeforeEach
    void setUp() {
        originalBgmJpName = ConfigUtil.CONFIG.getBgmJpName();
    }

    @AfterEach
    void tearDown() {
        ConfigUtil.CONFIG.setBgmJpName(originalBgmJpName);
    }

    @Test
    void parseSeasonFromVariousTitles() {
        assertEquals(2, BgmMetadataUtil.getSeasonByName("葬送的芙莉莲 第二季"));
        assertEquals(3, BgmMetadataUtil.getSeasonByName("Re:Zero Season 3"));
        assertEquals(4, BgmMetadataUtil.getSeasonByName("My Hero Academia 4th Season"));
        assertEquals(2, BgmMetadataUtil.getSeasonByName("Frieren S02"));
        assertEquals(1, BgmMetadataUtil.getSeasonByName("普通单季作品"));
        assertEquals(1, BgmMetadataUtil.getSeasonByName(""));
    }

    @Test
    void parseSeasonFromBgmInfoPriority() {
        BgmInfo info = new BgmInfo()
                .setName("Original Title")
                .setNameCn("中文标题 第三季")
                .setTags(List.of(new BgmInfo.Tag().setName("奇幻")));
        assertEquals(3, BgmMetadataUtil.getSeasonByBgmInfo(info));
    }

    @Test
    void resolveFinalNameByPreference() {
        BgmInfo info = new BgmInfo()
                .setName("Sousou no Frieren")
                .setNameCn("葬送的芙莉莲");

        ConfigUtil.CONFIG.setBgmJpName(false);
        assertEquals("葬送的芙莉莲", BgmMetadataUtil.getFinalName(info));

        ConfigUtil.CONFIG.setBgmJpName(true);
        assertEquals("Sousou no Frieren", BgmMetadataUtil.getFinalName(info));

        ConfigUtil.CONFIG.setBgmJpName(false);
        assertEquals("无标题", BgmMetadataUtil.getFinalName(new BgmInfo()));
    }
}
