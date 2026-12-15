package ani.rss.util.other;

import ani.rss.entity.Ani;
import ani.rss.entity.Config;
import ani.rss.entity.NotificationConfig;
import ani.rss.enums.NotificationStatusEnum;
import ani.rss.enums.NotificationTypeEnum;
import ani.rss.notification.*;
import ani.rss.service.PluginService;
import cn.hutool.core.thread.ExecutorBuilder;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ReflectUtil;
import jakarta.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;

@Slf4j
public class NotificationUtil {
    private static final ExecutorService EXECUTOR_SERVICE = ExecutorBuilder.create()
            .setCorePoolSize(1)
            .setMaxPoolSize(1)
            .setWorkQueue(new LinkedBlockingQueue<>(256))
            .build();

    public final static Map<NotificationTypeEnum, Class<? extends BaseNotification>>
            NOTIFICATION_MAP =
            Map.ofEntries(
                    Map.entry(NotificationTypeEnum.EMBY_REFRESH, EmbyRefreshNotification.class),
                    Map.entry(NotificationTypeEnum.MAIL, MailNotification.class),
                    Map.entry(NotificationTypeEnum.SERVER_CHAN, ServerChanNotification.class),
                    Map.entry(NotificationTypeEnum.TELEGRAM, TelegramNotification.class),
                    Map.entry(NotificationTypeEnum.WEB_HOOK, WebHookNotification.class),
                    Map.entry(NotificationTypeEnum.SHELL, ShellNotification.class),
                    Map.entry(NotificationTypeEnum.FILE_MOVE, FileMoveNotification.class),
                    Map.entry(NotificationTypeEnum.OPEN_LIST_UPLOAD, OpenListUploadNotification.class),
                    Map.entry(NotificationTypeEnum.BARK, BarkNotification.class),
                    Map.entry(NotificationTypeEnum.ASTRBOT, AstrBotNotification.class)
            );

    /**
     * 解析通知实现实例（同时支持内置渠道与外部通知插件）
     */
    @Nullable
    public static BaseNotification resolveNotification(@Nullable NotificationConfig notificationConfig) {
        if (Objects.isNull(notificationConfig) || Objects.isNull(notificationConfig.getNotificationType())) {
            return null;
        }
        NotificationTypeEnum notificationType = notificationConfig.getNotificationType();
        if (notificationType == NotificationTypeEnum.PLUGIN) {
            return PluginService.getNotificationPlugin(notificationConfig.getPluginName());
        }
        Class<? extends BaseNotification> aClass = NOTIFICATION_MAP.get(notificationType);
        if (Objects.isNull(aClass)) {
            return null;
        }
        return ReflectUtil.newInstance(aClass);
    }

    /**
     * 发送通知
     *
     * @param config                 设置
     * @param ani                    订阅
     * @param text                   通知内容
     * @param notificationStatusEnum 通知状态
     */
    public static void send(Config config, Ani ani, String text, NotificationStatusEnum notificationStatusEnum) {
        Boolean isMessage = ani.getMessage();

        if (!isMessage) {
            // 未开启此订阅通知
            return;
        }

        List<NotificationConfig> notificationConfigList = config.getNotificationConfigList();
        notificationConfigList = notificationConfigList
                .stream()
                .sorted(Comparator.comparingLong(NotificationConfig::getSort))
                .toList();

        for (NotificationConfig notificationConfig : notificationConfigList) {
            boolean enable = notificationConfig.getEnable();
            int retry = notificationConfig.getRetry();
            NotificationTypeEnum notificationType = notificationConfig.getNotificationType();
            List<NotificationStatusEnum> statusList = notificationConfig.getStatusList();

            // 通知状态可能被删除
            statusList = statusList.stream().filter(Objects::nonNull).toList();

            if (!enable) {
                // 未开启
                continue;
            }

            if (!statusList.contains(notificationStatusEnum)) {
                // 未启用 通知状态
                continue;
            }

            if (Objects.isNull(notificationType)) {
                // 通知类型可能已经被删除
                continue;
            }

            BaseNotification baseNotification = resolveNotification(notificationConfig);
            if (Objects.isNull(baseNotification)) {
                continue;
            }
            String notificationClassName = baseNotification.getClass().getName();
            EXECUTOR_SERVICE.execute(() -> {
                int currentRetry = 0;
                do {
                    if (currentRetry > 0) {
                        log.warn("通知失败 正在重试 第{}次 {}", currentRetry, notificationClassName);
                    }
                    try {
                        baseNotification.send(notificationConfig, ani, text, notificationStatusEnum);
                        return;
                    } catch (Exception e) {
                        log.error(e.getMessage(), e);
                    }
                    currentRetry += 1;
                    ThreadUtil.sleep(1000);
                } while (currentRetry < retry);
            });
        }
    }
}
