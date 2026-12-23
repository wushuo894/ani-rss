package ani.rss.util.other;

import ani.rss.commons.ExceptionUtils;
import ani.rss.commons.GsonStatic;
import ani.rss.entity.plugin.CustomPluginSource;
import ani.rss.entity.plugin.PluginSource;
import ani.rss.entity.plugin.PluginSources;
import ani.rss.util.basic.HttpReq;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.URLUtil;
import cn.hutool.http.HttpUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

/**
 * 第三方插件源校验、组装与并发拉取工具
 */
@Slf4j
public class PluginSourceUtil {

    public static final String OFFICIAL_SOURCE_NAME = "官方源";
    private static final int SOURCE_TIMEOUT_MS = 8000;

    /**
     * 校验是否为合法的 http / https 绝对 URL
     */
    public static boolean isHttpUrl(String url) {
        String trimmed = StrUtil.trimToEmpty(url);
        if (!HttpUtil.isHttp(trimmed) && !HttpUtil.isHttps(trimmed)) {
            return false;
        }
        try {
            return StrUtil.isNotBlank(URLUtil.url(trimmed).getHost());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 组装返回给前端的插件源配置（内置官方源 + 第三方插件源列表）
     */
    public static PluginSources buildPluginSources(String officialUrl, List<CustomPluginSource> customSources) {
        CustomPluginSource official = new CustomPluginSource()
                .setName(OFFICIAL_SOURCE_NAME)
                .setUrl(officialUrl)
                .setEnabled(true);
        return new PluginSources()
                .setOfficial(official)
                .setCustom(customSources);
    }

    /**
     * 校验并规范化第三方插件源列表（校验名称与 URL、去重、避免与官方源重复）
     */
    public static List<CustomPluginSource> normalizeSources(List<CustomPluginSource> sources, String officialUrl) {
        if (CollUtil.isEmpty(sources)) {
            return new ArrayList<>();
        }

        String normalizedOfficial = StrUtil.trimToEmpty(officialUrl);
        List<CustomPluginSource> normalized = sources.stream()
                .filter(Objects::nonNull)
                .map(item -> {
                    String name = StrUtil.subPre(StrUtil.trim(item.getName()), 32);
                    String url = StrUtil.trim(item.getUrl());
                    Assert.notBlank(name, "插件源名称不能为空");
                    Assert.isTrue(isHttpUrl(url), "插件源地址必须为合法的 http/https 绝对地址: {}", url);
                    Assert.isFalse(url.equalsIgnoreCase(normalizedOfficial), "第三方插件源不能与官方源地址重复: {}", url);
                    return new CustomPluginSource()
                            .setName(name)
                            .setUrl(url)
                            .setEnabled(BooleanUtil.isTrue(item.getEnabled()));
                })
                .toList();

        List<CustomPluginSource> distinct = CollUtil.distinct(
                normalized,
                item -> item.getUrl().toLowerCase(Locale.ROOT),
                false
        );
        Assert.isTrue(distinct.size() == normalized.size(), "存在重复的插件源地址");
        return distinct;
    }

    /**
     * 并发拉取所有启用的插件源（官方源置顶），并为每个插件标记来源信息；
     * 官方源失败直接抛出异常，第三方源失败仅记录错误日志并忽略。
     */
    public static List<PluginSource> fetchSources(String officialUrl, List<CustomPluginSource> customSources) {
        CustomPluginSource official = new CustomPluginSource()
                .setName(OFFICIAL_SOURCE_NAME)
                .setUrl(officialUrl)
                .setEnabled(true);

        List<CustomPluginSource> targets = Stream.concat(
                        Stream.of(official),
                        CollUtil.emptyIfNull(customSources).stream()
                                .filter(item -> BooleanUtil.isTrue(item.getEnabled()))
                )
                .toList();

        if (targets.size() == 1) {
            return List.of(fetchSingle(official, false));
        }

        List<PluginSource> results = new ArrayList<>(targets.size());
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<PluginSource>> futures = targets.stream()
                    .map(target -> executor.submit(() -> fetchSingle(target, target != official)))
                    .toList();

            for (int i = 0; i < futures.size(); i++) {
                CustomPluginSource target = targets.get(i);
                try {
                    results.add(futures.get(i).get());
                } catch (Exception e) {
                    Exception cause = e.getCause() instanceof Exception ex ? ex : e;
                    String msg = ExceptionUtils.getMessage(cause);
                    log.error("拉取插件源失败 [{}] {}: {}", target.getName(), target.getUrl(), msg);
                    if (target == official) {
                        throw new IllegalStateException("拉取插件源 [" + target.getName() + "] 失败: " + msg, cause);
                    }
                }
            }
        }
        return results;
    }

    private static PluginSource fetchSingle(CustomPluginSource target, boolean isThirdParty) {
        String name = target.getName();
        String url = target.getUrl();
        log.info("plugins-source [{}]: {}", name, url);

        PluginSource data = HttpReq.get(url)
                .timeout(SOURCE_TIMEOUT_MS)
                .thenFunction(res -> {
                    HttpReq.assertStatus(res);
                    return GsonStatic.fromJson(res.body(), PluginSource.class);
                });
        Assert.notNull(data, "插件源 [{}] 返回内容为空", name);

        CollUtil.emptyIfNull(data.getPlugins())
                .forEach(plugin -> plugin
                        .setSourceName(name)
                        .setThirdParty(isThirdParty));
        return data;
    }
}
