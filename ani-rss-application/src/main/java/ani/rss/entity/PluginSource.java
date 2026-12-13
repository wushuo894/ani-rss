package ani.rss.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * 插件源索引响应（对应 plugins.json）
 */
@Data
@Accessors(chain = true)
public class PluginSource implements Serializable {

    /**
     * 分类标签列表
     */
    private List<String> tags;

    /**
     * 插件列表
     */
    private List<PluginInfo> plugins;

    /**
     * 当前运行的 ani-rss 版本号
     */
    private String currentAniVersion;
}
