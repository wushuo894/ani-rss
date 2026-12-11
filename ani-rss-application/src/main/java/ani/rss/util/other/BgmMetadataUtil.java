package ani.rss.util.other;

import ani.rss.entity.BgmInfo;
import ani.rss.entity.Config;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import wushuo.tmdb.api.entity.Tmdb;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Bangumi 条目名称与季度元数据解析工具。
 */
public final class BgmMetadataUtil {
    private static final Config CONFIG = ConfigUtil.CONFIG;

    private static final List<String> SEASON_REGEX_LIST = List.of(
            // 第一季 第一期
            "第 ?([一二三四五六七八九十百千]+) ?[季期]",
            // Season 1
            "[Ss]eason ?(\\d+)",
            // 1st Season
            "(\\d+)(st|nd|rd|th) ?[Ss]eason",
            // S1 S01
            "[Ss](\\d+)$"
    );

    private BgmMetadataUtil() {
    }

    /**
     * 按配置偏好获取最终展示标题（中文名或日文原名）。
     */
    public static String getFinalName(BgmInfo bgmInfo) {
        Boolean bgmJpName = CONFIG.getBgmJpName();

        String name = bgmInfo.getName();
        String nameCn = bgmInfo.getNameCn();
        String title = StrUtil.blankToDefault(nameCn, name);

        if (Boolean.TRUE.equals(bgmJpName)) {
            title = name;
        }

        if (StrUtil.isBlank(title)) {
            title = "无标题";
        }

        return title.trim();
    }

    /**
     * 按年份与 TMDB 规则生成最终标题。
     */
    public static String getFinalName(BgmInfo bgmInfo, Tmdb tmdb) {
        Boolean titleYear = CONFIG.getTitleYear();

        String title = getFinalName(bgmInfo);
        Date date = bgmInfo.getDate();

        if (Boolean.TRUE.equals(titleYear)) {
            title = StrFormatter.format("{} ({})", title, DateUtil.year(date));
        }

        return TmdbUtils.getFinalName(title, tmdb);
    }

    /**
     * 依次从标签、中文名、原名和别名推断季度编号，未匹配时返回 1。
     */
    public static Integer getSeasonByBgmInfo(BgmInfo bgmInfo) {
        String name = bgmInfo.getName();
        String nameCn = bgmInfo.getNameCn();
        List<BgmInfo.Tag> tags = ObjectUtil.defaultIfNull(bgmInfo.getTags(), new ArrayList<>());
        List<JsonObject> infobox = ObjectUtil.defaultIfNull(bgmInfo.getInfobox(), new ArrayList<>());

        // 从标签获取季
        for (BgmInfo.Tag tag : tags) {
            int season = getSeasonByName(tag.getName());
            if (season > 1) {
                return season;
            }
        }

        // 从中文标题获取季
        if (StrUtil.isNotBlank(nameCn)) {
            int season = getSeasonByName(nameCn);
            if (season > 1) {
                return season;
            }
        }

        // 从原标题获取季
        if (StrUtil.isNotBlank(name)) {
            int season = getSeasonByName(name);
            if (season > 1) {
                return season;
            }
        }

        // 从别名获取
        for (JsonObject jsonObject : infobox) {
            JsonElement keyEl = jsonObject.get("key");
            if (keyEl == null || !"别名".equals(keyEl.getAsString())) {
                continue;
            }
            JsonArray value = jsonObject.getAsJsonArray("value");
            if (value == null) {
                continue;
            }
            for (JsonElement jsonElement : value.asList()) {
                JsonObject item = jsonElement.getAsJsonObject();
                JsonElement vEl = item.get("v");
                if (vEl == null) {
                    continue;
                }
                int season = getSeasonByName(vEl.getAsString());
                if (season > 1) {
                    return season;
                }
            }
        }

        // 都未匹配到 返回季度 1
        return 1;
    }

    /**
     * 从标题文本中解析季度编号，默认返回 1。
     */
    public static Integer getSeasonByName(String name) {
        int season = 1;
        if (StrUtil.isBlank(name)) {
            return season;
        }

        for (String regex : SEASON_REGEX_LIST) {
            if (!ReUtil.contains(regex, name)) {
                continue;
            }

            try {
                String s = ReUtil.get(regex, name, 1);
                if (NumberUtil.isInteger(s)) {
                    season = Integer.parseInt(s);
                } else {
                    season = Convert.chineseToNumber(s);
                }
            } catch (Exception ignored) {
            }
        }
        return season;
    }
}
