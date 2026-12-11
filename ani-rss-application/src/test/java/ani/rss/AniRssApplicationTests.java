package ani.rss;

import ani.rss.entity.BgmInfo;
import ani.rss.util.other.BgmUtil;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.TemplateUtil;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AniRssApplicationTests {

    @Test
    void mailTest() {
        Parser parser = Parser.builder().build();
        Node document = parser.parse("""
                # 测试
                ## 测试
                ### 测试
                __测试__
                **测试内容**
                """);
        HtmlRenderer renderer = HtmlRenderer.builder().build();
        String render = renderer.render(document);

        Map<String, Object> map = Map.of(
                "render", render,
                "image", "https://lain.bgm.tv/pic/cover/l/99/17/292970_mxMxx.jpg",
                "mailImage", true
        );

        String html = TemplateUtil.render("mail.html", map);
        assertNotNull(html);
        assertTrue(html.contains("<h1>测试</h1>"));
        assertTrue(html.contains("292970_mxMxx.jpg"));
    }

    @Test
    @Disabled("依赖外部 Bangumi 网络接口，仅限本地手动联调")
    void bgmTest() {
        ConfigUtil.load();
        BgmInfo bgmInfo = BgmUtil.getBgmInfo("510710");
        assertNotNull(bgmInfo);
    }

}
