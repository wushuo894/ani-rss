package ani.rss.service;

import ani.rss.auth.AuthUtil;
import ani.rss.cache.CacheUtils;
import ani.rss.entity.passkey.PasskeyCredential;
import ani.rss.entity.passkey.PasskeyLoginVerifyRequest;
import ani.rss.entity.passkey.PasskeyRegisterVerifyRequest;
import ani.rss.entity.passkey.PasskeyView;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.PasskeyUtil;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.lang.Validator;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.http.useragent.Browser;
import cn.hutool.http.useragent.OS;
import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.converter.AttestedCredentialDataConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecord;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.*;
import com.webauthn4j.data.attestation.AttestationObject;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Passkey (WebAuthn / FIDO2) 注册、认证与凭证管理服务
 */
@Slf4j
@Service
public class PasskeyService {

    private static final String RP_NAME = "ANI-RSS";
    private static final long CHALLENGE_TTL_MS = TimeUnit.MINUTES.toMillis(5);
    private static final String REG_CHALLENGE_PREFIX = "PasskeyChallenge#reg#";
    private static final String AUTH_CHALLENGE_PREFIX = "PasskeyChallenge#auth#";
    private static final int CHALLENGE_BYTES = 32;
    private static final long TIMEOUT_MS = 120_000L;

    private final ObjectConverter objectConverter = new ObjectConverter();
    private final WebAuthnManager webAuthnManager = WebAuthnManager.createNonStrictWebAuthnManager(objectConverter);
    private final AttestedCredentialDataConverter attestedCredentialDataConverter =
            new AttestedCredentialDataConverter(objectConverter);

    /**
     * 查询当前访问域名下的 Passkey 可用状态
     */
    public Map<String, Object> getStatus(HttpServletRequest request) {
        OriginContext ctx = resolveOriginContext(request);
        if (Objects.isNull(ctx)) {
            return Map.of(
                    "available", false,
                    "hasPasskey", false
            );
        }

        String rpId = ctx.rpId();
        List<PasskeyCredential> matched = PasskeyUtil.listByRpId(rpId);
        return Map.of(
                "available", true,
                "hasPasskey", CollUtil.isNotEmpty(matched)
        );
    }

    /**
     * 获取所有已绑定的 Passkey 展示列表（不含公钥字节）
     */
    public List<PasskeyView> listViews() {
        return PasskeyUtil.list().stream()
                .map(PasskeyView::from)
                .toList();
    }

    /**
     * 生成 Passkey 注册选项与一次性 Challenge
     */
    public Map<String, Object> createRegistrationOptions(HttpServletRequest request) {
        OriginContext ctx = requireOriginContext(request);
        String origin = ctx.origin();
        String rpId = ctx.rpId();

        byte[] challengeBytes = RandomUtil.randomBytes(CHALLENGE_BYTES);
        String challengeB64 = Base64.encodeUrlSafe(challengeBytes);
        String challengeId = IdUtil.fastSimpleUUID();

        ChallengeContext challengeContext = new ChallengeContext(challengeBytes, origin, rpId);
        CacheUtils.put(REG_CHALLENGE_PREFIX + challengeId, challengeContext, CHALLENGE_TTL_MS);

        String username = ConfigUtil.CONFIG.getLogin().getUsername();
        username = StrUtil.blankToDefault(username, "admin");
        String userId = Base64.encodeUrlSafe(DigestUtil.sha256("ani-rss-admin"));

        List<Map<String, Object>> excludeCredentials = toCredentialDescriptors(PasskeyUtil.listByRpId(rpId));

        List<Map<String, Object>> pubKeyCredParams = List.of(
                Map.of("type", "public-key", "alg", -7),    // ES256
                Map.of("type", "public-key", "alg", -257),  // RS256
                Map.of("type", "public-key", "alg", -8)     // EdDSA
        );

        Map<String, Object> publicKey = new LinkedHashMap<>();
        publicKey.put("challenge", challengeB64);
        publicKey.put("rp", Map.of("id", rpId, "name", RP_NAME));
        publicKey.put("user", Map.of(
                "id", userId,
                "name", username,
                "displayName", username
        ));
        publicKey.put("pubKeyCredParams", pubKeyCredParams);
        publicKey.put("timeout", TIMEOUT_MS);
        publicKey.put("attestation", "none");
        publicKey.put("excludeCredentials", excludeCredentials);
        publicKey.put("authenticatorSelection", Map.of(
                "residentKey", "preferred",
                "userVerification", "preferred"
        ));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("challengeId", challengeId);
        result.put("publicKey", publicKey);
        return result;
    }

