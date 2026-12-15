package ani.rss.service;

import ani.rss.commons.GsonStatic;
import ani.rss.config.AniRssProperties;
import ani.rss.entity.Themes;
import ani.rss.handle.JsonReader;
import ani.rss.handle.JsonWriter;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.date.DateUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.Date;

@Slf4j
@Service
public class ThemesService {
    @Resource
    private AniRssProperties aniRssProperties;

    /**
     * 获取主题仓库的索引信息，非强制刷新时优先使用一天内的本地缓存。
     *
     * @param refresh 是否强制从远程仓库重新获取
     * @return 主题及分类标签列表
     */
    public Themes themes(Boolean refresh) {
        File configDir = ConfigUtil.getConfigDir();
        File themesJson = new File(configDir, "themes.json");
        // 缓存不存在或超过一天时，自动刷新主题列表
        if (themesJson.exists()) {
            if (themesJson.lastModified() <
                    DateUtil.offsetDay(new Date(), -1).getTime()) {
                refresh = true;
            }
        } else {
            refresh = true;
        }

        if (refresh) {
            // 请求远程主题索引，校验响应状态后解析主题列表
            String themesSource = aniRssProperties.getThemesSource();
            log.info("themes-source: {}", themesSource);
            Themes themes = HttpReq.get(themesSource)
                    .thenFunction(res -> {
                        HttpReq.assertStatus(res);
                        return GsonStatic.fromJson(res.body(), Themes.class);
                    });

            // 将最新的主题索引保存到本地，供后续请求复用
            JsonWriter.getInstance(themesJson)
                    .writer(themes);
            return themes;
        }

        // 缓存有效时直接读取本地索引，减少远程请求
        return JsonReader.getInstance(themesJson)
                .toObject(Themes.class);
    }

}
