package ani.rss.enums;

import cn.hutool.core.util.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 番剧 RSS 数据源类型枚举
 */
@Getter
@AllArgsConstructor
public enum RssSourceTypeEnum {

    /**
     * 蜜柑计划（Mikan）
     */
    MIKAN("mikan", "mikan", "Mikan", List.of("mikan")),

    /**
     * AniBT
     */
    ANIBT("anibt", "ani-bt", "AniBT", List.of("anibt", "ani-bt", "ani_bt")),

    /**
     * AnimeGarden（AG）
     */
    ANIME_GARDEN("ag", "anime-garden", "AnimeGarden", List.of("ag", "anime-garden", "anime_garden", "animegarden"));

    /**
     * 统一接口规范标识
     */
    private final String code;

    /**
     * 对应 RssToAniDTO.type 的类型名
     */
    private final String rssType;

    /**
     * 展示名称
     */
    private final String label;

    /**
     * 允许解析的别名列表
     */
    private final List<String> aliases;

    /**
     * 根据字符串解析数据源类型，兼容规范码与常见别名
     *
     * @param source 数据源标识（如 mikan、anibt、ani-bt、ag、anime-garden）
     * @return 对应的枚举值
     */
    public static RssSourceTypeEnum from(String source) {
        if (StrUtil.isBlank(source)) {
            throw new IllegalArgumentException("数据源 source 不能为空，可选值: mikan、anibt、ag");
        }
        String normalized = source.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(item -> item.aliases.contains(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        StrUtil.format("不支持的数据源: {}，可选值: mikan、anibt、ag", source)
                ));
    }
}
