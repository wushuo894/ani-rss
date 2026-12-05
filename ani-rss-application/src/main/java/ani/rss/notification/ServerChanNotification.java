package ani.rss.notification;

import ani.rss.commons.GsonStatic;
import ani.rss.entity.Ani;
import ani.rss.entity.NotificationConfig;
import ani.rss.enums.NotificationStatusEnum;
import ani.rss.enums.ServerChanTypeEnum;
import ani.rss.util.basic.HttpReq;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ServerChan
 */
@Slf4j
public class ServerChanNotification implements BaseNotification {
    private static final Pattern SCX_PATTERN = Pattern.compile("^scx-([1-9][0-9]{0,19})-(.+)$");
    private static final Pattern SCTP_PATTERN = Pattern.compile("^sctp(\\d+)t");

    /**
     * 测试
     *
     * @param notificationConfig     通知配置
     * @param ani                    订阅
     * @param text                   通知内容
     * @param notificationStatusEnum 通知状态
     */
    @Override
    public void test(NotificationConfig notificationConfig, Ani ani, String text, NotificationStatusEnum notificationStatusEnum) {
        send(notificationConfig, ani, text, notificationStatusEnum);
    }

    private static final String MARKDOWN_STRING = "# <message>\n\n![<image>](<image>)";

    /**
     * 根据 sendKey 自动解析 ServerChan 推送地址（兼容 ServerChan Max / ServerChan³ / Turbo）
     *
     * @param sendKey ServerChan sendKey
     * @return 推送接口 URL
     */
    public static String resolveSendKeyUrl(String sendKey) {
        String trimmedKey = StrUtil.trim(sendKey);
        if (StrUtil.isBlank(trimmedKey)) {
            throw new IllegalArgumentException("sendKey 不能为空");
        }
        if (trimmedKey.startsWith("scx-")) {
            Matcher matcher = SCX_PATTERN.matcher(trimmedKey);
            if (!matcher.matches()) {
                throw new IllegalArgumentException("ServerChan Max sendKey 格式无效，应为 scx-<uid>-<secret>");
            }
            String uid = matcher.group(1);
            return StrFormatter.format("https://{}.max.ft07.com/{}.send", uid, trimmedKey);
        }
        if (trimmedKey.startsWith("sctp")) {
            Matcher matcher = SCTP_PATTERN.matcher(trimmedKey);
            if (!matcher.find()) {
                throw new IllegalArgumentException("ServerChan3 sendKey 格式无效，应为 sctp<uid>t<secret>");
            }
            String uid = matcher.group(1);
            return StrFormatter.format("https://{}.push.ft07.com/send/{}.send", uid, trimmedKey);
        }
        return ServerChanTypeEnum.SERVER_CHAN.getUrl().replace("<sendKey>", trimmedKey);
    }

    /**
     * 按配置类型解析 ServerChan 推送地址
     *
     * @param type    ServerChan 类型
     * @param sendKey ServerChan sendKey
     * @param apiUrl  ServerChan3 自定义 apiUrl
     * @return 推送接口 URL
     */
    public static String resolveUrl(ServerChanTypeEnum type, String sendKey, String apiUrl) {
        ServerChanTypeEnum resolvedType = Objects.requireNonNullElse(type, ServerChanTypeEnum.SERVER_CHAN);
        if (resolvedType == ServerChanTypeEnum.SERVER_CHAN_3) {
            String trimmedApiUrl = StrUtil.trim(apiUrl);
            if (StrUtil.isBlank(trimmedApiUrl)) {
                throw new IllegalArgumentException("apiUrl 不能为空");
            }
            return trimmedApiUrl;
        }
        if (resolvedType == ServerChanTypeEnum.SERVER_CHAN_MAX) {
            String trimmedKey = StrUtil.trim(sendKey);
            if (StrUtil.isBlank(trimmedKey)) {
                throw new IllegalArgumentException("sendKey 不能为空");
            }
            if (!trimmedKey.startsWith("scx-")) {
                throw new IllegalArgumentException("ServerChan Max sendKey 必须以 scx- 开头，格式为 scx-<uid>-<secret>");
            }
            return resolveSendKeyUrl(trimmedKey);
        }
        return resolveSendKeyUrl(sendKey);
    }

    /**
     * 发送通知
     *
     * @param notificationConfig     通知配置
     * @param ani                    订阅
     * @param text                   通知内容
     * @param notificationStatusEnum 通知状态
     * @return 是否成功
     */
    @Override
    public Boolean send(NotificationConfig notificationConfig, Ani ani, String text, NotificationStatusEnum notificationStatusEnum) {
        ServerChanTypeEnum type = Objects.requireNonNullElse(notificationConfig.getServerChanType(), ServerChanTypeEnum.SERVER_CHAN);
        String sendKey = StrUtil.trim(notificationConfig.getServerChanSendKey());
        String apiUrl = StrUtil.trim(notificationConfig.getServerChan3ApiUrl());
        boolean serverChanTitleAction = Boolean.TRUE.equals(notificationConfig.getServerChanTitleAction());

        Boolean flag = checkParam(type, sendKey, apiUrl);
        if (!flag) {
            return false;
        }

        String serverChanUrl = resolveUrl(type, sendKey, apiUrl);

        String image = StrUtil.blankToDefault(ani.getImage(), "");

        String title = truncateMessage(ani.getTitle(), serverChanTitleAction ? 10 : 15);
        if (serverChanTitleAction) {
            String action = notificationStatusEnum.getAction();
            title = StrFormatter.format("{}#{}", action, ani.getTitle());
        }

        String notificationTemplate = replaceNotificationTemplate(ani, notificationConfig, text, notificationStatusEnum);
        notificationTemplate = notificationTemplate.replace("\n", "\n\n");

        String desp = MARKDOWN_STRING
                .replace("<message>", notificationTemplate)
                .replace("<image>", image);

        boolean includeTags = type == ServerChanTypeEnum.SERVER_CHAN_3
                || type == ServerChanTypeEnum.SERVER_CHAN_MAX
                || StrUtil.startWith(sendKey, "scx-")
                || StrUtil.startWith(sendKey, "sctp");

        String body;
        if (includeTags) {
            body = GsonStatic.toJson(Map.of(
                    "title", title,
                    "tags", "ani-rss",
                    "desp", desp
            ));
        } else {
            body = GsonStatic.toJson(Map.of(
                    "title", title,
                    "desp", desp
            ));
        }

        return postNotification(serverChanUrl, body);
    }

    protected Boolean postNotification(String url, String body) {
        return HttpReq.post(url, body)
                .thenFunction(HttpResponse::isOk);
    }

    private static Boolean checkParam(ServerChanTypeEnum type, String sendKey, String apiUrl) {
        if (type == ServerChanTypeEnum.SERVER_CHAN || type == ServerChanTypeEnum.SERVER_CHAN_MAX) {
            if (StrUtil.isBlank(sendKey)) {
                log.warn("sendKey 不能为空");
                return false;
            }
        }
        if (type == ServerChanTypeEnum.SERVER_CHAN_3) {
            if (StrUtil.isBlank(apiUrl)) {
                log.warn("apiUrl 不能为空");
                return false;
            }
        }
        return true;
    }

    private String truncateMessage(String message, int maxLength) {
        if (StrUtil.isBlank(message)) {
            return "";
        }
        if (message.length() > maxLength) {
            return message.substring(0, maxLength - 3) + "...";
        }
        return message;
    }
}
