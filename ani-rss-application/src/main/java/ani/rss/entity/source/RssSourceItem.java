package ani.rss.entity.source;

import ani.rss.commons.FileUtils;
import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.Date;
import java.util.Objects;

/**
 * 统一资源项信息
 */
@Data
@Accessors(chain = true)
@Schema(description = "统一资源项信息")
public class RssSourceItem implements Serializable {

    @Schema(description = "资源标题")
    private String title;

    @Schema(description = "磁力链接")
    private String magnet;

    @Schema(description = "种子下载地址（部分源提供）")
    private String torrent;

    @Schema(description = "文件大小（bytes）")
    private Long size;

    @Schema(description = "格式化后的文件大小")
    private String formatSize;

    @Schema(description = "发布时间")
    private Date publishedAt;

    /**
     * 补齐格式化大小（仅当 formatSize 为空且 size 有效时计算）
     *
     * @return 当前对象
     */
    public RssSourceItem normalizeSize() {
        if (StrUtil.isBlank(formatSize) && Objects.nonNull(size) && size > 0) {
            this.formatSize = FileUtils.formatSize(size, true);
        }
        return this;
    }
}
