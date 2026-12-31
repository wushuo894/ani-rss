package ani.rss.util.other;

import ani.rss.commons.GsonStatic;
import ani.rss.entity.Config;
import ani.rss.entity.web.Header;
import ani.rss.enums.BgmTokenTypeEnum;
import ani.rss.util.basic.HttpReq;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import com.google.gson.JsonObject;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Bangumi OAuth Token 认证与自动续期工具。
 */
@Slf4j
public final class BgmTokenUtil {
    private static final Config CONFIG = ConfigUtil.CONFIG;

    private BgmTokenUtil() {
    }

    /**
     * 为请求附加 Bangumi Bearer Token 并执行轻度节流。
     */
    public static HttpRequest setToken(HttpRequest httpRequest) {
        String bgmToken = CONFIG.getBgmToken();

        if (StrUtil.isNotBlank(bgmToken)) {
            httpRequest.header(Header.AUTHORIZATION, "Bearer " + bgmToken);
        }

        ThreadUtil.sleep(RandomUtil.randomInt(500, 1000));
        return httpRequest;
    }

    /**
     * 获取当前 Bangumi Token 剩余有效天数。
     */
    public static Integer getExpiresDays() {
        String bgmToken = CONFIG.getBgmToken();
        if (StrUtil.isBlank(bgmToken)) {
            return 0;
        }
        long expires = HttpReq.post("https://bgm.tv/oauth/token_status")
                .form("access_token", bgmToken)
                .thenFunction(res -> {
                    HttpReq.assertStatus(res);
                    JsonObject jsonObject = GsonStatic.fromJson(res.body(), JsonObject.class);
                    return jsonObject.get("expires").getAsLong() * 1000L;
                });

        long currentTimeMillis = System.currentTimeMillis();
        if (expires > currentTimeMillis) {
            return Math.toIntExact(TimeUnit.MILLISECONDS.toDays(expires - currentTimeMillis));
        }
        return 0;
    }

    /**
     * 在自动续期模式下，当剩余有效期不足 3 天时刷新 Bangumi OAuth Token。
     */
    public static void refreshToken() {
        BgmTokenTypeEnum bgmTokenType = CONFIG.getBgmTokenType();
        if (bgmTokenType != BgmTokenTypeEnum.AUTO) {
            return;
        }

        String bgmToken = CONFIG.getBgmToken();
        if (StrUtil.isBlank(bgmToken)) {
            return;
        }

        long days = getExpiresDays();
        if (days >= 3) {
            return;
        }

        String bgmAppID = CONFIG.getBgmAppID();
        String bgmAppSecret = CONFIG.getBgmAppSecret();
        String bgmRefreshToken = CONFIG.getBgmRefreshToken();
        String bgmRedirectUri = CONFIG.getBgmRedirectUri();

        if (StrUtil.hasBlank(bgmAppID, bgmAppSecret, bgmRefreshToken, bgmRedirectUri)) {
            return;
        }

        Map<String, String> bodyMap = Map.of(
                "grant_type", "refresh_token",
                "client_id", bgmAppID,
                "client_secret", bgmAppSecret,
                "refresh_token", bgmRefreshToken,
                "redirect_uri", bgmRedirectUri
        );

        exchangeToken(bodyMap);
        log.info("BgmToken 已自动刷新");
    }

    /**
     * 授权回调和自动续期共用令牌交换流程，网络请求完成后再加锁保存。
     */
    public static void exchangeToken(Map<String, String> bodyMap) {
        HttpReq.post("https://bgm.tv/oauth/access_token", bodyMap)
                .then(res -> {
                    HttpReq.assertStatus(res);
                    JsonObject jsonObject = GsonStatic.fromJson(res.body(), JsonObject.class);
                    String accessToken = jsonObject.get("access_token").getAsString();
                    String refreshToken = jsonObject.get("refresh_token").getAsString();
                    Assert.notBlank(accessToken, "Bangumi 返回的访问令牌为空");
                    Assert.notBlank(refreshToken, "Bangumi 返回的刷新令牌为空");

                    // 两个令牌必须配对写入，避免延迟返回的续期结果覆盖手动配置或新授权。
                    ConfigUtil.update(config -> {
                        Assert.isTrue(config.getBgmTokenType() == BgmTokenTypeEnum.AUTO, "Bangumi 已切换到手动模式");
                        if (bodyMap.containsKey("refresh_token")) {
                            Assert.isTrue(bodyMap.get("refresh_token").equals(config.getBgmRefreshToken()),
                                    "Bangumi 授权已更新，忽略旧的续期结果");
                        }
                        config.setBgmToken(accessToken).setBgmRefreshToken(refreshToken);
                    });
                });
    }
}
