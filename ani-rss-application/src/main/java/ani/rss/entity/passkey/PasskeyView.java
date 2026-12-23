package ani.rss.entity.passkey;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Passkey 前端展示项
 */
@Data
@Accessors(chain = true)
@Schema(description = "Passkey 前端展示项")
public class PasskeyView implements Serializable {

    /**
     * 本地唯一标识
     */
    @Schema(description = "本地唯一标识")
    private String id;

    /**
     * 备注名
     */
    @Schema(description = "备注名")
    private String name;

    /**
     * 绑定的 RP ID
     */
    @Schema(description = "绑定的 RP ID")
    private String rpId;

    /**
     * 传输方式
     */
    @Schema(description = "传输方式")
    private List<String> transports;

    /**
     * 是否已同步备份
     */
    @Schema(description = "是否已同步备份")
    private Boolean backupState;

    /**
     * 创建时间戳
     */
    @Schema(description = "创建时间戳")
    private Long createdAt;

    /**
     * 最后使用时间戳
     */
    @Schema(description = "最后使用时间戳")
    private Long lastUsedAt;

    public static PasskeyView from(PasskeyCredential c) {
        List<String> transports = c.getTransports();
        return new PasskeyView()
                .setId(c.getId())
                .setName(c.getName())
                .setRpId(c.getRpId())
                .setTransports(Objects.isNull(transports) ? List.of() : new ArrayList<>(transports))
                .setBackupState(Boolean.TRUE.equals(c.getBackupState()))
                .setCreatedAt(c.getCreatedAt())
                .setLastUsedAt(c.getLastUsedAt());
    }
}
