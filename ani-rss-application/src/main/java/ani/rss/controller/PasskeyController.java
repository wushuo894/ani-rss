package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.auth.enums.AuthType;
import ani.rss.entity.Global;
import ani.rss.entity.passkey.*;
import ani.rss.entity.web.Result;
import ani.rss.entity.web.ResultCode;
import ani.rss.service.PasskeyService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Passkey 通行密钥登录与管理接口
 */
@RestController
@RequestMapping("/passkey")
@RequiredArgsConstructor
public class PasskeyController extends BaseController {

    private final PasskeyService passkeyService;

    @Operation(summary = "查询当前域名 Passkey 可用状态")
    @PostMapping("/status")
    public Result<Map<String, Object>> status() {
        HttpServletRequest request = Global.REQUEST.get();
        return Result.success(passkeyService.getStatus(request));
    }

    @Operation(summary = "获取 Passkey 登录选项")
    @PostMapping("/login/options")
    public Result<Map<String, Object>> loginOptions() {
        HttpServletRequest request = Global.REQUEST.get();
        return Result.success(passkeyService.createAuthenticationOptions(request));
    }

    @Operation(summary = "校验 Passkey 登录断言")
    @PostMapping("/login/verify")
    public Result<String> loginVerify(@RequestBody PasskeyLoginVerifyRequest req) {
        HttpServletRequest request = Global.REQUEST.get();
        String token = passkeyService.verifyAuthentication(req, request);
        return new Result<String>()
                .setCode(ResultCode.HTTP_OK)
                .setMessage("登录成功")
                .setData(token);
    }

    @Auth(type = {AuthType.IP_WHITE_LIST, AuthType.HEADER})
    @Operation(summary = "获取已绑定的 Passkey 列表")
    @PostMapping("/list")
    public Result<List<PasskeyView>> list() {
        return Result.success(passkeyService.listViews());
    }

    @Auth(type = {AuthType.IP_WHITE_LIST, AuthType.HEADER})
    @Operation(summary = "获取 Passkey 注册选项")
    @PostMapping("/register/options")
    public Result<Map<String, Object>> registerOptions() {
        HttpServletRequest request = Global.REQUEST.get();
        return Result.success(passkeyService.createRegistrationOptions(request));
    }

    @Auth(type = {AuthType.IP_WHITE_LIST, AuthType.HEADER})
    @Operation(summary = "校验并保存新的 Passkey")
    @PostMapping("/register/verify")
    public Result<PasskeyView> registerVerify(@RequestBody PasskeyRegisterVerifyRequest req) {
        HttpServletRequest request = Global.REQUEST.get();
        PasskeyView view = passkeyService.verifyRegistration(req, request);
        return new Result<PasskeyView>()
                .setCode(ResultCode.HTTP_OK)
                .setMessage("通行密钥绑定成功")
                .setData(view);
    }

    @Auth(type = {AuthType.IP_WHITE_LIST, AuthType.HEADER})
    @Operation(summary = "重命名 Passkey")
    @PostMapping("/rename")
    public Result<Void> rename(@RequestBody PasskeyRenameRequest req) {
        passkeyService.rename(req.getId(), req.getName());
        return Result.success("重命名成功");
    }

    @Auth(type = {AuthType.IP_WHITE_LIST, AuthType.HEADER})
    @Operation(summary = "删除 Passkey")
    @PostMapping("/delete")
    public Result<Void> delete(@RequestBody PasskeyDeleteRequest req) {
        passkeyService.delete(req.getId());
        return Result.success("删除成功");
    }
}
