package ani.rss.service;

import ani.rss.commons.FileUtils;
import ani.rss.commons.PinyinUtils;
import ani.rss.entity.Ani;
import ani.rss.entity.Config;
import ani.rss.entity.torrent.TorrentsInfo;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.BgmUtil;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.RenameUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.Opt;
import cn.hutool.core.lang.func.Func1;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import org.springframework.stereotype.Component;
import wushuo.tmdb.api.entity.Tmdb;

import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * 订阅下载路径模板解析与任务路径反查组件。
 */
@Component
public class DownloadPathResolver {

    /**
     * 使用当前配置快照解析订阅下载路径。
     */
    public String resolve(Ani ani) {
        return resolve(ani, ConfigUtil.snapshot());
    }

    /**
     * 使用指定模板覆盖订阅自定义路径后解析下载路径。
     */
    public String resolve(Ani ani, String downloadPathTemplate) {
        Ani clone = ObjectUtil.clone(ani);
        clone.setCustomDownloadPathTemplate(downloadPathTemplate)
                .setCustomDownloadPath(true);
        return resolve(clone, ConfigUtil.snapshot());
    }

    /**
     * 按给定配置渲染订阅下载路径模板。
     */
    public String resolve(Ani ani, Config config) {
        Boolean customDownloadPath = ani.getCustomDownloadPath();
        String customDownloadPathTemplate = ani.getCustomDownloadPathTemplate();
        Boolean ova = ani.getOva();

        String downloadPathTemplate = config.getDownloadPathTemplate();
        String ovaDownloadPathTemplate = config.getOvaDownloadPathTemplate();
        if (Boolean.TRUE.equals(ova) && StrUtil.isNotBlank(ovaDownloadPathTemplate)) {
            // 剧场版位置
            downloadPathTemplate = ovaDownloadPathTemplate;
        }

        if (Boolean.TRUE.equals(customDownloadPath) && StrUtil.isNotBlank(customDownloadPathTemplate)) {
            // 自定义下载位置
            downloadPathTemplate = StrUtil.split(customDownloadPathTemplate, "\n", true, true)
                    .stream()
                    .map(FileUtils::getAbsolutePath)
                    .findFirst()
                    .orElse(downloadPathTemplate);
        }

        String title = ani.getTitle().trim();
        String letter = PinyinUtils.getPinyinInitialLetters(title);
        downloadPathTemplate = downloadPathTemplate.replace("${letter}", letter);

        Date releaseDate = ani.getReleaseDate();
        Tmdb tmdb = ani.getTmdb();

        Date tmdbDate = Optional.ofNullable(tmdb)
                .map(Tmdb::getDate)
                .orElse(releaseDate);

        int tmdbYear = DateUtil.year(tmdbDate);
        int year = DateUtil.year(releaseDate);
        int month = DateUtil.month(releaseDate) + 1;
        String monthFormat = String.format("%02d", month);

        // 季度计算：12 月先行番归入次年 1 月冬季番
        if (
                downloadPathTemplate.contains("${quarter}") ||
                        downloadPathTemplate.contains("${quarterFormat}") ||
                        downloadPathTemplate.contains("${quarterName}")
        ) {
            int quarter;
            String quarterName;
            if (List.of(12, 1, 2).contains(month)) {
                if (month == 12) {
                    year++;
                }
                quarter = 1;
                quarterName = "冬";
            } else if (List.of(3, 4, 5).contains(month)) {
                quarter = 4;
                quarterName = "春";
            } else if (List.of(6, 7, 8).contains(month)) {
                quarter = 7;
                quarterName = "夏";
            } else {
                quarter = 10;
                quarterName = "秋";
            }
            String quarterFormat = String.format("%02d", quarter);
            downloadPathTemplate = downloadPathTemplate.replace("${quarter}", String.valueOf(quarter));
            downloadPathTemplate = downloadPathTemplate.replace("${quarterFormat}", quarterFormat);
            downloadPathTemplate = downloadPathTemplate.replace("${quarterName}", quarterName);
        }

        downloadPathTemplate = downloadPathTemplate.replace("${tmdbYear}", String.valueOf(tmdbYear));
        downloadPathTemplate = downloadPathTemplate.replace("${year}", String.valueOf(year));
        downloadPathTemplate = downloadPathTemplate.replace("${month}", String.valueOf(month));
        downloadPathTemplate = downloadPathTemplate.replace("${monthFormat}", monthFormat);

        int season = ani.getSeason();
        String seasonFormat = String.format("%02d", season);

        downloadPathTemplate = downloadPathTemplate.replace("${season}", String.valueOf(season));
        downloadPathTemplate = downloadPathTemplate.replace("${seasonFormat}", seasonFormat);

        String bgmId = BgmUtil.getSubjectId(ani);
        downloadPathTemplate = downloadPathTemplate.replace("${bgmId}", bgmId);

        List<Func1<Ani, Object>> list = List.of(
                Ani::getTitle,
                Ani::getThemoviedbName,
                Ani::getSubgroup
        );

        downloadPathTemplate = RenameUtil.replaceField(downloadPathTemplate, ani, list);

        String tmdbId = Opt.ofNullable(ani.getTmdb())
                .map(Tmdb::getId)
                .filter(StrUtil::isNotBlank)
                .orElse("");

        downloadPathTemplate = downloadPathTemplate.replace("${tmdbid}", tmdbId);

        if (downloadPathTemplate.contains("${jpTitle}")) {
            String jpTitle = RenameUtil.getJpTitle(ani);
            downloadPathTemplate = downloadPathTemplate.replace("${jpTitle}", jpTitle);
        }

        return FileUtils.getAbsolutePath(downloadPathTemplate);
    }

    /**
     * 根据下载任务的保存路径反查匹配的订阅副本。
     */
    public Optional<Ani> findAniByDownloadPath(TorrentsInfo torrentsInfo) {
        String downloadDir = torrentsInfo.getSavePath();
        Config config = ConfigUtil.snapshot();
        return AniUtil.ANI_LIST
                .stream()
                .filter(ani -> resolve(ani, config).equals(downloadDir))
                .map(ObjectUtil::clone)
                .findFirst();
    }
}
