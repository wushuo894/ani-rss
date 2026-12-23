package ani.rss.entity.passkey;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * Passkey 删除请求
 */
@Data
@Accessors(chain = true)
@Schema(description = "Passkey 删除请求")
public class PasskeyDeleteRequest implements Serializable {

    /**
     * 凭证 ID
     */
    @Schema(description = "凭证 ID")
    private String id;
}
