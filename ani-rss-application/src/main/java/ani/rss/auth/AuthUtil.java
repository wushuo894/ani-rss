package ani.rss.auth;

import ani.rss.annotation.Auth;
import ani.rss.auth.enums.AuthType;
import ani.rss.cache.CacheUtils;
import ani.rss.commons.ExceptionUtils;
import ani.rss.entity.Config;
import ani.rss.entity.Global;
import ani.rss.entity.web.Result;
import ani.rss.entity.web.ResultCode;
import ani.rss.exception.ResultException;
import ani.rss.util.basic.CidrRangeChecker;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.PatternPool;
import cn.hutool.core.net.NetUtil;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * 鉴权工具
 */
@Slf4j
public class AuthUtil {
    private static final Config CONFIG = ConfigUtil.CONFIG;
    private static final Map<String, Function<HttpServletRequest, Boolean>> MAP = new ConcurrentHashMap<>();
    private static volatile String SESSION_ID = "-";

    static {
        resetSessionId();
    }

    /**
     * 刷新 SessionId
     */
    public static String resetSessionId() {
        Boolean multiLoginForbidden = CONFIG.getMultiLoginForbidden();
        if (multiLoginForbidden) {
            SESSION_ID = UUID.randomUUID().toString();
        } else {
            SESSION_ID = "-";
        }
        return SESSION_ID;
    }

    /**
     * 生成 Token
     *
     * @return Token
     */
    public static String getToken() {
        String sessionId = resetSessionId();

        String tokenId = CONFIG.getTokenId();

        int loginEffectiveHours = CONFIG.getLoginEffectiveHours();
        long expireTime = 0;
        if (loginEffectiveHours > 0) {
            expireTime = DateUtil.offsetHour(new Date(), loginEffectiveHours).getTime();
        }

        String ip = getIp();

        Map<String, Object> map = Map.of(
                "sessionId", sessionId,
                "expireTime", expireTime,
                "tokenId", tokenId,
                "ip", ip
        );

        String jwtKey = CONFIG.getJwtKey();
        return JWTUtil.createToken(map, Base64.decode(jwtKey));
    }