    /**
     * 校验浏览器返回的注册凭据并持久化到 passkeys.json
     */
    public PasskeyView verifyRegistration(PasskeyRegisterVerifyRequest req, HttpServletRequest request) {
        Assert.notNull(req, "注册参数不能为空");

        String challengeId = req.getChallengeId();
        String attestationObjectStr = req.getAttestationObject();
        String clientDataJSONStr = req.getClientDataJSON();

        Assert.notBlank(challengeId, "challengeId 不能为空");
        Assert.notBlank(attestationObjectStr, "attestationObject 不能为空");
        Assert.notBlank(clientDataJSONStr, "clientDataJSON 不能为空");

        // 取出并立即消费 Challenge，防止重放
        String cacheKey = REG_CHALLENGE_PREFIX + challengeId;
        ChallengeContext challengeCtx = CacheUtils.get(cacheKey);
        CacheUtils.remove(cacheKey);
        Assert.notNull(challengeCtx, "注册会话已过期，请重试");

        String expectedOrigin = challengeCtx.origin();
        String expectedRpId = challengeCtx.rpId();

        // 若请求带 Origin，二次确认与发起注册时一致
        OriginContext currentOrigin = resolveOriginContext(request);
        if (Objects.nonNull(currentOrigin)) {
            Assert.isTrue(expectedOrigin.equals(currentOrigin.origin()), "请求来源不匹配");
        }

        byte[] attestationObject = Base64.decode(attestationObjectStr);
        byte[] clientDataJSON = Base64.decode(clientDataJSONStr);
        List<String> reqTransports = req.getTransports();
        Set<String> transports = Objects.isNull(reqTransports)
                ? Set.of()
                : new LinkedHashSet<>(reqTransports);

        ServerProperty serverProperty = ServerProperty.builder()
                .origin(new Origin(expectedOrigin))
                .rpId(expectedRpId)
                .challenge(new DefaultChallenge(challengeCtx.challenge()))
                .build();

        RegistrationRequest registrationRequest = new RegistrationRequest(
                attestationObject,
                clientDataJSON,
                null,
                transports
        );
        RegistrationParameters registrationParameters = new RegistrationParameters(
                serverProperty,
                null,
                false, // 允许无 UV 的硬件密钥，同时支持生物识别
                true   // 必须存在用户交互 (UP)
        );

        RegistrationData registrationData;
        try {
            registrationData = webAuthnManager.verify(registrationRequest, registrationParameters);
        } catch (Exception e) {
            log.warn("Passkey 注册校验失败: {}", e.getMessage(), e);
            throw new IllegalArgumentException("通行密钥校验失败: " + e.getMessage());
        }

        AttestationObject attestationObj = registrationData.getAttestationObject();
        if (Objects.isNull(attestationObj)) {
            throw new IllegalArgumentException("未能解析到有效的认证对象");
        }
        AuthenticatorData<?> authData = attestationObj.getAuthenticatorData();
        AttestedCredentialData attestedCredentialData = authData.getAttestedCredentialData();
        if (Objects.isNull(attestedCredentialData)) {
            throw new IllegalArgumentException("未能解析到有效的公钥凭证");
        }

        String credentialId = Base64.encodeUrlSafe(attestedCredentialData.getCredentialId());
        Optional<PasskeyCredential> existingOpt = PasskeyUtil.findByCredentialIdAndRpId(credentialId, expectedRpId);
        Assert.isTrue(existingOpt.isEmpty(), "该通行密钥已经绑定过了");

        byte[] attestedBytes = attestedCredentialDataConverter.convert(attestedCredentialData);
        long now = System.currentTimeMillis();

        String displayName = StrUtil.trim(req.getName());
        if (StrUtil.isBlank(displayName)) {
            String userAgent = request.getHeader("User-Agent");
            displayName = buildDefaultDeviceName(userAgent);
        }
        displayName = StrUtil.subPre(displayName, 64);

        PasskeyCredential credential = new PasskeyCredential()
                .setId(IdUtil.fastSimpleUUID())
                .setName(displayName)
                .setCredentialId(credentialId)
                .setRpId(expectedRpId)
                .setAttestedCredentialData(Base64.encode(attestedBytes))
                .setSignCount(authData.getSignCount())
                .setTransports(new ArrayList<>(transports))
                .setBackupEligible(authData.isFlagBE())
                .setBackupState(authData.isFlagBS())
                .setCreatedAt(now)
                .setLastUsedAt(0L);

        PasskeyUtil.add(credential);
        log.info("已绑定新的 Passkey: {} (rpId={})", displayName, expectedRpId);
        return PasskeyView.from(credential);
    }

