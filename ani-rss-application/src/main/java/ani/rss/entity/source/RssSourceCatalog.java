package ani.rss.entity.source;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 统一 RSS 数据源番剧目录结构
 */
@Data
@Accessors(chain = true)
@Schema(description = "统一 RSS 数据源番剧目录")
public class RssSourceCatalog implements Serializable {

    @Schema(description = "数据源标识（mikan / anibt / ag）")
    private String source;

    @Schema(description = "对应 RssToAniDTO.type（mikan / ani-bt / anime-garden）")
    private String rssType;

    @Schema(description = "当前选中的季度标识")
    private String currentSeason;

    @Schema(description = "可选季度列表")
    private List<Season> seasons = new ArrayList<>();

    @Schema(description = "按星期分组的番剧列表")
    private List<Week> weeks = new ArrayList<>();

    @Schema(description = "番剧总数")
    private Integer totalItem = 0;

    /**
     * 统一季度选项
     */
    @Data
    @Accessors(chain = true)
    @Schema(description = "季度选项")
    public static class Season implements Serializable {

        @Schema(description = "季度值（提交给查询接口的 season 参数）")
        private String value;

        @Schema(description = "季度展示文案")
        private String label;

        @Schema(description = "年份（可选）")
        private Integer year;

        @Schema(description = "季度名（可选，如 春/夏/秋/冬）")
        private String season;

        @Schema(description = "是否为当前选中季度")
        private Boolean selected;
    }

    /**
     * 按星期分组的番剧列表
     */
    @Data
    @Accessors(chain = true)
    @Schema(description = "星期分组")
    public static class Week implements Serializable {

        @Schema(description = "星期标签")
        private String weekLabel;

        @Schema(description = "该星期下的番剧列表")
        private List<AnimeItem> items = new ArrayList<>();
    }

    /**
     * 统一番剧条目
     */
    @Data
    @Accessors(chain = true)
    @Schema(description = "番剧条目")
    public static class AnimeItem implements Serializable {

        @Schema(description = "用于查询字幕组的唯一凭证（Mikan 为番剧页 URL，AniBT/AG 为 bgmId）")
        private String id;

        @Schema(description = "Bangumi 番剧 ID")
        private String bgmId;

        @Schema(description = "Bangumi 番剧链接")
        private String bgmUrl;

        @Schema(description = "数据源番剧详情页链接")
        private String url;

        @Schema(description = "番剧标题")
        private String title;

        @Schema(description = "封面图片链接")
        private String cover;

        @Schema(description = "评分")
        private Double score;

        @Schema(description = "是否已在本地订阅")
        private Boolean exists;
    }
}
