package ani.rss.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ServerChanTypeEnum {
    SERVER_CHAN("serverChan", "server酱", "https://sctapi.ftqq.com/<sendKey>.send", "SCT"),
    SERVER_CHAN_3("serverChan3", "server酱³", "https://<uid>.push.ft07.com/send/<sendKey>.send", "sct"),
    SERVER_CHAN_MAX("serverChanMax", "server酱 Max", "https://<uid>.max.ft07.com/<sendKey>.send", "scx-");

    private final String type;
    private final String name;
    private final String url;
    private final String sendkeyPrefix;
}
