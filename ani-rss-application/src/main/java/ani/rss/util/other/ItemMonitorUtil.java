package ani.rss.util.other;

import ani.rss.cache.CacheUtils;
import ani.rss.entity.Ani;
import ani.rss.entity.Config;
import ani.rss.entity.Item;
import ani.rss.enums.NotificationStatusEnum;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.ArrayUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * 订阅进度统计、缺集检测与摸鱼提醒工具。
 */
@Slf4j
public final class ItemMonitorUtil {

    private ItemMonitorUtil() {
    }

    /**
     * 计算当前资源列表中缺失的整数集数。
     */
    public static List<Integer> omitList(Ani ani, List<Item> items) {
        ArrayList<Integer> list = new ArrayList<>();
        Config config = ConfigUtil.snapshot();
        if (!Boolean.TRUE.equals(config.getOmit())) {
            return list;
        }
        if (items.isEmpty() || !Boolean.TRUE.equals(ani.getOmit()) || Boolean.TRUE.equals(ani.getOva())) {
            return list;
        }

        int[] array = items.stream().mapToInt(o -> o.getEpisode().intValue()).distinct().toArray();
        int max = ArrayUtil.max(array);
        int min = ArrayUtil.min(array);
        if (max == min) {
            return list;
        }

        for (int ep = min; ep <= max; ep++) {
            if (ArrayUtil.contains(array, ep)) {
                continue;
            }
            if (50 < list.size()) {
                // 防止缺集列表过大
                return list;
            }
            list.add(ep);
        }
        return list;
    }

    /**
     * 检测缺集并按天去重发送通知。
     */
    public static void omit(Ani ani, List<Item> items) {
        List<Integer> list = omitList(ani, items);
        if (list.isEmpty() || list.size() > 10) {
            // 缺少集数大于 10 个时可能是误判，不进行通知
            return;
        }

        Integer season = ani.getSeason();
        String title = ani.getTitle();
        String id = ani.getId();
        ArrayList<String> sList = new ArrayList<>();

        for (Integer ep : list) {
            String s = StrFormatter.format("缺少集数 {} S{}E{}", title, String.format("%02d", season), String.format("%02d", ep));
            String key = StrFormatter.format("omit:{}:ep-{}", id, ep);
            if (CacheUtils.containsKey(key)) {
                continue;
            }
            log.info(s);
            CacheUtils.put(key, s, TimeUnit.DAYS.toMillis(1));
            sList.add(s);
        }

        if (sList.isEmpty()) {
            return;
        }

        NotificationUtil.send(ConfigUtil.snapshot(), ani, CollUtil.join(sList, "\n"), NotificationStatusEnum.OMIT);
    }

    /**
     * 计算当前订阅已更新的正篇集数（过滤 x.5 集，兼容共存与仅下最新模式）。
     */
    public static int currentEpisodeNumber(Ani ani, List<Item> items) {
        Config config = ConfigUtil.snapshot();
        if (Boolean.TRUE.equals(config.getStandbyRss()) && Boolean.TRUE.equals(config.getCoexist())) {
            // 开启多字幕组共存模式则只计算主 RSS 集数
            items = items.stream()
                    .filter(Item::getMaster)
                    .toList();
        }

        items = items.stream()
                .filter(it -> it.getEpisode() == it.getEpisode().intValue())
                .toList();

        if (items.isEmpty()) {
            return 0;
        }

        if (Boolean.TRUE.equals(ani.getDownloadNew())) {
            return items.stream()
                    .mapToInt(item -> item.getEpisode().intValue())
                    .max()
                    .orElse(0);
        }
        return items.size();
    }

    /**
     * 摸鱼检测：超过指定天数未更新且未完结时按天去重发送通知。
     */
    public static void procrastinating(Ani ani, List<Item> items) {
        Config config = ConfigUtil.snapshot();
        Integer procrastinatingDay = config.getProcrastinatingDay();
        if (!Boolean.TRUE.equals(config.getProcrastinating()) || !Boolean.TRUE.equals(ani.getProcrastinating())) {
            return;
        }

        if (Boolean.TRUE.equals(config.getProcrastinatingMasterOnly())) {
            items = items.stream()
                    .filter(Item::getMaster)
                    .toList();
        }

        int totalEpisodeNumber = ani.getTotalEpisodeNumber();
        int currentEpisodeNumber = currentEpisodeNumber(ani, items);
        if (totalEpisodeNumber > 0 && currentEpisodeNumber >= totalEpisodeNumber) {
            // 已完结不再检测摸鱼
            return;
        }

        items.stream()
                .map(Item::getPubDate)
                .filter(Objects::nonNull)
                .mapToLong(Date::getTime)
                .max()
                .ifPresent(t -> {
                    DateTime date = DateUtil.date(t);
                    DateTime now = DateTime.now();
                    if (now.getTime() <= t) {
                        return;
                    }
                    long day = DateUtil.between(date, now, DateUnit.DAY);
                    if (procrastinatingDay > day) {
                        return;
                    }

                    String id = ani.getId();
                    String title = ani.getTitle();
                    String text = StrFormatter.format("检测到{}, 已摸鱼{}天", title, day);
                    String key = StrFormatter.format("procrastinating:{}", id);
                    if (CacheUtils.containsKey(key)) {
                        return;
                    }

                    CacheUtils.put(key, text, TimeUnit.DAYS.toMillis(1));
                    NotificationUtil.send(config, ani, text, NotificationStatusEnum.PROCRASTINATING);
                });
    }
}
