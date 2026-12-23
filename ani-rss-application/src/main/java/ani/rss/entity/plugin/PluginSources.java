package ani.rss.entity.plugin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * 插件源配置响应（内置官方源 + 第三方插件源列表）
 */
@Data
@Accessors(chain = true)
@Schema(description = "插件源配置")
public class PluginSources implements Serializable {

    /**
     * 内置官方插件源
     */
    @Schema(description = "内置官方插件源")
    private CustomPluginSource official;

    /**
     * 第三方插件源列表
     */
    @Schema(description = "第三方插件源列表")
    private List<CustomPluginSource> custom;
}
