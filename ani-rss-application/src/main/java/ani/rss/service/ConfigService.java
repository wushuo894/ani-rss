package ani.rss.service;

import ani.rss.commons.FileUtils;
import ani.rss.commons.GsonStatic;
import ani.rss.commons.MavenUtils;
import ani.rss.config.AniRssProperties;
import ani.rss.config.DefaultConfigFactory;
import ani.rss.download.BaseDownload;
import ani.rss.entity.*;
import ani.rss.entity.web.Result;
import ani.rss.entity.web.ResultCode;
import ani.rss.handle.JsonReader;
import ani.rss.handle.JsonWriter;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.TorrentUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ClassUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.hutool.http.HttpRequest;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.boot.info.GitProperties;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.Date;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
public class ConfigService {

    @Resource
    private AfdianService afdianService;

    @Resource
    private ClearService clearService;

    @Resource
    private TaskService taskService;

    @Resource
    private GitProperties gitProperties;

    @Resource
    private AniRssProperties aniRssProperties;

    public Config config() {
        String version = MavenUtils.getVersion();
        Config config = ObjectUtil.clone(ConfigUtil.CONFIG);

        // 是否为默认登录账号与密码，用于提示用户及时修改密码
        boolean isDefault = DefaultConfigFactory.isDefaultLogin(config);
        config.getLogin()
                .setPassword("")
                .setIsDefault(isDefault);

        config.setVersion(version)
                .setGitInfo(getGitInfo())
                .setVerifyExpirationTime(afdianService.verifyExpirationTime())
                .setJwtKey("");
        return config;
    }

    public GitInfo getGitInfo() {
        return new GitInfo()
                .setBranch(gitProperties.getBranch())
                .setShortCommitId(gitProperties.getShortCommitId())
                .setCommitId(gitProperties.getCommitId());
    }

    public void setConfig(Config newConfig) {
        Config config = ConfigUtil.CONFIG;
        Login login = config.getLogin();
        String username = login.getUsername();
        String password = login.getPassword();
        Integer renameSleepSeconds = config.getRenameSleepSeconds();
        Integer sleep = config.getRssSleepMinutes();
        String download = config.getDownloadToolType();

        newConfig.setExpirationTime(null)
                .setOutTradeNo(null).setTryOut(null).setJwtKey(null);

        CopyOptions copyOptions = CopyOptions
                .create()
                .setIgnoreNullValue(true);

        BeanUtil.copyProperties(
                newConfig,
                config,
                copyOptions
        );

        String loginUsername = config.getLogin().getUsername();
        String loginPassword = config.getLogin().getPassword();

        // 密码或用户名发生改动
        if (!loginUsername.equals(username) || StrUtil.isNotBlank(loginPassword)) {
            config.setTokenId(UUID.randomUUID().toString());
        }

        // 密码未发生修改
        if (StrUtil.isBlank(loginPassword)) {
            config.getLogin().setPassword(password);
        }
        if (StrUtil.isBlank(loginUsername)) {
            config.getLogin().setUsername(username);
        }

        Boolean proxy = config.getProxy();
        if (proxy) {
            String proxyHost = config.getProxyHost();
            Integer proxyPort = config.getProxyPort();
            if (StrUtil.isBlank(proxyHost) || Objects.isNull(proxyPort)) {
                throw new IllegalArgumentException("代理参数不完整");
            }
        }

        ConfigUtil.sync();
        Integer newRenameSleepSeconds = config.getRenameSleepSeconds();
        Integer newSleep = config.getRssSleepMinutes();

        // 时间间隔发生改变，重启任务
        if (
                !Objects.equals(newSleep, sleep) ||
                        !Objects.equals(newRenameSleepSeconds, renameSleepSeconds)
        ) {
            taskService.restart();
        }
        // 下载工具发生改变
        if (!download.equals(config.getDownloadToolType())) {
            TorrentUtil.loadDownloadTool();
        }
    }

    public String clearCache() {
        File configDir = ConfigUtil.getConfigDir();
        String configDirStr = FileUtils.getAbsolutePath(configDir);

        Long size = clearService.clearCover();

        // 清理 mikan 预览封面
        FileUtil.del(configDirStr + "/img");

        return FileUtils.formatSize(size, true);
    }

    public ProxyTest testProxy(String url, Config config) {
        url = Base64.decodeStr(url);

        log.info(url);

        HttpRequest httpRequest = HttpReq.get(url);
        HttpReq.setProxy(httpRequest, config);

        ProxyTest proxyTest = new ProxyTest();
        Result<ProxyTest> result = Result.success(proxyTest);

        long start = LocalDateTimeUtil.toEpochMilli(LocalDateTimeUtil.now());
        try {
            httpRequest
                    .then(res -> {
                        int status = res.getStatus();
                        proxyTest.setStatus(status);

                        String title = Jsoup.parse(res.body())
                                .title();
                        proxyTest.setTitle(title);
                    });
        } catch (Exception e) {
            result.setMessage(e.getMessage())
                    .setCode(ResultCode.HTTP_INTERNAL_ERROR);
        }

        long end = LocalDateTimeUtil.toEpochMilli(LocalDateTimeUtil.now());
        proxyTest.setTime(end - start);
        return proxyTest;
    }

    public Boolean downloadLoginTest(Config config) {
        ConfigUtil.format(config);
        String download = config.getDownloadToolType();
        Class<BaseDownload> loadClass = ClassUtil.loadClass("ani.rss.download." + download);
        BaseDownload baseDownload = SpringUtil.getBean(loadClass);
        return baseDownload.login(true, config);
    }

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
