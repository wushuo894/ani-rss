package ani.rss.entity.passkey;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * Passkey 注册校验请求
 */
@Data
@Accessors(chain = true)
@Schema(description = "Passkey 注册校验请求")
public class PasskeyRegisterVerifyRequest implements Serializable {

    /**
     * 本次注册会话 ID
     */
    @Schema(description = "注册会话 ID")
    private String challengeId;

    /**
     * 自定义名称
     */
    @Schema(description = "自定义名称")
    private String name;

    /**
     * 浏览器返回的 attestationObject (Base64URL)
     */
    @Schema(description = "attestationObject (Base64URL)")
    private String attestationObject;

    /**
     * 浏览器返回的 clientDataJSON (Base64URL)
     */
    @Schema(description = "clientDataJSON (Base64URL)")
    private String clientDataJSON;

    /**
     * 认证器传输方式
     */
    @Schema(description = "认证器传输方式")
    private List<String> transports;
}
