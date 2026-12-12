package ani.rss.entity.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.ai.mcp.annotation.McpToolParam;

import java.io.Serializable;

/**
 * 统一 RSS 数据源字幕组列表查询参数
 */
@Data
@Accessors(chain = true)
@Schema(description = "统一 RSS 数据源字幕组列表查询参数")
public class RssSourceGroupQueryDTO implements Serializable {

    @Schema(description = "数据源标识：mikan / anibt / ag", defaultValue = "mikan")
    @McpToolParam(description = "数据源标识，可选值：mikan、anibt、ag")
    private String source;

    @Schema(description = "番剧查询凭证（来自目录接口返回的 items[].id：Mikan 为详情页 URL，AniBT/AG 为 bgmId）")
    @McpToolParam(description = "番剧查询凭证（目录接口返回的 items[].id）")
    private String id;
}
