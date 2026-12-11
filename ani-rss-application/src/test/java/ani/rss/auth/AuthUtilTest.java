package ani.rss.auth;

import ani.rss.auth.enums.AuthType;
import ani.rss.auth.fun.ApiKey;
import ani.rss.cache.CacheUtils;
import ani.rss.entity.Config;
import ani.rss.entity.Global;
import ani.rss.exception.ResultException;
import ani.rss.util.other.ConfigUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

class AuthUtilTest {

    private String originalApiKey;
    private Boolean originalLimitLoginAttempts;
    private Boolean originalVerifyLoginIp;
    private Boolean originalMultiLoginForbidden;

    @BeforeEach
    void setUp() {
        Config config = ConfigUtil.CONFIG;
        originalApiKey = config.getApiKey();
        originalLimitLoginAttempts = config.getLimitLoginAttempts();
        originalVerifyLoginIp = config.getVerifyLoginIp();
        originalMultiLoginForbidden = config.getMultiLoginForbidden();
    }

    @AfterEach
    void tearDown() {
        Config config = ConfigUtil.CONFIG;
        config.setApiKey(originalApiKey);
        config.setLimitLoginAttempts(originalLimitLoginAttempts);
        config.setVerifyLoginIp(originalVerifyLoginIp);
        config.setMultiLoginForbidden(originalMultiLoginForbidden);
        Global.REQUEST.remove();
        CacheUtils.remove("LimitLoginAttempts#10.0.0.99");
    }

    @Test
    void apiKeyHeaderAndQueryVerification() {
        ConfigUtil.CONFIG.setApiKey("secret-api-key-123");
        ApiKey apiKey = new ApiKey();

        MockHttpServletRequest okHeader = new MockHttpServletRequest();
        okHeader.addHeader("api-key", "secret-api-key-123");
        assertTrue(apiKey.apply(okHeader));

        MockHttpServletRequest okQuery = new MockHttpServletRequest();
        okQuery.addParameter("s", "secret-api-key-123");
        assertTrue(apiKey.apply(okQuery));

        MockHttpServletRequest badKey = new MockHttpServletRequest();
        badKey.addHeader("x-api-key", "secret-api-key-124");
        assertFalse(apiKey.apply(badKey));

        MockHttpServletRequest empty = new MockHttpServletRequest();
        assertFalse(apiKey.apply(empty));

        ConfigUtil.CONFIG.setApiKey("");
        assertFalse(apiKey.apply(okHeader));
    }

    @Test
    void tokenGenerateAndVerify() {
        ConfigUtil.CONFIG.setVerifyLoginIp(true);
        ConfigUtil.CONFIG.setMultiLoginForbidden(true);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("10.0.0.88");
        Global.REQUEST.set(req);

        String token = AuthUtil.getToken();
        assertTrue(AuthUtil.verify(token));

        // 更换请求 IP 后校验应失败
        MockHttpServletRequest otherIp = new MockHttpServletRequest();
        otherIp.setRemoteAddr("10.0.0.89");
        Global.REQUEST.set(otherIp);
        assertFalse(AuthUtil.verify(token));

        // 刷新会话后旧 Token 应立即失效
        Global.REQUEST.set(req);
        AuthUtil.resetSessionId();
        assertFalse(AuthUtil.verify(token));
    }

    @Test
    void limitLoginAttemptsBlocksAtThreshold() {
        ConfigUtil.CONFIG.setLimitLoginAttempts(true);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("10.0.0.99");
        Global.REQUEST.set(req);

        // 29 次失败内允许继续尝试
        for (int i = 0; i < 29; i++) {
            assertDoesNotThrow(() -> AuthUtil.limitLoginAttempts(true));
        }
        // 第 30 次失败触发封禁
        assertThrows(ResultException.class, () -> AuthUtil.limitLoginAttempts(true));
        // 封禁后即使非失败检查也应直接拦截
        assertThrows(ResultException.class, () -> AuthUtil.limitLoginAttempts(false));
    }

    @Test
    void authTypeDispatchWorks() {
        ConfigUtil.CONFIG.setApiKey("dispatch-key");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("api-key", "dispatch-key");
        assertTrue(AuthUtil.test(req, AuthType.API_KEY));
    }
}
