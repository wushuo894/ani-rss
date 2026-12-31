package ani.rss.service;

import ani.rss.entity.Config;
import ani.rss.enums.BgmTokenTypeEnum;
import ani.rss.handle.JsonReader;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.bean.BeanUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 验证设置页保存与 Bangumi 授权回调之间的配置合并行为。
 */
class ConfigServiceTest {
    private final ConfigService service = new ConfigService();
    private final String originalDir = System.getProperty("CONFIG");
    private final Config originalConfig = ConfigUtil.snapshot();

    /**
     * 使用临时目录模拟 OAuth 回调已保存一对新令牌。
     */
    @BeforeEach
    void authorize(@TempDir Path tempDir) {
        System.setProperty("CONFIG", tempDir.toString());
        ConfigUtil.update(config -> config.setBgmTokenType(BgmTokenTypeEnum.AUTO)
                .setBgmToken("new-access").setBgmRefreshToken("new-refresh"));
    }

    /**
     * 恢复共享配置，避免影响其他测试。
     */
    @AfterEach
    void restoreConfig() {
        BeanUtil.copyProperties(originalConfig, ConfigUtil.CONFIG);
        if (originalDir == null) {
            System.clearProperty("CONFIG");
        } else {
            System.setProperty("CONFIG", originalDir);
        }
    }

    /**
     * 首次授权前的空值和自动续期前的旧值都不能覆盖服务端令牌。
     */
    @Test
    void shouldPreserveOAuthTokensWhenSavingStaleSettings() {
        Config form = new Config().setBgmTokenType(BgmTokenTypeEnum.AUTO);
        service.setConfig(form.setBgmToken("").setBgmRefreshToken(""));
        assertEquals("new-access", ConfigUtil.CONFIG.getBgmToken());
        assertEquals("new-refresh", ConfigUtil.CONFIG.getBgmRefreshToken());

        service.setConfig(form.setBgmToken("old-access").setBgmRefreshToken("old-refresh"));
        Config saved = JsonReader.getInstance(ConfigUtil.getConfigFile()).toObject(Config.class);
        assertEquals("new-access", saved.getBgmToken());
        assertEquals("new-refresh", saved.getBgmRefreshToken());
    }

    /**
     * 切换到手动模式后仍可设置或清空访问令牌，并停止使用原 OAuth 续期令牌。
     */
    @Test
    void shouldAllowEditingManualToken() {
        Config form = new Config().setBgmTokenType(BgmTokenTypeEnum.INPUT).setBgmToken("manual");
        service.setConfig(form);
        assertEquals("manual", ConfigUtil.CONFIG.getBgmToken());
        assertEquals("", ConfigUtil.CONFIG.getBgmRefreshToken());

        service.setConfig(form.setBgmToken(""));
        assertEquals("", ConfigUtil.CONFIG.getBgmToken());
    }
}
