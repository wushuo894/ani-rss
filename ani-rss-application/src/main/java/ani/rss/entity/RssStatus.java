package ani.rss.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

@Data
@Accessors(chain = true)
@Schema(description = "RSS 刷新任务实时状态")
public class RssStatus implements Serializable {
    @Schema(description = "是否正在刷新")
    private Boolean running;

    @Schema(description = "本轮待刷新订阅总数")
    private Integer total;

    @Schema(description = "本轮已完成数量")
    private Integer completed;

    @Schema(description = "当前正在刷新的订阅标题")
    private String currentTitle;

    public RssStatus() {
        this.running = false;
        this.total = 0;
        this.completed = 0;
        this.currentTitle = "";
    }
}