    /**
     * 生成 Passkey 登录选项与一次性 Challenge
     */
    public Map<String, Object> createAuthenticationOptions(HttpServletRequest request) {
        AuthUtil.limitLoginAttempts(false);

        OriginContext ctx = requireOriginContext(request);
        String origin = ctx.origin();
        String rpId = ctx.rpId();

        List<PasskeyCredential> credentials = PasskeyUtil.listByRpId(rpId);
        Assert.notEmpty(credentials, "当前域名尚未绑定通行密钥");

        byte[] challengeBytes = RandomUtil.randomBytes(CHALLENGE_BYTES);
        String challengeB64 = Base64.encodeUrlSafe(challengeBytes);
        String challengeId = IdUtil.fastSimpleUUID();

        ChallengeContext challengeContext = new ChallengeContext(challengeBytes, origin, rpId);
        CacheUtils.put(AUTH_CHALLENGE_PREFIX + challengeId, challengeContext, CHALLENGE_TTL_MS);

        List<Map<String, Object>> allowCredentials = toCredentialDescriptors(credentials);

        Map<String, Object> publicKey = new LinkedHashMap<>();
        publicKey.put("challenge", challengeB64);
        publicKey.put("rpId", rpId);
        publicKey.put("timeout", TIMEOUT_MS);
        publicKey.put("userVerification", "preferred");
        publicKey.put("allowCredentials", allowCredentials);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("challengeId", challengeId);
        result.put("publicKey", publicKey);
        return result;
    }

    /**
     * 校验 Passkey 登录断言并在通过后签发 JWT Token
     */
    public String verifyAuthentication(PasskeyLoginVerifyRequest req, HttpServletRequest request) {
        AuthUtil.limitLoginAttempts(false);

        Assert.notNull(req, "登录参数不能为空");

        String challengeId = req.getChallengeId();
        String credentialId = req.getCredentialId();
        String authenticatorDataStr = req.getAuthenticatorData();
        String clientDataJSONStr = req.getClientDataJSON();
        String signatureStr = req.getSignature();
        String userHandleStr = req.getUserHandle();

        Assert.notBlank(challengeId, "challengeId 不能为空");
        Assert.notBlank(credentialId, "credentialId 不能为空");
        Assert.notBlank(authenticatorDataStr, "authenticatorData 不能为空");
        Assert.notBlank(clientDataJSONStr, "clientDataJSON 不能为空");
        Assert.notBlank(signatureStr, "signature 不能为空");

        String cacheKey = AUTH_CHALLENGE_PREFIX + challengeId;
        ChallengeContext challengeCtx = CacheUtils.get(cacheKey);
        CacheUtils.remove(cacheKey);
        if (Objects.isNull(challengeCtx)) {
            AuthUtil.limitLoginAttempts(true);
            throw new IllegalArgumentException("登录验证已过期，请重试");
        }

        String expectedOrigin = challengeCtx.origin();
        String expectedRpId = challengeCtx.rpId();

        // 若请求带 Origin，二次确认与发起登录时一致
        OriginContext currentOrigin = resolveOriginContext(request);
        if (Objects.nonNull(currentOrigin) && !expectedOrigin.equals(currentOrigin.origin())) {
            AuthUtil.limitLoginAttempts(true);
            throw new IllegalArgumentException("请求来源不匹配");
        }

        Optional<PasskeyCredential> opt = PasskeyUtil.findByCredentialIdAndRpId(credentialId, expectedRpId);
        if (opt.isEmpty()) {
            AuthUtil.limitLoginAttempts(true);
            throw new IllegalArgumentException("未找到匹配的通行密钥");
        }
        PasskeyCredential saved = opt.get();

        try {
            byte[] credentialIdBytes = Base64.decode(credentialId);
            byte[] authenticatorDataBytes = Base64.decode(authenticatorDataStr);
            byte[] clientDataJSONBytes = Base64.decode(clientDataJSONStr);
            byte[] signatureBytes = Base64.decode(signatureStr);
            byte[] userHandleBytes = StrUtil.isNotBlank(userHandleStr)
                    ? Base64.decode(userHandleStr)
                    : null;

            byte[] savedAttestedBytes = Base64.decode(saved.getAttestedCredentialData());
            AttestedCredentialData attestedCredentialData = attestedCredentialDataConverter.convert(savedAttestedBytes);
            Set<AuthenticatorTransport> transportSet = toTransports(saved.getTransports());

            CredentialRecord credentialRecord = new CredentialRecordImpl(
                    null,
                    null,
                    saved.getBackupEligible(),
                    saved.getBackupState(),
                    saved.getSignCount(),
                    attestedCredentialData,
                    null,
                    null,
                    null,
                    transportSet
            );

            ServerProperty serverProperty = ServerProperty.builder()
                    .origin(new Origin(expectedOrigin))
                    .rpId(expectedRpId)
                    .challenge(new DefaultChallenge(challengeCtx.challenge()))
                    .build();

            AuthenticationRequest authenticationRequest = new AuthenticationRequest(
                    credentialIdBytes,
                    userHandleBytes,
                    authenticatorDataBytes,
                    clientDataJSONBytes,
                    null,
                    signatureBytes
            );
            AuthenticationParameters authenticationParameters = new AuthenticationParameters(
                    serverProperty,
                    credentialRecord,
                    List.of(credentialIdBytes),
                    false, // 与注册阶段保持一致，允许无 UV 硬件密钥
                    true   // 必须存在用户交互 (UP)
            );

            AuthenticationData authenticationData = webAuthnManager.verify(
                    authenticationRequest,
                    authenticationParameters
            );

            AuthenticatorData<?> authData = authenticationData.getAuthenticatorData();
            if (Objects.isNull(authData)) {
                throw new IllegalArgumentException("未能解析到有效的认证数据");
            }
            long newSignCount = authData.getSignCount();
            boolean newBackupState = authData.isFlagBS();
            PasskeyUtil.updateAfterLogin(saved.getCredentialId(), newSignCount, newBackupState);
        } catch (Exception e) {
            AuthUtil.limitLoginAttempts(true);
            log.warn("Passkey 登录校验失败 ip={} reason={}", AuthUtil.getIp(), e.getMessage());
            throw new IllegalArgumentException("通行密钥验证失败，请重试");
        }

        // 登录成功：清除失败计数并复用现有 JWT 签发逻辑
        String ip = AuthUtil.getIp();
        CacheUtils.remove("LimitLoginAttempts#" + ip);
        AuthUtil.resetSessionId();
        log.info("Passkey 登录成功 [{}] ip: {}", saved.getName(), ip);
        return AuthUtil.getToken();
    }

