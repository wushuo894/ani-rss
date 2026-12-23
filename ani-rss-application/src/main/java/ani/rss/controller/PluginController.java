package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.entity.plugin.CustomPluginSource;
import ani.rss.entity.plugin.PluginInfo;
import ani.rss.entity.plugin.PluginSource;
import ani.rss.entity.plugin.PluginSources;
import ani.rss.entity.web.Result;
import ani.rss.service.PluginService;
import cn.hutool.core.collection.CollUtil;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 插件市场与本地插件管理接口
 */
@RestController
@RequiredArgsConstructor
public class PluginController extends BaseController {

    private final PluginService pluginService;

    @Auth
    @Operation(summary = "插件列表")
    @PostMapping("/plugins")
    public Result<PluginSource> plugins(@RequestParam(value = "refresh", defaultValue = "false") Boolean refresh) {
        return Result.success(pluginService.list(refresh));
    }

    @Auth
    @Operation(summary = "安装或更新插件")
    @PostMapping("/plugins/install")
    public Result<Void> install(@RequestBody PluginInfo plugin) {
        pluginService.install(plugin);
        return Result.success("插件安装/更新成功，请重启 ANI-RSS 后生效");
    }

    @Auth
    @Operation(summary = "一键更新所有插件")
    @PostMapping("/plugins/updateAll")
    public Result<List<String>> updateAll() {
        List<String> updated = pluginService.updateAll();
        if (CollUtil.isEmpty(updated)) {
            return Result.success(updated).setMessage("所有插件均为最新版本");
        }
        return Result.success(updated)
                .setMessage("已更新 " + updated.size() + " 个插件，请重启 ANI-RSS 后生效");
    }

    @Auth
    @Operation(summary = "上传插件")
    @PostMapping(value = "/plugins/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> upload(@RequestParam("file") MultipartFile file) {
        pluginService.upload(file);
        return Result.success("插件上传成功，请重启 ANI-RSS 后生效");
    }

    @Auth
    @Operation(summary = "卸载插件")
    @PostMapping("/plugins/delete")
    public Result<Void> delete(@RequestParam("filename") String filename) {
        pluginService.delete(filename);
        return Result.success("插件已卸载，请重启 ANI-RSS 后生效");
    }

    @Auth
    @Operation(summary = "获取插件源配置")
    @PostMapping("/plugins/sources")
    public Result<PluginSources> sources() {
        return Result.success(pluginService.getSources());
    }

    @Auth
    @Operation(summary = "保存第三方插件源配置")
    @PostMapping("/plugins/sources/save")
    public Result<List<CustomPluginSource>> saveSources(@RequestBody(required = false) List<CustomPluginSource> sources) {
        List<CustomPluginSource> saved = pluginService.saveSources(sources);
        return Result.success(saved).setMessage("插件源保存成功");
    }
}
