package ani.rss.entity.plugin;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.*;

/**
 * 插件源索引响应（对应 plugins.json）
 */
@Data
@Accessors(chain = true)
public class PluginSource implements Serializable {

    /**
     * 分类标签列表
     */
    private List<String> tags = new ArrayList<>();

    /**
     * 插件列表
     */
    private List<PluginInfo> plugins = new ArrayList<>();

    /**
     * 当前运行的 ani-rss 版本号
     */
    private String currentAniVersion;

    /**
     * 追加合并多个插件源的标签与插件列表（不去重，合并完成后按需调用 {@link #distinct()}）
     */
    public PluginSource merge(Collection<PluginSource> others) {
        if (CollUtil.isEmpty(others)) {
            return this;
        }

        if (!(this.tags instanceof ArrayList)) {
            this.tags = new ArrayList<>(CollUtil.emptyIfNull(this.tags));
        }
        if (!(this.plugins instanceof ArrayList)) {
            this.plugins = new ArrayList<>(CollUtil.emptyIfNull(this.plugins));
        }

        others.stream()
                .filter(Objects::nonNull)
                .forEach(other -> {
                    CollUtil.emptyIfNull(other.getTags()).stream()
                            .map(StrUtil::trim)
                            .filter(StrUtil::isNotBlank)
                            .forEach(this.tags::add);
                    CollUtil.emptyIfNull(other.getPlugins()).stream()
                            .filter(Objects::nonNull)
                            .forEach(this.plugins::add);
                });

        return this;
    }

    /**
     * 对标签与插件列表执行保序去重（按 filename 与 id 保留先出现的条目）
     */
    public PluginSource distinct() {
        this.tags = CollUtil.distinct(this.tags);

        List<PluginInfo> distinctPlugins = CollUtil.distinct(
                this.plugins,
                plugin -> StrUtil.trimToEmpty(plugin.getFilename()).toLowerCase(Locale.ROOT),
                false
        );
        this.plugins = CollUtil.distinct(
                distinctPlugins,
                plugin -> StrUtil.blankToDefault(StrUtil.trim(plugin.getId()), StrUtil.trimToEmpty(plugin.getFilename()))
                        .toLowerCase(Locale.ROOT),
                false
        );
        return this;
    }
}
