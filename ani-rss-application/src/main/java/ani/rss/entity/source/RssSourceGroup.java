package ani.rss.entity.source;

import ani.rss.entity.GroupRegex;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 统一字幕组信息
 */
@Data
@Accessors(chain = true)
@Schema(description = "统一字幕组信息")
public class RssSourceGroup implements Serializable {

    @Schema(description = "字幕组 ID")
    private String id;

    @Schema(description = "字幕组名称")
    private String name;

    @Schema(description = "RSS 订阅地址")
    private String rss;

    @Schema(description = "Bangumi 番剧 ID")
    private String bgmId;

    @Schema(description = "Bangumi 番剧链接")
    private String bgmUrl;

    @Schema(description = "用于批量归组的番剧标识（同番剧多字幕组自动合并为备用 RSS）")
    private String animeKey;

    @Schema(description = "更新日期文案（Mikan 直接提供的更新日）")
    private String updateDay;

    @Schema(description = "最近更新时间")
    private Date lastUpdatedAt;

    @Schema(description = "资源项列表")
    private List<RssSourceItem> items = new ArrayList<>();

    @Schema(description = "自动提取的匹配规则与标签")
    private GroupRegex groupRegex;
}
