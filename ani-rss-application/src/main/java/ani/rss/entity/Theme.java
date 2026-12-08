package ani.rss.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * 界面主题信息，用于主题列表展示和保存当前主题配置。
 */
@Data
@Accessors(chain = true)
@AllArgsConstructor
@NoArgsConstructor
public class Theme implements Serializable {

    public Theme(String name, String description, String url, List<String> tags) {
        this.name = name;
        this.description = description;
        this.url = url;
        this.tags = tags;
    }

    /**
     * 主题名称
     */
    private String name;

    /**
     * 主题作者
     */
    private String author;

    /**
     * 主题描述
     */
    private String description;

    /**
     * 主题 CSS 地址，默认主题为空
     */
    private String url;

    /**
     * 主题分类标签
     */
    private List<String> tags;

    private Long t = 0L;
}
