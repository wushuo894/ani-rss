package ani.rss.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * 关于
 */
@Data
@Accessors(chain = true)
@Schema(description = "关于")
public class About implements Serializable {
    /**
     * 版本
     */
    @Schema(description = "版本")
    private String version;

    /**
     * 构建信息
     */
    @Schema(description = "Git信息")
    private GitInfo gitInfo;
}
