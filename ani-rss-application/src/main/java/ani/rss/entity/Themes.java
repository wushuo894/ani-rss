package ani.rss.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * 主题仓库的索引信息，包含可用分类和主题列表。
 */
@Data
@Accessors(chain = true)
public class Themes implements Serializable {
    /**
     * 可用于筛选主题的分类标签
     */
    private List<String> tags;

    /**
     * 可供用户选择的主题
     */
    private List<Theme> themes;
}
