package ani.rss.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 番剧播放详情（优先读取本地刮削 NFO 与图片，缺失时回退订阅数据）
 */
@Data
@Accessors(chain = true)
@Schema(description = "番剧播放详情")
public class PlayDetail implements Serializable {

    @Schema(description = "订阅对象")
    private Ani ani;

    @Schema(description = "展示标题")
    private String title;

    @Schema(description = "剧情简介")
    private String plot;

    @Schema(description = "评分")
    private Double rating;

    @Schema(description = "首播年份")
    private Integer year;

    @Schema(description = "首播日期（yyyy-MM-dd，优先取本地刮削 NFO）")
    private String premiered;

    @Schema(description = "单集/影片时长（分钟，取自本地刮削主 NFO）")
    private Integer runtime;

    @Schema(description = "当前季数")
    private Integer season;

    @Schema(description = "季标题")
    private String seasonTitle;

    @Schema(description = "类型标签")
    private List<String> genres = new ArrayList<>();

    @Schema(description = "海报路径（本地 poster 文件或订阅封面）")
    private String poster;

    @Schema(description = "背景剧照本地路径（fanart）")
    private String backdrop;

    @Schema(description = "透明标题 Logo 本地路径（clearlogo）")
    private String logo;

    @Schema(description = "已下载视频列表")
    private List<PlayItem> items = new ArrayList<>();

    @Schema(description = "是否已安装并启用网页播放器插件")
    private Boolean playerInstalled = false;
}
