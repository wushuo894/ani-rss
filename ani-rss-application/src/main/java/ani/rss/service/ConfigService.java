package ani.rss.service;

import ani.rss.commons.BeanUtils;
import ani.rss.commons.FileUtils;
import ani.rss.commons.MavenUtils;
import ani.rss.config.DefaultConfigFactory;
import ani.rss.download.BaseDownload;
import ani.rss.entity.Config;
import ani.rss.entity.Login;
import ani.rss.entity.ProxyTest;
import ani.rss.entity.web.Result;
import ani.rss.entity.web.ResultCode;
import ani.rss.enums.BgmTokenTypeEnum;
import ani.rss.util.basic.HttpReq;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.TorrentUtil;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.io.File;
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

    /**
     * 从同一份配置快照生成设置页数据，避免读到更新中的授权信息。
     */
    public Config config() {
        String version = MavenUtils.getVersion();
        Config config = ConfigUtil.snapshot();

        // 是否为默认登录账号与密码，用于提示用户及时修改密码
        boolean isDefault = DefaultConfigFactory.isDefaultLogin(config);
        config.getLogin()
                .setPassword("")
                .setIsDefault(isDefault);

        config.setVersion(version)
                .setVerifyExpirationTime(afdianService.verifyExpirationTime())
                .setJwtKey("");
        return config;
    }

    /**
     * 与 OAuth 回调、后台续期共用配置写入锁，保存完成后再调整后台任务。
     */
    public void setConfig(Config newConfig) {
        Config config = ConfigUtil.CONFIG;
        Integer renameSleepSeconds = config.getRenameSleepSeconds();
        Integer sleep = config.getRssSleepMinutes();
        String download = config.getDownloadToolType();

        ConfigUtil.update(current -> applySettings(current, newConfig));

        // 时间间隔发生改变，重启任务
        if (!Objects.equals(config.getRssSleepMinutes(), sleep) ||
                !Objects.equals(config.getRenameSleepSeconds(), renameSleepSeconds)) {
            taskService.restart();
        }
        // 下载工具发生改变
        if (!download.equals(config.getDownloadToolType())) {
            TorrentUtil.loadDownloadTool();
        }
    }

    /**
     * 合并设置页提交的可编辑字段，保留页面打开后服务端写入的最新数据。
     */
    private static void applySettings(Config config, Config newConfig) {
        Login login = config.getLogin();
        String username = login.getUsername();
        String password = login.getPassword();

        // 保留服务端维护的字段和由专用接口保存的插件源。
        BeanUtils.copyIgnoreNull(newConfig, config,
                Config::getExpirationTime,
                Config::getOutTradeNo,
                Config::getTryOut,
                Config::getJwtKey,
                Config::getBgmToken,
                Config::getBgmRefreshToken,
                Config::getCustomPluginSources);

        // OAuth 令牌只由授权回调和续期更新。手动模式允许显式清空，并停用旧续期令牌。
        if (config.getBgmTokenType() == BgmTokenTypeEnum.INPUT) {
            if (newConfig.getBgmToken() != null) {
                config.setBgmToken(newConfig.getBgmToken());
            }
            config.setBgmRefreshToken("");
        }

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
        BaseDownload baseDownload = TorrentUtil.getDownload(download);
        return baseDownload.login(true, config);
    }

}
