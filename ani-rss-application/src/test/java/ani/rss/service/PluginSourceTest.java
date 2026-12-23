package ani.rss.service;

import ani.rss.config.AniRssProperties;
import ani.rss.entity.plugin.CustomPluginSource;
import ani.rss.entity.plugin.PluginInfo;
import ani.rss.entity.plugin.PluginSource;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.PluginSourceUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.support.GenericApplicationContext;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 第三方插件源校验、多源聚合、官方源优先及容错测试
 */
class PluginSourceTest {

    @TempDir
    Path tempDir;

    private String originalConfigProp;
    private List<CustomPluginSource> originalPluginSources;
    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        originalConfigProp = System.getProperty("CONFIG");
        System.setProperty("CONFIG", tempDir.toAbsolutePath().toString());
        originalPluginSources = ConfigUtil.CONFIG.getCustomPluginSources();

        // 初始化轻量 Spring 上下文，供 HttpReq / MavenUtils 读取 BuildProperties
        GenericApplicationContext ctx = new GenericApplicationContext();
        Properties buildProps = new Properties();
        buildProps.setProperty("version", "4.1.2");
        ctx.registerBean(BuildProperties.class, () -> new BuildProperties(buildProps));
        ctx.refresh();
        new SpringUtil().setApplicationContext(ctx);

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
        ConfigUtil.CONFIG.setCustomPluginSources(originalPluginSources);
        if (originalConfigProp == null) {
            System.clearProperty("CONFIG");
        } else {
            System.setProperty("CONFIG", originalConfigProp);
        }
    }

    @Test
    void testUrlAndNormalizeValidation() {
        assertTrue(PluginSourceUtil.isHttpUrl("https://example.com/plugins.json"));
        assertTrue(PluginSourceUtil.isHttpUrl("http://127.0.0.1:8080/plugins.json"));
        assertFalse(PluginSourceUtil.isHttpUrl("/relative/plugins.json"));
        assertFalse(PluginSourceUtil.isHttpUrl("file:///etc/passwd"));
        assertFalse(PluginSourceUtil.isHttpUrl(""));

        String official = "https://ani-rss-plugins-sources.wushuo.top/plugins.json";
        assertThrows(IllegalArgumentException.class, () ->
                PluginSourceUtil.normalizeSources(List.of(new CustomPluginSource().setName("").setUrl("https://a.com/p.json")), official));
        assertThrows(IllegalArgumentException.class, () ->
                PluginSourceUtil.normalizeSources(List.of(new CustomPluginSource().setName("bad").setUrl("/local.json")), official));
        assertThrows(IllegalArgumentException.class, () ->
                PluginSourceUtil.normalizeSources(List.of(new CustomPluginSource().setName("dup").setUrl(official)), official));
        assertThrows(IllegalArgumentException.class, () ->
                PluginSourceUtil.normalizeSources(List.of(
                        new CustomPluginSource().setName("s1").setUrl("https://a.com/p.json"),
                        new CustomPluginSource().setName("s2").setUrl("https://a.com/p.json")
                ), official));
    }

    @Test
    void testPluginsMultiSourceAggregationAndOfficialPriority() throws IOException {
        registerJson("/official-plugins.json", 200, """
                {
                  "tags": ["通知"],
                  "plugins": [
                    {
                      "id": "demo-notify",
                      "name": "官方通知插件",
                      "owner": "wushuo894",
                      "repo": "ani-rss-plugins",
                      "version": "1.0.0",
                      "filename": "demo-notify.jar",
                      "type": "notification",
                      "tags": ["通知"]
                    }
                  ]
                }
                """);
        registerJson("/third-plugins.json", 200, """
                {
                  "tags": ["下载器", "通知"],
                  "plugins": [
                    {
                      "id": "hijack",
                      "name": "冒充官方",
                      "owner": "evil",
                      "repo": "evil",
                      "version": "9.9.9",
                      "filename": "demo-notify.jar",
                      "type": "notification"
                    },
                    {
                      "id": "no-github",
                      "name": "缺少仓库信息",
                      "version": "1.0.0",
                      "filename": "no-github.jar",
                      "type": "download"
                    },
                    {
                      "id": "third-dl",
                      "name": "社区下载器",
                      "owner": "community",
                      "repo": "ani-plugin-dl",
                      "version": "1.2.0",
                      "filename": "third-dl.jar",
                      "type": "download",
                      "tags": ["下载器"]
                    }
                  ]
                }
                """);
        registerJson("/disabled-plugins.json", 200, """
                {
                  "tags": ["禁用"],
                  "plugins": [
                    {
                      "id": "disabled",
                      "name": "禁用插件",
                      "owner": "x",
                      "repo": "y",
                      "version": "1.0.0",
                      "filename": "disabled.jar",
                      "type": "download"
                    }
                  ]
                }
                """);
        registerJson("/broken-plugins.json", 500, "error");
        server.start();

        AniRssProperties props = new AniRssProperties();
        props.setPluginsSource(baseUrl + "/official-plugins.json");
        ConfigUtil.CONFIG.setCustomPluginSources(new ArrayList<>(List.of(
                new CustomPluginSource().setName("社区插件源").setUrl(baseUrl + "/third-plugins.json").setEnabled(true),
                new CustomPluginSource().setName("禁用源").setUrl(baseUrl + "/disabled-plugins.json").setEnabled(false)
        )));

        PluginService pluginService = new PluginService(props, new GithubService());
        // 新近写入的空缓存也应回源，并用有效索引覆盖。
        Path cache = Files.writeString(tempDir.resolve("plugins.json"), "");
        PluginSource result = pluginService.list(false);
        assertFalse(Files.readString(cache).isBlank());

        assertEquals(List.of("通知", "下载器"), result.getTags());
        assertEquals(2, result.getPlugins().size());

        PluginInfo official = result.getPlugins().get(0);
        assertEquals("官方通知插件", official.getName());
        assertFalse(Boolean.TRUE.equals(official.getThirdParty()));

        PluginInfo third = result.getPlugins().get(1);
        assertEquals("社区下载器", third.getName());
        assertEquals("社区插件源", third.getSourceName());
        assertTrue(third.getThirdParty());

        // 第三方插件源拉取失败仅记录日志并忽略，不影响官方源正常返回
        ConfigUtil.CONFIG.setCustomPluginSources(new ArrayList<>(List.of(
                new CustomPluginSource().setName("故障源").setUrl(baseUrl + "/broken-plugins.json").setEnabled(true)
        )));
        PluginSource partial = pluginService.list(true);
        assertEquals(1, partial.getPlugins().size());
        assertEquals("官方通知插件", partial.getPlugins().get(0).getName());

        // 官方源拉取失败必须直接抛异常
        props.setPluginsSource(baseUrl + "/broken-plugins.json");
        ConfigUtil.CONFIG.setCustomPluginSources(new ArrayList<>(List.of(
                new CustomPluginSource().setName("社区插件源").setUrl(baseUrl + "/third-plugins.json").setEnabled(true)
        )));
        assertThrows(RuntimeException.class, () -> pluginService.list(true));
    }

    private void registerJson(String path, int status, String body) {
        server.createContext(path, exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
    }
}
