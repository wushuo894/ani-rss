package ani.rss.offset;

import ani.rss.entity.Ani;
import ani.rss.entity.Item;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OffsetTest {

    @Test
    void autoOffsetAlignsToEpisodeOne() {
        AutoOffset offset = new AutoOffset();
        Ani ani = new Ani().setSeason(2);

        assertEquals(0, offset.getOffset(ani, List.of()));

        // RSS 从第 13 集开始，AutoOffset 应偏移 -12 使之对齐第 1 集
        List<Item> integerItems = List.of(
                new Item().setEpisode(13.0),
                new Item().setEpisode(14.0)
        );
        assertEquals(-12, offset.getOffset(ani, integerItems));
        assertEquals(2, ani.getSeason());

        // RSS 最小集为 12.5 时应偏移 -12 对齐到 0.5
        List<Item> halfItems = List.of(
                new Item().setEpisode(12.5),
                new Item().setEpisode(13.0)
        );
        assertEquals(-12, offset.getOffset(ani, halfItems));
    }

    @Test
    void continuousSeasonOffsetSetsSeasonOne() {
        // 模拟跨季连续编号目标首集为第 13 集
        BaseOffset continuousOffset = ani -> 13;
        Ani ani = new Ani().setSeason(2);

        List<Item> rssFrom25 = List.of(
                new Item().setEpisode(25.0),
                new Item().setEpisode(26.0)
        );
        assertEquals(-12, continuousOffset.getOffset(ani, rssFrom25));
        assertEquals(1, ani.getSeason());

        // 目标首集为 13 且最小集为 0.5 时，偏移 12 使之对齐到 12.5
        Ani aniHalf = new Ani().setSeason(2);
        assertEquals(12, continuousOffset.getOffset(aniHalf, List.of(new Item().setEpisode(0.5))));
        assertEquals(1, aniHalf.getSeason());
    }
}
