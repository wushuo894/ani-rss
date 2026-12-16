package ani.rss.util.other;

import ani.rss.commons.NumberFormatUtils;
import ani.rss.entity.*;
import ani.rss.enums.StringEnum;
import cn.hutool.core.lang.Opt;
import cn.hutool.core.lang.func.Func1;
import cn.hutool.core.lang.func.LambdaUtil;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import wushuo.tmdb.api.entity.Tmdb;
import wushuo.tmdb.api.entity.TmdbEpisode;

import java.nio.charset.StandardCharsets;
import java.util.*;

@Slf4j
public class RenameUtil {
    private static final Config CONFIG = ConfigUtil.CONFIG;
    public static final String REG_STR = "(.*|\\[.*])(( - |Vol |[Ee][Pp]?)\\d+(\\.5)?( ?\\(\\d+\\))?|【\\d+(\\.5)?】|\\[\\d+(\\.5)?( ?\\(\\d+\\))?( ?[vV]\\d)?( ?END)?( ?完)?( ?FIN)?]|第\\d+(\\.5)?[话話集]( - END)?|^\\[TOC].* \\d+|^六四位元字幕组.*★\\d+(\\.5)?★)";

    public static Boolean rename(Ani ani, Item item) {
        int offset = ani.getOffset();
        int season = ani.getSeason();
        String title = ani.getTitle();
        Boolean ova = ani.getOva();

        if (ova) {
            title = renameDel(title);
            item.setReName(truncateFileName(title));
            return true;
        }

        Boolean customEpisode = ani.getCustomEpisode();
        String customEpisodeStr = ani.getCustomEpisodeStr();
        Integer customEpisodeGroupIndex = ani.getCustomEpisodeGroupIndex();
        String renameTemplate = getRenameTemplate(ani);

        String subgroup = item.getSubgroup();
        subgroup = StrUtil.blankToDefault(subgroup, "未知字幕组");

        String itemTitle = item.getTitle();
        itemTitle = itemTitle.replace("\n", " ").trim();
        itemTitle = itemTitle.replace("\t", " ").trim();
        // 去除结尾的 8 位 Hash
        itemTitle = itemTitle.replaceAll("\\[([A-Z]|\\d){8}]$", "").trim();

        String e;
        // 是否使用自定义剧规则
        if (customEpisode) {
            e = ReUtil.get(customEpisodeStr, itemTitle, customEpisodeGroupIndex);
        } else {
            e = ReUtil.get(REG_STR, itemTitle, 2);
        }

        if (StrUtil.isBlank(e)) {
            return false;
        }

        String episodeStr = ReUtil.get("\\d+(\\.5)?", e, 0);
        if (StrUtil.isBlank(episodeStr)) {
            return false;
        }

        double episode = Double.parseDouble(episodeStr) + offset;
        item.setEpisode(episode);

        String seasonFormat = String.format("%02d", season);
        String episodeFormat = String.format("%02d", (int) episode);

        episodeStr = String.valueOf((int) episode);

        // x.5
        boolean is5 = ItemsUtil.is5(episode);

        boolean skip5 = CONFIG.getSkip5();
        if (skip5 && is5) {
            return false;
        }

        if (is5) {
            episodeFormat = episodeFormat + ".5";
            episodeStr = episodeStr + ".5";
        }

        itemTitle = getName(itemTitle);

        String resolution = getResolution(itemTitle);
        String tmdbId = Optional.ofNullable(ani.getTmdb())
                .map(Tmdb::getId)
                .filter(StrUtil::isNotBlank)
                .orElse("");

        renameTemplate = renameTemplate.replace("${seasonFormat}", seasonFormat);
        renameTemplate = renameTemplate.replace("${episodeFormat}", episodeFormat);
        renameTemplate = renameTemplate.replace("${season}", String.valueOf(season));
        renameTemplate = renameTemplate.replace("${episode}", episodeStr);
        renameTemplate = renameTemplate.replace("${subgroup}", subgroup);
        renameTemplate = renameTemplate.replace("${itemTitle}", itemTitle);
        renameTemplate = renameTemplate.replace("${resolution}", resolution);
        renameTemplate = renameTemplate.replace("${tmdbid}", tmdbId);
        renameTemplate = renameTemplate.replace("${title}", title);

        renameTemplate = replaceEpisodeTitle(renameTemplate, episode, ani);

        String bgmId = BgmUtil.getSubjectId(ani);
        renameTemplate = renameTemplate.replace("${bgmId}", bgmId);

        if (renameTemplate.contains("${jpTitle}")) {
            String jpTitle = getJpTitle(ani);
            renameTemplate = renameTemplate.replace("${jpTitle}", jpTitle);
        }

        List<Func1<Ani, Object>> list = List.of(
                Ani::getThemoviedbName
        );

        renameTemplate = replaceField(renameTemplate, ani, list);

        renameTemplate = renameDel(renameTemplate);

        String reName = getName(renameTemplate);

        item.setReName(truncateFileName(reName));
        return true;
    }

