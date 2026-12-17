package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.commons.ExceptionUtils;
import ani.rss.entity.UpdateInfo;
import ani.rss.entity.web.Result;
import ani.rss.service.UpdateService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequiredArgsConstructor
public class UpdateController extends BaseController {

    private final UpdateService updateService;

    /**
     * 查询可用版本和发布说明，供前端单独检查更新。
     */
    @Auth
    @Operation(summary = "检查程序更新")
    @PostMapping("/checkUpdate")
    public Result<UpdateInfo> checkUpdate() {
        return Result.success(updateService.checkUpdate());
    }

    /**
     * 手动更新沿用现有接口，允许用户主动安装跨版本更新。
     */
    @Auth
    @Operation(summary = "更新")
    @PostMapping("/update")
    public Result<Void> update() {
        try {
            // 现有前端根据消息前缀判断是否等待服务重启。
            return Result.success(switch (updateService.startUpdate()) {
                case STARTED -> "更新成功, 正在重启...";
                case IN_PROGRESS -> "更新失败，已有更新任务正在进行";
                case NO_UPDATE -> "更新失败，当前没有可用更新";
            });
        } catch (Exception e) {
            String message = ExceptionUtils.getMessage(e);
            log.error("更新失败 {}", message, e);
            return Result.success("更新失败，{}", message);
        }
    }
}
