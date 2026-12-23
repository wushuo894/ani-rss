package ani.rss.service;

import ani.rss.entity.Global;
import ani.rss.entity.passkey.PasskeyCredential;
import ani.rss.entity.passkey.PasskeyLoginVerifyRequest;
import ani.rss.entity.passkey.PasskeyRegisterVerifyRequest;
import ani.rss.entity.passkey.PasskeyView;
import ani.rss.util.other.PasskeyUtil;
import com.webauthn4j.converter.AttestationObjectConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.data.attestation.AttestationObject;
import com.webauthn4j.data.attestation.authenticator.AAGUID;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData;
import com.webauthn4j.data.attestation.authenticator.EC2COSEKey;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.attestation.statement.NoneAttestationStatement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PasskeyService 与 PasskeyUtil (passkeys.json) 端到端单元测试
 */
class PasskeyServiceTest {

    @TempDir
    Path tempDir;

    private String originalConfigProp;
    private PasskeyService passkeyService;

    @BeforeEach
    void setUp() {
        originalConfigProp = System.getProperty("CONFIG");
        System.setProperty("CONFIG", tempDir.toAbsolutePath().toString());
        PasskeyUtil.PASSKEY_LIST.clear();
        passkeyService = new PasskeyService();

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("127.0.0.1");
        Global.REQUEST.set(req);
    }

    @AfterEach
    void tearDown() {
        Global.REQUEST.remove();
        PasskeyUtil.PASSKEY_LIST.clear();
        if (originalConfigProp == null) {
            System.clearProperty("CONFIG");
        } else {
            System.setProperty("CONFIG", originalConfigProp);
        }
    }

    @Test
    void testOriginValidation() {
        MockHttpServletRequest httpsReq = new MockHttpServletRequest();
        httpsReq.addHeader("Origin", "https://ani.example.com");
        PasskeyService.OriginContext ctx1 = passkeyService.requireOriginContext(httpsReq);
        assertEquals("https://ani.example.com", ctx1.origin());
        assertEquals("ani.example.com", ctx1.rpId());

        MockHttpServletRequest localhostReq = new MockHttpServletRequest();
        localhostReq.addHeader("Origin", "http://localhost:7789");
        PasskeyService.OriginContext ctx2 = passkeyService.requireOriginContext(localhostReq);
        assertEquals("http://localhost:7789", ctx2.origin());
        assertEquals("localhost", ctx2.rpId());

        MockHttpServletRequest ipReq = new MockHttpServletRequest();
        ipReq.addHeader("Origin", "http://192.168.1.10:7789");
        assertNull(passkeyService.resolveOriginContext(ipReq));
        assertThrows(IllegalArgumentException.class, () -> passkeyService.requireOriginContext(ipReq));

        MockHttpServletRequest loopbackIpReq = new MockHttpServletRequest();
        loopbackIpReq.addHeader("Origin", "http://127.0.0.1:7789");
        assertNull(passkeyService.resolveOriginContext(loopbackIpReq));
    }

