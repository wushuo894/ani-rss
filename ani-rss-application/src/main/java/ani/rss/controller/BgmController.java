package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.entity.Ani;
import ani.rss.entity.BgmInfo;
import ani.rss.entity.BgmMe;
import ani.rss.entity.Config;
import ani.rss.entity.web.Result;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.BgmTokenUtil;
import ani.rss.util.other.BgmUtil;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.lang.Opt;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import wushuo.tmdb.api.entity.Tmdb;

import java.util.List;
import java.util.Map;

@RestController
public class BgmController extends BaseController {

    @Auth
    @Operation(summary = "搜索BGM条目")
    @PostMapping("/searchBgm")
    public Result<List<BgmInfo>> searchBgm(@RequestParam("name") String name) {
        List<BgmInfo> search = BgmUtil.search(name);
        return Result.success(search);
    }

    @Auth
    @Operation(summary = "将指定id的BGM番剧转换为订阅")
    @PostMapping("/getAniBySubjectId")
    public Result<Ani> getAniBySubjectId(@RequestParam("id") String id) {
        BgmInfo bgmInfo = BgmUtil.getBgmInfo(id, true);
        Ani ani = BgmUtil.toAni(bgmInfo, AniUtil.createAni());
        ani
                .setCustomDownloadPath(true);
        return Result.success(ani);
    }

    @Auth
    @Operation(summary = "获取BGM标题")
    @PostMapping("/getBgmTitle")
    public Result<String> getBgmTitle(@RequestBody Ani ani) {
        Tmdb tmdb = ani.getTmdb();
        BgmInfo bgmInfo = BgmUtil.getBgmInfo(ani);
        String finalName = BgmUtil.getFinalName(bgmInfo, tmdb);
        return Result.success(r -> r.setData(finalName));
    }

    @Auth
    @Operation(summary = "获取评分")
    @PostMapping("/rate")
    public Result<Integer> rate(@RequestBody Ani ani) {
        String subjectId = BgmUtil.getSubjectId(ani);
        Integer rate = BgmUtil.rate(subjectId, null);
        return Result.success(rate);
    }

    @Auth
    @Operation(summary = "进行评分")
    @PostMapping("/setRate")
    public Result<Integer> setRate(@RequestBody Ani ani) {
        String subjectId = BgmUtil.getSubjectId(ani);
        Integer score = Opt.ofNullable(ani.getScore())
                .map(Double::intValue)
                .orElse(null);

        Integer rate = BgmUtil.rate(subjectId, score);
        return Result.success(rate).setMessage("保存评分成功");
    }

    @Auth
    @Operation(summary = "获取当前BGM账号信息")
    @PostMapping("/meBgm")
    public Result<BgmMe> meBgm() {
        int expiresDays = BgmUtil.getExpiresDays();
        BgmMe me = BgmUtil.me();
        me.setExpiresDays(expiresDays);
        return Result.success(me);
    }

    /**
     * 使用已保存的应用信息换取令牌，回调成功后无需再从设置页保存。
     */
    @Auth
    @Operation(summary = "BGM授权回调")
    @PostMapping("/bgm/oauth/callback")
    public Result<Void> callback(@RequestParam("code") String code) {
        Config config = ConfigUtil.snapshot();
        String bgmAppID = config.getBgmAppID();
        String bgmAppSecret = config.getBgmAppSecret();
        String bgmRedirectUri = config.getBgmRedirectUri();

        Map<String, String> bodyMap = Map.of(
                "grant_type", "authorization_code",
                "client_id", bgmAppID,
                "client_secret", bgmAppSecret,
                "code", code,
                "redirect_uri", bgmRedirectUri
        );

        BgmTokenUtil.exchangeToken(bodyMap);
        return Result.success("授权成功, 现在你可以关闭此窗口");
    }
}