    /**
     * 按 UTF-8 字节数截取主文件名，配置为空或小于等于 0 时不截断。
     */
    private static String truncateFileName(String name) {
        int limit = CONFIG.getMaxFileNameBytes();
        if (limit <= 0) {
            return name;
        }

        byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= limit) {
            return name;
        }

        int end = limit;
        // 若截断位置在多字节字符中间，退到该字符首字节再截取。
        while (end > 0 && (bytes[end] & 0xC0) == 0x80) {
            end--;
        }
        return new String(bytes, 0, end, StandardCharsets.UTF_8).trim();
    }

    /**
     * 获取重命名模板
     *
     * @param ani 订阅
     * @return 重命名模版
     */
    public static String getRenameTemplate(Ani ani) {
        String renameTemplate = CONFIG.getRenameTemplate();

        Boolean customRenameTemplateEnable = ani.getCustomRenameTemplateEnable();
        String customRenameTemplate = ani.getCustomRenameTemplate();

        if (customRenameTemplateEnable) {
            renameTemplate = customRenameTemplate;
        }

        if (StrUtil.isBlank(renameTemplate)) {
            renameTemplate = "${title} S${seasonFormat}E${episodeFormat}";
        }
        return renameTemplate;
    }

    public static <T> String replaceField(String template, T object, List<Func1<T, Object>> list) {
        if (Objects.isNull(object)) {
            return template;
        }
        for (Func1<T, Object> func1 : list) {
            try {
                String fieldName = LambdaUtil.getFieldName(func1);
                String s = StrFormatter.format("${{}}", fieldName);
                String v = func1.callWithRuntimeException(object).toString();
                template = template.replace(s, v);
            } catch (Exception ignored) {
            }
        }
        return template;
    }

    /**
     * 替换集标题
     *
     * @param template 模板
     * @param episode  集数
     * @param ani      订阅
     * @return 替换结果
     */
    public static String replaceEpisodeTitle(String template, Double episode, Ani ani) {
        boolean is5 = ItemsUtil.is5(episode);

        Map<Integer, TmdbEpisode> episodeTitleMap = new HashMap<>();
        Map<Integer, BgmEpisodes.BgmEpisode> bgmEpisodeTitleMap = new HashMap<>();

        if (template.contains("${episodeTitle}")) {
            episodeTitleMap = TmdbUtils.getEpisodeTitleMap(ani);
        }

        if (template.contains("${bgmEpisodeTitle}") || template.contains("${bgmJpEpisodeTitle}")) {
            bgmEpisodeTitleMap = BgmUtil.getEpisodeTitleMap(ani);
        }

        String defaultEpisodeTitle = "第" + NumberFormatUtils.format(episode, 1, 0) + "集";

        String episodeTitle = defaultEpisodeTitle,
                bgmEpisodeTitle = defaultEpisodeTitle,
                bgmJpEpisodeTitle = defaultEpisodeTitle;

        if (!is5) {
            int episodeInt = episode.intValue();
            if (episodeTitleMap.containsKey(episodeInt)) {
                episodeTitle = episodeTitleMap.get(episodeInt).getName();
            }

            if (bgmEpisodeTitleMap.containsKey(episodeInt)) {
                BgmEpisodes.BgmEpisode bgmEpisode = bgmEpisodeTitleMap.get(episodeInt);
                bgmEpisodeTitle = bgmEpisode.getNameCn();
                bgmJpEpisodeTitle = bgmEpisode.getName();
            }
        }

        template = template.replace("${episodeTitle}", episodeTitle);
        template = template.replace("${bgmEpisodeTitle}", bgmEpisodeTitle);
        template = template.replace("${bgmJpEpisodeTitle}", bgmJpEpisodeTitle);

        return template;
    }


    /**
     * 获取bgm日语标题
     *
     * @param ani 订阅
     * @return 日语标题
     */
    public static String getJpTitle(Ani ani) {
        return Opt.ofNullable(ani)
                .map(Ani::getJpTitle)
                .filter(StrUtil::isNotBlank)
                .orElseGet(() -> {
                    BgmInfo bgmInfo = BgmUtil.getBgmInfo(ani, true);
                    String name = bgmInfo.getName();
                    ani.setJpTitle(name);
                    return name;
                });
    }

    /**
     * 获取分辨率
     *
     * @param itemTitle 标题
     * @return 分辨率
     */
    private static String getResolution(String itemTitle) {
        Map<String, String> stringStringMap = Map.of(
                "1920x1080", "1080p",
                "3840x2160", "2160p",
                "1280x720", "720p"
        );
        for (String s : stringStringMap.keySet()) {
            itemTitle = itemTitle.replace(s, stringStringMap.get(s));
        }

        String resolutionReg = "(720|1080|2160)[Pp]";
        String resolution = "none";
        if (ReUtil.contains(resolutionReg, itemTitle)) {
            resolution = ReUtil.get(resolutionReg, itemTitle, 0).toLowerCase();
        }
        return resolution;
    }

    public static String getName(String s) {
        if (StrUtil.isBlank(s)) {
            return "";
        }

        s = s.replace("1/2", "½");

        Map<String, String> map = Map.of(
                "/", " ",
                "\\", " ",
                ":", "：",
                "?", "？",
                "|", "｜",
                "*", " ",
                "<", " ",
                ">", " ",
                "\"", " "
        );

        for (Map.Entry<String, String> entry : map.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            s = s.replace(key, value);
        }
        while (s.contains("  ")) {
            s = s.replace("  ", " ");
        }
        return s.trim();
    }

    /**
     * 重命名剔除tmdbid与年份
     *
     * @param title 标题
     * @return 重命名后的标题
     */
    public static String renameDel(String title) {
        return renameDel(title, true);
    }

    /**
     * 重命名剔除tmdbid与年份
     *
     * @param title    标题
     * @param isConfig 遵守设置
     * @return 重命名后的标题
     */
    public static String renameDel(String title, Boolean isConfig) {
        if (StrUtil.isBlank(title)) {
            return "";
        }

        if (!isConfig) {
            title = ReUtil.replaceAll(title, StringEnum.TMDB_ID_REG, "")
                    .trim();
            title = ReUtil.replaceAll(title, StringEnum.YEAR_REG, "")
                    .trim();
            return title;
        }

        Boolean renameDelYear = CONFIG.getRenameDelYear();
        Boolean renameDelTmdbId = CONFIG.getRenameDelTmdbId();

        if (renameDelTmdbId) {
            title = ReUtil.replaceAll(title, StringEnum.TMDB_ID_REG, "")
                    .trim();
        }

        if (renameDelYear) {
            title = ReUtil.replaceAll(title, StringEnum.YEAR_REG, "")
                    .trim();
        }
        return title;
    }

}