    @Test
    @SuppressWarnings("unchecked")
    void testRegisterReloadAuthenticateRenameAndDelete() throws Exception {
        String origin = "https://ani.example.com";
        String rpId = "ani.example.com";

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("Origin", origin);
        request.addHeader("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Chrome/130.0.0.0");
        Global.REQUEST.set(request);

        // 1. 生成注册选项
        Map<String, Object> regOpts = passkeyService.createRegistrationOptions(request);
        String challengeId = (String) regOpts.get("challengeId");
        Map<String, Object> pubKey = (Map<String, Object>) regOpts.get("publicKey");
        String challengeB64 = (String) pubKey.get("challenge");
        assertNotNull(challengeId);
        assertNotNull(challengeB64);

        // 2. 生成真实 ES256 密钥对并构造 WebAuthn 注册数据
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair keyPair = kpg.generateKeyPair();
        ECPublicKey ecPublicKey = (ECPublicKey) keyPair.getPublic();

        byte[] credentialId = new byte[16];
        for (int i = 0; i < credentialId.length; i++) {
            credentialId[i] = (byte) (i + 1);
        }
        EC2COSEKey coseKey = EC2COSEKey.create(ecPublicKey, COSEAlgorithmIdentifier.ES256);
        AttestedCredentialData attestedCredentialData = new AttestedCredentialData(
                AAGUID.ZERO,
                credentialId,
                coseKey
        );

        byte[] rpIdHash = MessageDigest.getInstance("SHA-256").digest(rpId.getBytes(StandardCharsets.UTF_8));
        byte flags = (byte) (AuthenticatorData.BIT_UP | AuthenticatorData.BIT_AT | AuthenticatorData.BIT_BE | AuthenticatorData.BIT_BS);
        AuthenticatorData<com.webauthn4j.data.extension.authenticator.RegistrationExtensionAuthenticatorOutput> authData =
                new AuthenticatorData<>(rpIdHash, flags, 1L, attestedCredentialData);
        AttestationObject attestationObject = new AttestationObject(authData, new NoneAttestationStatement());

        ObjectConverter objectConverter = new ObjectConverter();
        byte[] attestationObjectBytes = new AttestationObjectConverter(objectConverter)
                .convertToBytes(attestationObject);

        String regClientDataJson = """
                {
                  "type": "webauthn.create",
                  "challenge": "%s",
                  "origin": "%s",
                  "crossOrigin": false
                }
                """.formatted(challengeB64, origin);

        PasskeyRegisterVerifyRequest regVerifyReq = new PasskeyRegisterVerifyRequest()
                .setChallengeId(challengeId)
                .setName("测试 MacBook")
                .setAttestationObject(base64Url(attestationObjectBytes))
                .setClientDataJSON(base64Url(regClientDataJson.getBytes(StandardCharsets.UTF_8)))
                .setTransports(List.of("internal", "hybrid"));

        // 3. 验证注册并确认已写入 passkeys.json
        PasskeyView view = passkeyService.verifyRegistration(regVerifyReq, request);
        assertEquals("测试 MacBook", view.getName());
        assertEquals(rpId, view.getRpId());

        File passkeyFile = PasskeyUtil.getPasskeyFile();
        assertTrue(passkeyFile.exists(), "passkeys.json 应当已落盘");

        // 4. 模拟程序重启从 passkeys.json 重新加载
        PasskeyUtil.PASSKEY_LIST.clear();
        PasskeyUtil.load();
        assertEquals(1, PasskeyUtil.list().size());

        // 5. 生成登录选项并用私钥签名
        Map<String, Object> loginOpts = passkeyService.createAuthenticationOptions(request);
        String loginChallengeId = (String) loginOpts.get("challengeId");
        Map<String, Object> loginPubKey = (Map<String, Object>) loginOpts.get("publicKey");
        String loginChallengeB64 = (String) loginPubKey.get("challenge");

        String authClientDataJson = """
                {
                  "type": "webauthn.get",
                  "challenge": "%s",
                  "origin": "%s",
                  "crossOrigin": false
                }
                """.formatted(loginChallengeB64, origin);
        byte[] authClientDataBytes = authClientDataJson.getBytes(StandardCharsets.UTF_8);
        byte[] clientDataHash = MessageDigest.getInstance("SHA-256").digest(authClientDataBytes);

        // 构造 37 字节 authenticatorData: rpIdHash(32) + flags(1) + signCount(4)
        ByteArrayOutputStream authDataOut = new ByteArrayOutputStream();
        authDataOut.write(rpIdHash);
        authDataOut.write((byte) (AuthenticatorData.BIT_UP | AuthenticatorData.BIT_BE | AuthenticatorData.BIT_BS));
        authDataOut.write(ByteBuffer.allocate(4).putInt(2).array());
        byte[] authenticatorDataBytes = authDataOut.toByteArray();

        Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(keyPair.getPrivate());
        sig.update(authenticatorDataBytes);
        sig.update(clientDataHash);
        byte[] signatureBytes = sig.sign();

        PasskeyLoginVerifyRequest loginVerifyReq = new PasskeyLoginVerifyRequest()
                .setChallengeId(loginChallengeId)
                .setCredentialId(base64Url(credentialId))
                .setAuthenticatorData(base64Url(authenticatorDataBytes))
                .setClientDataJSON(base64Url(authClientDataBytes))
                .setSignature(base64Url(signatureBytes));

        String token = passkeyService.verifyAuthentication(loginVerifyReq, request);
        assertNotNull(token);
        assertFalse(token.isBlank());

        PasskeyCredential updated = PasskeyUtil.list().getFirst();
        assertEquals(2L, updated.getSignCount());
        assertTrue(updated.getLastUsedAt() > 0);

        // 6. 测试重命名与删除
        passkeyService.rename(view.getId(), "办公室 Mac");
        assertEquals("办公室 Mac", PasskeyUtil.list().getFirst().getName());

        passkeyService.delete(view.getId());
        assertTrue(PasskeyUtil.list().isEmpty());
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
