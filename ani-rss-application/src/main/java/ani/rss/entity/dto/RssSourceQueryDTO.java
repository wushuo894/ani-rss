package ani.rss.entity.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.ai.mcp.annotation.McpToolParam;

import java.io.Serializable;

/**
 * 统一 RSS 数据源番剧列表查询参数
 */
@Data
@Accessors(chain = true)
@Schema(description = "统一 RSS 数据源番剧列表查询参数")
public class RssSourceQueryDTO implements Serializable {

    @Schema(description = "数据源标识：mikan / anibt / ag", defaultValue = "mikan")
    @McpToolParam(description = "数据源标识，可选值：mikan、anibt、ag")
    private String source;

    @Schema(description = "关键词搜索（Mikan 支持 'id: 1234' 精准查询，AniBT 支持标题搜索）")
    @McpToolParam(required = false, description = "番剧搜索关键词（可选）")
    private String text;

    @Schema(description = "季度筛选（如 Mikan: '2026 春'，AniBT: '2026-spring'）")
    @McpToolParam(required = false, description = "季度标识（可选，从上一次返回的 seasons[].value 获取）")
    private String season;

    @Schema(description = "年份（可选，Mikan 兼容字段）")
    @McpToolParam(required = false, description = "年份（可选，例如 2026）")
    private Integer year;

    @Schema(description = "Bangumi 番剧链接（可选，用于按 BGM 定位单部番剧）")
    @McpToolParam(required = false, description = "Bangumi 番剧链接（可选）")
    private String bgmUrl;
}
