package ani.rss.entity.plugin;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 外部插件元信息（同时兼容插件 JAR 内 plugin.json 与插件源 plugins.json）
 */
@Data
@Accessors(chain = true)
public class PluginInfo implements Serializable {

    /**
     * 插件唯一标识（通常与 artifactId 一致）
     */
    private String id;

    /**
     * 插件名称
     */
    private String name;

    /**
     * 插件作者
     */
    private String author;

    /**
     * 插件简介
     */
    private String description;

    /**
     * GitHub 仓库所有者
     */
    private String owner;

    /**
     * GitHub 仓库名
     */
    private String repo;

    /**
     * 插件版本号（在插件源中表示最新可用版本，在 plugin.json 中表示当前版本）
     */
    private String version;

    /**
     * GitHub Release 中对应的更新包文件名
     */
    private String filename;

    /**
     * 要求的最低 ani-rss 版本
     */
    private String minVersion;

    /**
     * 插件主页或文档链接
     */
    private String homepage;

    /**
     * 插件类型（如 download / notification / webui）
     */
    private String type;

    /**
     * 分类标签
     */
    private List<String> tags;

    /**
     * 插件自定义参数（对应 plugin.json 中的 params 对象）
     */
    private Map<String, Object> params;

    /**
     * 运行期状态：本地是否已安装
     */
    private Boolean installed;

    /**
     * 运行期状态：本地已安装版本
     */
    private String installedVersion;

    /**
     * 运行期状态：是否存在可更新版本
     */
    private Boolean hasUpdate;

    /**
     * 运行期状态：当前 ani-rss 版本是否满足 minVersion
     */
    private Boolean compatible;

    /**
     * 来源名称（官方源或第三方源名称）
     */
    private String sourceName;

    /**
     * 是否来自第三方插件源
     */
    private Boolean thirdParty;
}
