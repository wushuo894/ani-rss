package ani.rss.util.other;

import ani.rss.entity.Ani;
import ani.rss.entity.Config;
import ani.rss.entity.Item;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ItemsUtilTest {

    private Boolean originalOmit;
    private Boolean originalStandbyRss;
    private Boolean originalCoexist;

    @BeforeEach
    void setUp() {
        Config config = ConfigUtil.CONFIG;
        originalOmit = config.getOmit();
        originalStandbyRss = config.getStandbyRss();
        originalCoexist = config.getCoexist();
    }

    @AfterEach
    void tearDown() {
        Config config = ConfigUtil.CONFIG;
        config.setOmit(originalOmit);
        config.setStandbyRss(originalStandbyRss);
        config.setCoexist(originalCoexist);
    }

    @Test
    void omitListDetectsMissingEpisodes() {
        ConfigUtil.CONFIG.setOmit(true);
        Ani ani = new Ani().setOmit(true).setOva(false);

        List<Item> items = List.of(
                new Item().setEpisode(1.0),
                new Item().setEpisode(2.0),
                new Item().setEpisode(4.0),
                new Item().setEpisode(6.0)
        );
        assertEquals(List.of(3, 5), ItemsUtil.omitList(ani, items));

        // 剧场版或关闭缺集检测时应返回空列表
        assertTrue(ItemsUtil.omitList(new Ani().setOmit(false).setOva(false), items).isEmpty());
        assertTrue(ItemsUtil.omitList(new Ani().setOmit(true).setOva(true), items).isEmpty());

        ConfigUtil.CONFIG.setOmit(false);
        assertTrue(ItemsUtil.omitList(ani, items).isEmpty());
    }

    @Test
    void currentEpisodeNumberHandlesCoexistAndDownloadNew() {
        ConfigUtil.CONFIG.setStandbyRss(true);
        ConfigUtil.CONFIG.setCoexist(true);

        List<Item> items = List.of(
                new Item().setEpisode(1.0).setMaster(true),
                new Item().setEpisode(2.5).setMaster(true),
                new Item().setEpisode(5.0).setMaster(true),
                new Item().setEpisode(6.0).setMaster(false)
        );

        // 共存模式下仅统计主 RSS，且过滤 x.5 集
        Ani normalAni = new Ani().setDownloadNew(false);
        assertEquals(2, ItemsUtil.currentEpisodeNumber(normalAni, items));

        // 仅下载最新模式下取最大集数
        Ani downloadNewAni = new Ani().setDownloadNew(true);
        assertEquals(5, ItemsUtil.currentEpisodeNumber(downloadNewAni, items));

        // 关闭共存模式时计入备用 RSS
        ConfigUtil.CONFIG.setCoexist(false);
        assertEquals(6, ItemsUtil.currentEpisodeNumber(downloadNewAni, items));
    }

    @Test
    void subgroupAndHalfEpisodeHelpers() {
        assertEquals("LoliHouse", ItemsUtil.getSubgroup(List.of(new Item().setTitle("[LoliHouse] Frieren - 01"))));
        assertEquals("未知字幕组", ItemsUtil.getSubgroup(List.of(new Item().setTitle("NoSubgroupTitle - 01"))));

        assertTrue(ItemsUtil.is5(12.5));
        assertTrue(ItemsUtil.is5(new Item().setEpisode(0.5)));
        assertFalse(ItemsUtil.is5(12.0));
        assertFalse(ItemsUtil.is5((Item) null));
        assertFalse(ItemsUtil.is5((Double) null));
    }
}
