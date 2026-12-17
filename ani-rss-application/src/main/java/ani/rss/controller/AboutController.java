package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.auth.fun.IpWhitelist;
import ani.rss.entity.About;
import ani.rss.entity.Global;
import ani.rss.entity.JvmInfo;
import ani.rss.entity.web.Result;
import ani.rss.service.AboutService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AboutController extends BaseController {

    private final AboutService aboutService;

    /**
     * 返回本地运行版本。
     */
    @Auth
    @Operation(summary = "查看关于信息")
    @PostMapping("/about")
    public Result<About> about() {
        return Result.success(aboutService.about());
    }

    /**
     * 返回本地 JVM 诊断信息。
     */
    @Auth
    @Operation(summary = "查看 JDK 与 JVM 运行信息")
    @PostMapping("/jvm")
    public Result<JvmInfo> jvm() {
        return Result.success(aboutService.jvm());
    }

    /**
     * 请求进程退出，由启动器接管重启。
     */
    @Auth
    @Operation(summary = "重启服务")
    @PostMapping("/service/restart")
    public Result<Void> restart() {
        aboutService.restart();
        return Result.success("正在重启");
    }

    /**
     * 请求关闭服务。
     */
    @Auth
    @Operation(summary = "停止服务")
    @PostMapping("/service/stop")
    public Result<Void> stopService() {
        aboutService.shutdown();
        return Result.success("正在关闭");
    }

    private final IpWhitelist ipWhitelist = new IpWhitelist();

    @Operation(summary = "IP白名单测试")
    @PostMapping("/testIpWhitelist")
    public Result<Void> testIpWhitelist() {
        HttpServletRequest request = Global.REQUEST.get();
        Boolean b = ipWhitelist.apply(request);
        if (b) {
            return Result.success();
        }
        return Result.error();
    }
}
