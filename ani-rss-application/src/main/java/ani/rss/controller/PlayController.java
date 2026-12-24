package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.entity.Ani;
import ani.rss.entity.PlayDetail;
import ani.rss.entity.PlayItem;
import ani.rss.entity.web.Result;
import ani.rss.service.PlayService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequiredArgsConstructor
public class PlayController extends BaseController {

    private final PlayService playService;

    @Auth
    @Operation(summary = "获取视频列表")
    @PostMapping("/playList")
    public Result<List<PlayItem>> playList(@RequestBody Ani ani) {
        List<PlayItem> collect = playService.getPlayList(ani);
        return Result.success(collect);
    }

    @Auth
    @Operation(summary = "获取番剧播放详情")
    @PostMapping("/playDetail")
    public Result<PlayDetail> playDetail(@RequestBody Ani ani) {
        PlayDetail detail = playService.getPlayDetail(ani);
        if (Objects.isNull(detail)) {
            return Result.error("订阅不存在");
        }
        return Result.success(detail);
    }
}
