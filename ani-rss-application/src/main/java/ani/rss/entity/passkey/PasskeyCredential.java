package ani.rss.entity.passkey;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Passkey 通行密钥凭证（持久化在 passkeys.json）
 */
@Data
@Accessors(chain = true)
@Schema(description = "Passkey 通行密钥凭证")
public class PasskeyCredential implements Serializable {

    /**
     * 本地唯一标识（用于列表展示、重命名与删除）
     */
    @Schema(description = "本地唯一标识")
    private String id;

    /**
     * 用户自定义备注名
     */
    @Schema(description = "备注名")
    private String name;

    /**
     * WebAuthn Credential ID（Base64URL 编码）
     */
    @Schema(description = "Credential ID (Base64URL)")
    private String credentialId;

    /**
     * 注册时绑定的 RP ID（域名或 localhost）
     */
    @Schema(description = "绑定的 RP ID")
    private String rpId;

    /**
     * 序列化后的 AttestedCredentialData（Base64 编码，包含 AAGUID、Credential ID 与 COSE 公钥）
     */
    @Schema(description = "AttestedCredentialData (Base64)")
    private String attestedCredentialData;

    /**
     * 签名计数器，用于防止凭证克隆重放
     */
    @Schema(description = "签名计数器")
    private long signCount;

    /**
     * 认证器传输方式（如 internal、hybrid、usb、nfc、ble）
     */
    @Schema(description = "传输方式")
    private List<String> transports = new ArrayList<>();

    /**
     * WebAuthn Backup Eligible 标志
     */
    @Schema(description = "是否支持同步备份")
    private Boolean backupEligible;

    /**
     * WebAuthn Backup State 标志
     */
    @Schema(description = "当前是否已同步备份")
    private Boolean backupState;

    /**
     * 创建时间戳（毫秒）
     */
    @Schema(description = "创建时间戳")
    private Long createdAt;

    /**
     * 最后登录使用时间戳（毫秒，0 表示尚未使用）
     */
    @Schema(description = "最后使用时间戳")
    private Long lastUsedAt;
}
