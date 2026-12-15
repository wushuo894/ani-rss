package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.entity.Global;
import ani.rss.entity.Theme;
import ani.rss.entity.Themes;
import ani.rss.entity.web.ContentType;
import ani.rss.entity.web.Result;
import ani.rss.service.ThemesService;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ThemeController extends BaseController {

    @Resource
    private ThemesService themesService;

    /**
     * 返回当前主题的 CSS 入口，由浏览器加载主题样式。
     */
    @Operation(summary = "主题")
    @GetMapping("/theme.css")
    public void themeCss() {
        HttpServletResponse response = Global.RESPONSE.get();
        // 禁用缓存，以便切换主题后获取最新样式入口
        setCacheControl(response, 0);

        Theme theme = ConfigUtil.CONFIG.getTheme();
        String url = theme.getUrl();

        // 默认主题没有外部样式地址，直接返回空 CSS
        if (StrUtil.isBlank(url)) {
            write(200, ContentType.TEXT_CSS, "/* empty css */");
            return;
        }

        Long t = theme.getT();
        // 通过 CSS @import 引入当前选中的主题样式
        String s = StrUtil.format("@import url('{}?t={}');", url, t);
        write(200, ContentType.TEXT_CSS, s);
    }

    /**
     * 获取可选主题及其分类标签。
     *
     * @param refresh 是否强制刷新本地主题列表缓存
     * @return 主题列表
     */
    @Auth
    @Operation(summary = "主题列表")
    @GetMapping("/themes")
    public Result<Themes> themes(@RequestParam(value = "refresh", defaultValue = "false") Boolean refresh) {
        Themes themes = themesService.themes(refresh);
        return Result.success(themes);
    }
}
