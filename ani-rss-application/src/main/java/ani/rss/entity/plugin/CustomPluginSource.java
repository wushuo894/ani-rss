package ani.rss.entity.plugin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * 第三方插件源配置项
 */
@Data
@Accessors(chain = true)
@Schema(description = "第三方插件源")
public class CustomPluginSource implements Serializable {

    /**
     * 插件源名称
     */
    @Schema(description = "插件源名称")
    private String name;

    /**
     * 插件源 JSON 地址（仅支持 http / https）
     */
    @Schema(description = "插件源地址")
    private String url;

    /**
     * 是否启用
     */
    @Schema(description = "是否启用")
    private Boolean enabled = true;
}