    /**
     * 重命名 Passkey
     */
    public void rename(String id, String name) {
        Assert.notBlank(id, "凭证 ID 不能为空");
        String trimmed = StrUtil.trim(name);
        Assert.notBlank(trimmed, "名称不能为空");
        trimmed = StrUtil.subPre(trimmed, 64);

        boolean updated = PasskeyUtil.rename(id, trimmed);
        Assert.isTrue(updated, "未找到对应的通行密钥");
    }

    /**
     * 删除 Passkey
     */
    public void delete(String id) {
        Assert.notBlank(id, "凭证 ID 不能为空");
        boolean removed = PasskeyUtil.delete(id);
        Assert.isTrue(removed, "未找到对应的通行密钥");
    }

    /**
     * 从请求头动态解析 Origin 与 RP ID，非法或非安全上下文时返回 null
     */
    @Nullable
    OriginContext resolveOriginContext(HttpServletRequest request) {
        try {
            return requireOriginContext(request);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * 从请求头动态解析 Origin 与 RP ID，兼容反向代理与 localhost，不合法时直接抛出异常
     */
    @NonNull
    OriginContext requireOriginContext(HttpServletRequest request) {
        String rawOrigin = request.getHeader("Origin");
        if (StrUtil.isBlank(rawOrigin)) {
            // 无 Origin 头时回退推导；仅在命中受信任反代 IP 时才采信 X-Forwarded-*
            boolean trustProxy = isTrustedReverseProxy(request);
            String scheme = trustProxy
                    ? StrUtil.trim(StrUtil.subBefore(request.getHeader("X-Forwarded-Proto"), ',', false))
                    : "";
            if (StrUtil.isBlank(scheme)) {
                scheme = request.getScheme();
            }
            String host = trustProxy
                    ? StrUtil.trim(StrUtil.subBefore(request.getHeader("X-Forwarded-Host"), ',', false))
                    : "";
            if (StrUtil.isBlank(host)) {
                host = request.getHeader("Host");
            }
            if (StrUtil.isNotBlank(host)) {
                rawOrigin = StrUtil.format("{}://{}", scheme, host);
            }
        }

        if (StrUtil.isBlank(rawOrigin)) {
            throw new IllegalArgumentException("无法识别请求来源 Origin");
        }

        URI uri;
        try {
            uri = URI.create(rawOrigin.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("无效的请求来源 Origin");
        }

        String scheme = StrUtil.nullToEmpty(uri.getScheme()).toLowerCase(Locale.ROOT);
        String host = StrUtil.nullToEmpty(uri.getHost()).toLowerCase(Locale.ROOT);
        if (StrUtil.isBlank(host)) {
            throw new IllegalArgumentException("无效的请求来源主机名");
        }

        boolean isLocalhost = "localhost".equals(host) || host.endsWith(".localhost");
        boolean isHttps = "https".equals(scheme);
        boolean isHttpLocalhost = "http".equals(scheme) && isLocalhost;

        // WebAuthn 规范要求安全上下文且 RP ID 不能是纯 IP 地址
        boolean invalidOrigin = (!isHttps && !isHttpLocalhost) || isIpAddress(host);
        if (invalidOrigin) {
            throw new IllegalArgumentException("Passkey 仅支持通过 HTTPS 域名或 localhost 访问，不支持纯 IP 或 HTTP");
        }

        // 标准化 Origin（去除默认端口与尾部路径）
        int port = uri.getPort();
        String normalizedOrigin = StrUtil.format("{}://{}", scheme, host);
        boolean isDefaultPort = (isHttps && port == 443) || ("http".equals(scheme) && port == 80);
        if (port > 0 && !isDefaultPort) {
            normalizedOrigin = StrUtil.format("{}:{}", normalizedOrigin, port);
        }
        return new OriginContext(normalizedOrigin, host);
    }

    private static boolean isTrustedReverseProxy(HttpServletRequest request) {
        Boolean enabled = ConfigUtil.CONFIG.getReverseProxyTrustIpListEnabled();
        if (!Boolean.TRUE.equals(enabled)) {
            return false;
        }
        List<String> trustList = ConfigUtil.CONFIG.getReverseProxyTrustIpList();
        return CollUtil.isNotEmpty(trustList) && trustList.contains(request.getRemoteAddr());
    }

    private static boolean isIpAddress(String host) {
        String unwrapped = StrUtil.strip(host, "[", "]");
        return Validator.isIpv4(unwrapped) || Validator.isIpv6(unwrapped);
    }

    private static List<Map<String, Object>> toCredentialDescriptors(List<PasskeyCredential> credentials) {
        return credentials.stream()
                .map(item -> {
                    Map<String, Object> cred = new LinkedHashMap<>();
                    cred.put("type", "public-key");
                    cred.put("id", item.getCredentialId());
                    List<String> transports = item.getTransports();
                    if (CollUtil.isNotEmpty(transports)) {
                        cred.put("transports", transports);
                    }
                    return cred;
                })
                .toList();
    }

    private static Set<AuthenticatorTransport> toTransports(List<String> transports) {
        if (CollUtil.isEmpty(transports)) {
            return Set.of();
        }
        Set<AuthenticatorTransport> set = new LinkedHashSet<>();
        for (String t : transports) {
            try {
                set.add(AuthenticatorTransport.create(t));
            } catch (Exception ignored) {
                // 忽略浏览器可能返回的非标准传输类型
            }
        }
        return set;
    }

    private static String buildDefaultDeviceName(String userAgent) {
        UserAgent ua = UserAgentUtil.parse(userAgent);
        if (Objects.isNull(ua)) {
            return "通行密钥";
        }

        OS os = ua.getOs();
        Browser browser = ua.getBrowser();

        String osName = Objects.nonNull(os) && !os.isUnknown() ? os.getName() : "";
        String browserName = Objects.nonNull(browser) && !browser.isUnknown() ? browser.getName() : "";

        if (StrUtil.isAllNotBlank(osName, browserName)) {
            return StrUtil.format("{} · {}", osName, browserName);
        }
        if (StrUtil.isNotBlank(osName)) {
            return osName + " 通行密钥";
        }
        if (StrUtil.isNotBlank(browserName)) {
            return browserName + " 通行密钥";
        }
        return "通行密钥";
    }

    record OriginContext(String origin, String rpId) {
    }

    record ChallengeContext(byte[] challenge, String origin, String rpId) {
    }
}
