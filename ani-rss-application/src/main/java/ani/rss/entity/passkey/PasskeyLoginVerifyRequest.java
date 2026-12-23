package ani.rss.entity.passkey;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * Passkey 登录校验请求
 */
@Data
@Accessors(chain = true)
@Schema(description = "Passkey 登录校验请求")
public class PasskeyLoginVerifyRequest implements Serializable {

    /**
     * 本次登录会话 ID
     */
    @Schema(description = "登录会话 ID")
    private String challengeId;

    /**
     * Credential ID (Base64URL)
     */
    @Schema(description = "Credential ID (Base64URL)")
    private String credentialId;

    /**
     * 浏览器返回的 authenticatorData (Base64URL)
     */
    @Schema(description = "authenticatorData (Base64URL)")
    private String authenticatorData;

    /**
     * 浏览器返回的 clientDataJSON (Base64URL)
     */
    @Schema(description = "clientDataJSON (Base64URL)")
    private String clientDataJSON;

    /**
     * 浏览器返回的签名 (Base64URL)
     */
    @Schema(description = "signature (Base64URL)")
    private String signature;

    /**
     * 浏览器返回的 userHandle (Base64URL)
     */
    @Schema(description = "userHandle (Base64URL)")
    private String userHandle;
}
