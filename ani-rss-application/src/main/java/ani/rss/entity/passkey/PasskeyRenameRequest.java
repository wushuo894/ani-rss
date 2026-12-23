package ani.rss.entity.passkey;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * Passkey 重命名请求
 */
@Data
@Accessors(chain = true)
@Schema(description = "Passkey 重命名请求")
public class PasskeyRenameRequest implements Serializable {

    /**
     * 凭证 ID
     */
    @Schema(description = "凭证 ID")
    private String id;

    /**
     * 新名称
     */
    @Schema(description = "新名称")
    private String name;
}
