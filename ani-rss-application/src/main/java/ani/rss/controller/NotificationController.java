package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.entity.Ani;
import ani.rss.entity.BgmInfo;
import ani.rss.entity.NotificationConfig;
import ani.rss.entity.plugin.PluginInfo;
import ani.rss.entity.web.Result;
import ani.rss.enums.NotificationStatusEnum;
import ani.rss.notification.BaseNotification;
import ani.rss.notification.TelegramNotification;
import ani.rss.service.PluginService;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.BgmUtil;
import ani.rss.util.other.NotificationUtil;
import ani.rss.util.other.TmdbUtils;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import wushuo.tmdb.api.entity.Tmdb;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@RestController
public class NotificationController extends BaseController {

    @Auth
    @Operation(summary = "已加载的通知插件列表")
    @PostMapping("/notificationPlugins")
    public Result<List<PluginInfo>> notificationPlugins() {
        return Result.success(PluginService.listLoadedNotificationPlugins());
    }

    @Auth
    @Operation(summary = "测试通知")
    @PostMapping("/testNotification")
    public Result<Void> testNotification(@RequestBody NotificationConfig notificationConfig) {
        BaseNotification baseNotification = NotificationUtil.resolveNotification(notificationConfig);
        // 旧配置或已卸载插件可能找不到对应通知实现
        if (Objects.isNull(baseNotification)) {
            return Result.error("该通知类型或插件已不受支持");
        }
        Ani ani = AniUtil.createAni();
        BgmInfo bgmInfo = BgmUtil.getBgmInfo("292970", true);
        BgmUtil.toAni(bgmInfo, ani);

        String image = ani.getImage();
        String title = ani.getTitle();

        ani.setCover(AniUtil.saveCover(image))
                .setCurrentEpisodeNumber(6)
                .setTotalEpisodeNumber(12)
                .setSubgroup("未知字幕组");

        Optional<Tmdb> tmdb = TmdbUtils.getTmdbTv(title);

        tmdb.ifPresent(ani::setTmdb);

        try {
            baseNotification.test(notificationConfig, ani, "test", NotificationStatusEnum.DOWNLOAD_START);
            return Result.success();
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    @Auth
    @Operation(summary = "新的通知")
    @PostMapping("/newNotification")
    public Result<NotificationConfig> newNotification() {
        NotificationConfig notificationConfig = NotificationConfig.createNotificationConfig();
        return Result.success(notificationConfig);
    }

    @Auth
    @Operation(summary = "获取TG最近消息")
    @PostMapping("/getTgUpdates")
    public Result<List<TelegramNotification.Message.Chat>> getUpdates(@RequestBody NotificationConfig notificationConfig) {
        List<TelegramNotification.Message.Chat> map = TelegramNotification.getUpdates(notificationConfig);
        return Result.success(map);
    }

}
