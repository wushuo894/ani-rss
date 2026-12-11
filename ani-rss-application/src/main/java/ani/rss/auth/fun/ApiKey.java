package ani.rss.auth.fun;

import ani.rss.entity.Config;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.function.Function;

/**
 * api key 鉴权
 */
public class ApiKey implements Function<HttpServletRequest, Boolean> {
    @Override
    public Boolean apply(HttpServletRequest request) {
        Config config = ConfigUtil.CONFIG;
        String apiKey = config.getApiKey();
        if (StrUtil.isBlank(apiKey)) {
            return false;
        }

        for (String key : List.of("api-key", "x-api-key", "s")) {
            String s = request.getHeader(key);
            if (StrUtil.isBlank(s)) {
                s = request.getParameter(key);
            }
            if (StrUtil.isBlank(s)) {
                continue;
            }
            // 使用常量时间比较，避免时序侧信道泄露 API Key
            return MessageDigest.isEqual(
                    apiKey.getBytes(StandardCharsets.UTF_8),
                    s.getBytes(StandardCharsets.UTF_8)
            );
        }

        return false;
    }
}