    /**
     * 校验 Token
     *
     * @param token Token
     * @return 是否校验通过
     */
    public static Boolean verify(String token) {
        if (StrUtil.isBlank(token)) {
            return false;
        }

        try {
            String jwtKey = CONFIG.getJwtKey();
            if (!JWTUtil.verify(token, Base64.decode(jwtKey))) {
                // Token 校验未通过
                return false;
            }

            JWT jwt = JWTUtil.parseToken(token);
            JSONObject payloads = jwt.getPayloads();

            boolean verifyLoginIp = CONFIG.getVerifyLoginIp();
            if (verifyLoginIp) {
                // 无法确认来源时，即使令牌中也记录了“未知”，仍不能通过 IP 校验。
                String ip = payloads.getStr("ip");
                String currentIp = getClientIp();
                if (StrUtil.isBlank(currentIp) || !currentIp.equals(ip)) {
                    return false;
                }
            }

            String tokenId = payloads.getStr("tokenId");
            if (!tokenId.equals(CONFIG.getTokenId())) {
                // TokenVersion 不匹配, 可能已经修改密码
                return false;
            }

            long expireTime = payloads.getLong("expireTime");
            if (expireTime > 0 && expireTime < new Date().getTime()) {
                // Token 已过期
                return false;
            }

            // 会话ID, 多设备登陆可以顶掉
            String sessionId = payloads.getStr("sessionId");
            return SESSION_ID.equals(sessionId);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 保留原有日志、令牌签发和登录计数的 IP 格式，鉴权时使用 getClientIp()。
     */
    public static String getIp() {
        return StrUtil.blankToDefault(getClientIp(), "未知");
    }

    /**
     * 获取当前请求的客户端地址，无法确定来源时返回 null。
     */
    public static String getClientIp() {
        try {
            HttpServletRequest request = Global.REQUEST.get();
            if (Objects.isNull(request)) {
                return null;
            }
            return resolveClientIp(
                    request,
                    CONFIG.getReverseProxyTrustIpListEnabled(),
                    CONFIG.getReverseProxyTrustIpList()
            );
        } catch (Exception e) {
            String message = ExceptionUtils.getMessage(e);
            log.error(message, e);
        }
        return null;
    }

    /**
     * 解析客户端真实 IP：仅当直连来源在受信任反向代理列表中时，
     * 从右向左遍历 X-Forwarded-For 并仅剥离受信任代理节点，取第一个非受信任 IP。
     *
     * @param request                        HTTP 请求
     * @param reverseProxyTrustIpListEnabled 是否启用受信任反向代理
     * @param reverseProxyTrustIpList        受信任反向代理 IP 列表
     * @return 规范化后的客户端 IP，无法确定时返回 null
     */
    static String resolveClientIp(HttpServletRequest request,
                                  Boolean reverseProxyTrustIpListEnabled,
                                  List<String> reverseProxyTrustIpList) {
        String normalizedRemote = normalizeIp(request.getRemoteAddr());
        // 仅受信任的直连代理可以提供转发链，非法直连地址不参与鉴权。
        if (StrUtil.isBlank(normalizedRemote) || !Boolean.TRUE.equals(reverseProxyTrustIpListEnabled)
                || !isTrustedProxy(normalizedRemote, reverseProxyTrustIpList)) {
            return normalizedRemote;
        }

        // 收集所有 X-Forwarded-For 请求头（HTTP 规范允许多条同名头按顺序拼接）
        // https://developer.mozilla.org/zh-CN/docs/Web/HTTP/Reference/Headers/X-Forwarded-For
        List<String> hops = new ArrayList<>();
        Enumeration<String> headers = request.getHeaders("X-Forwarded-For");
        while (Objects.nonNull(headers) && headers.hasMoreElements()) {
            // 保留空项，防止跳过缺失的来源地址后继续采信左侧内容。
            Collections.addAll(hops, headers.nextElement().split(",", -1));
        }

        // 从右向左解析，仅剥离受信任代理，绝不信任客户端可伪造的最左项
        for (int i = hops.size() - 1; i >= 0; i--) {
            String candidate = normalizeIp(hops.get(i));
            if (StrUtil.isBlank(candidate)) {
                // 遇到畸形 IP 或 unknown 时立即停止（fail-closed），绝不继续向左读取
                return null;
            }
            if (isTrustedProxy(candidate, reverseProxyTrustIpList)) {
                continue;
            }
            return candidate;
        }

        // 缺失转发头或链中只有代理时，不能把代理当作客户端。
        return null;
    }

    /**
     * 判断规范化后的 IP 是否属于受信任反向代理列表（支持单个 IPv4/IPv6 及 IPv4 CIDR）
     */
    static boolean isTrustedProxy(String normalizedIp, List<String> reverseProxyTrustIpList) {
        if (StrUtil.isBlank(normalizedIp) || CollUtil.isEmpty(reverseProxyTrustIpList)) {
            return false;
        }
        for (String entry : reverseProxyTrustIpList) {
            String trimmed = StrUtil.trim(entry);
            if (StrUtil.isBlank(trimmed)) {
                continue;
            }
            if (CidrRangeChecker.CIDR_PATTERN.matcher(trimmed).matches()) {
                if (CidrRangeChecker.isIpInRange(normalizedIp, trimmed)) {
                    return true;
                }
                continue;
            }
            if (normalizedIp.equals(normalizeIp(trimmed))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 规范化 IP 字面量（基于 JDK InetAddress.ofLiteral，不触发 DNS 解析）
     *
     * @param raw 原始 IP 字符串
     * @return 规范化后的 IP，格式非法时返回 null
     */
    public static String normalizeIp(String raw) {
        String value = StrUtil.trim(raw);
        if (NetUtil.isUnknown(value)) {
            return null;
        }

        // 去除 [ipv6]:port、[ipv6] 或 ipv4:port 中的方括号与端口
        if (value.startsWith("[")) {
            int endIdx = value.indexOf(']');
            if (endIdx <= 1) {
                return null;
            }
            String remainder = value.substring(endIdx + 1);
            if (StrUtil.isNotEmpty(remainder) && (!remainder.startsWith(":") || !isValidPort(remainder.substring(1)))) {
                return null;
            }
            value = value.substring(1, endIdx);
        } else if (StrUtil.count(value, ':') == 1) {
            String portStr = StrUtil.subAfter(value, ':', false);
            if (!isValidPort(portStr)) {
                return null;
            }
            value = StrUtil.subBefore(value, ':', false);
        }

        // 非 IPv6 时使用标准 IPv4 正则校验，拒绝 127.1 等简写形式
        if (!value.contains(":") && !PatternPool.IPV4.matcher(value).matches()) {
            return null;
        }

        // 剥离可选的 IPv6 Zone ID（如 fe80::1%eth0）
        if (value.contains("%")) {
            value = StrUtil.subBefore(value, '%', false);
        }

        try {
            // IPv4-mapped IPv6（如 ::ffff:192.168.1.1）会自动转为标准 IPv4
            return InetAddress.ofLiteral(value).getHostAddress();
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /**
     * 校验 IP 字面量附带的端口。
     */
    private static boolean isValidPort(String portStr) {
        return NumberUtil.isInteger(portStr) && NetUtil.isValidPort(Integer.parseInt(portStr));
    }

    /**
     * 鉴权检测
     *
     * @param request HttpServletRequest
     * @param auth    鉴权注解
     * @return 是否通过鉴权
     */
    public static Boolean test(HttpServletRequest request, Auth auth) {
        limitLoginAttempts(false);
        if (!auth.value()) {
            // 不进行校验
            return true;
        }
        for (AuthType type : auth.type()) {
            Boolean test = test(request, type);
            if (test) {
                return true;
            }
        }
        limitLoginAttempts(true);
        return false;
    }

    /**
     * 鉴权检测
     *
     * @param request  HttpServletRequest
     * @param authType 鉴权类型
     * @return 是否通过鉴权
     */
    public static Boolean test(HttpServletRequest request, AuthType authType) {
        Class<? extends Function<HttpServletRequest, Boolean>> clazz = authType.getClazz();
        String name = clazz.getName();
        Function<HttpServletRequest, Boolean> function = MAP.computeIfAbsent(name, _ -> ReflectUtil.newInstance(clazz));
        return function.apply(request);
    }

    private static final String LIMIT_LOGIN_ATTEMPTS_PREFIX = "LimitLoginAttempts#";

    /**
     * 限制尝试次数
     *
     * @param isAdd 累加计数
     */
    public static void limitLoginAttempts(Boolean isAdd) {
        boolean limitLoginAttempts = CONFIG.getLimitLoginAttempts();
        if (!limitLoginAttempts) {
            return;
        }
        String ip = AuthUtil.getIp();
        String key = LIMIT_LOGIN_ATTEMPTS_PREFIX + ip;

        // 1 天内将不再允许尝试
        long timeout = TimeUnit.DAYS.toMillis(1);

        // 仅在新增失败时原子递增并刷新过期时间，避免正常访问反复延长封禁窗口
        Integer count = isAdd
                ? CacheUtils.security().compute(key, (Integer current) -> ObjectUtil.defaultIfNull(current, 0) + 1, timeout)
                : CacheUtils.security().get(key);
        if (Objects.isNull(count)) {
            return;
        }

        // 失败 30 次
        if (count < 30) {
            return;
        }

        log.debug("失败次数过多, 已限制登录 {}", ip);
        Result<Void> result = new Result<Void>()
                .setMessage(StrFormatter.format("失败次数过多, 已限制登录 {}", ip))
                .setCode(ResultCode.HTTP_FORBIDDEN);
        throw new ResultException(result);
    }

    /**
     * 清除当前请求 IP 的登录失败计数
     */
    public static void clearLimitLoginAttempts() {
        clearLimitLoginAttempts(getIp());
    }

    /**
     * 清除指定 IP 的登录失败计数
     */
    public static void clearLimitLoginAttempts(String ip) {
        if (StrUtil.isBlank(ip)) {
            return;
        }
        CacheUtils.security().remove(LIMIT_LOGIN_ATTEMPTS_PREFIX + ip);
    }

}
