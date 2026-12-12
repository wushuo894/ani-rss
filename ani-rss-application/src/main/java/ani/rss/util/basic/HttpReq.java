package ani.rss.util.basic;

import ani.rss.cache.CacheUtils;
import ani.rss.commons.GsonStatic;
import ani.rss.commons.MavenUtils;
import ani.rss.entity.Config;
import ani.rss.entity.web.Header;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.text.StrFormatter;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.URLUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.http.HttpConnection;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.cookie.GlobalCookieManager;
import lombok.extern.slf4j.Slf4j;

import java.net.*;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Slf4j
public class HttpReq {


    public static final CookieManager COOKIE_MANAGER;

    static {
        COOKIE_MANAGER = new CookieManager();
        COOKIE_MANAGER.setCookiePolicy(CookiePolicy.ACCEPT_ALL);

        Authenticator.setDefault(
                new Authenticator() {
                    @Override
                    public PasswordAuthentication getPasswordAuthentication() {
                        RequestorType requestorType = getRequestorType();
                        if (requestorType == RequestorType.SERVER) {
                            return null;
                        }
                        Config config = ConfigUtil.CONFIG;
                        String proxyUsername = config.getProxyUsername();
                        String proxyPassword = config.getProxyPassword();

                        if (StrUtil.isAllNotBlank(proxyUsername, proxyPassword)) {
                            return new PasswordAuthentication(proxyUsername, proxyPassword.toCharArray());
                        }
                        return null;
                    }
                }
        );
    }

    private static void config(HttpRequest req) {
        GlobalCookieManager.setCookieManager(COOKIE_MANAGER);

        req.timeout(1000 * 20)
                .setFollowRedirects(true);

        String ua = "ani-rss/{} (https://github.com/wushuo894/ani-rss)";
        ua = StrUtil.format(ua, MavenUtils.getVersion());

        req.header(Header.USER_AGENT, ua);
    }

    public static HttpRequest post(String url) {
        HttpRequest req = HttpRequestPlus.post(url);
        config(req);
        setProxy(req);
        return req;
    }

    public static HttpRequest post(String url, Object body) {
        if (body instanceof String) {
            return post(url).body((String) body);
        }
        return post(url).body(GsonStatic.toJson(body));
    }

    public static HttpRequest get(String url) {
        HttpRequest req = HttpRequestPlus.get(url);
        config(req);
        setProxy(req);
        return req;
    }

    public static HttpRequest put(String url) {
        HttpRequest req = HttpRequestPlus.put(url);
        config(req);
        setProxy(req);
        return req;
    }

    public static HttpRequest delete(String url) {
        HttpRequest req = HttpRequestPlus.delete(url);
        config(req);
        setProxy(req);
        return req;
    }

    /**
     * 设置代理
     *
     * @param req HttpRequest
     */
    public static void setProxy(HttpRequest req) {
        setProxy(req, ConfigUtil.CONFIG);
    }

    /**
     * 设置代理
     *
     * @param req    HttpRequest
     * @param config 设置
     */
    public static void setProxy(HttpRequest req, Config config) {
        String url = req.getUrl();
        boolean proxy = config.getProxy();
        if (!proxy) {
            req.setProxy(Proxy.NO_PROXY);
            log.debug("代理未开启 {}", url);
            return;
        }

        if (!isProxy(url, config)) {
            // 不进行代理，显式清除可能已设置的旧代理（例如 testProxy 场景）
            req.setProxy(Proxy.NO_PROXY);
            return;
        }

        String proxyHost = config.getProxyHost();
        Integer proxyPort = config.getProxyPort();
        Proxy.Type proxyType = config.getProxyType();
        if (StrUtil.isBlank(proxyHost) || Objects.isNull(proxyPort)) {
            req.setProxy(Proxy.NO_PROXY);
            log.debug("代理参数不全 {}", url);
            return;
        }
        try {
            req.setProxy(new Proxy(proxyType,
                    new InetSocketAddress(proxyHost, proxyPort)));
            log.debug("使用代理 {} ({})", url, proxyType);
        } catch (Exception e) {
            log.error("设置代理出现问题 {}", url);
            log.error(e.getMessage(), e);
        }
    }

    public static String getUrl(HttpResponse response) {
        URL url = ((HttpConnection) ReflectUtil.getFieldValue(response, "httpConnection")).getUrl();
        return url.toString();
    }

    public static void assertStatus(HttpResponse response) {
        boolean ok = response.isOk();
        int status = response.getStatus();
        String url = getUrl(response);
        Assert.isTrue(ok, "url: {}, status: {}", url, status);
    }

    public static void assertXml(HttpResponse response) {
        String url = getUrl(response);
        String contentType = response.header(Header.CONTENT_TYPE);
        Assert.notBlank(contentType, "ContentType 为空, {}", url);

        boolean isXML = contentType.startsWith("application/xml") ||
                contentType.startsWith("application/rss+xml") ||
                contentType.startsWith("text/xml");

        Assert.isTrue(isXML, "非 XML 链接, {} {}", url, contentType);
    }

    /**
     * 判断指定链接是否命中配置中的代理域名列表
     *
     * @param url    链接
     * @param config 代理配置
     * @return 是否使用代理
     */
    public static Boolean isProxy(String url, Config config) {
        String host = URLUtil.url(url).getHost();
        if (StrUtil.isBlank(host)) {
            return false;
        }

        String proxyList = StrUtil.blankToDefault(config.getProxyList(), "");
        if (StrUtil.isBlank(proxyList)) {
            return false;
        }

        String key = StrFormatter.format("proxyList:{}", SecureUtil.md5(proxyList));

        List<String> split = CacheUtils.get(key);

        if (Objects.isNull(split)) {
            split = StrUtil.split(proxyList, "\n", true, true);
            CacheUtils.put(key, split, TimeUnit.MINUTES.toMillis(10));
        }

        if (split.isEmpty()) {
            return false;
        }

        if (split.contains(host)) {
            return true;
        }

        for (String s : split) {
            if (host.endsWith("." + s)) {
                return true;
            }
        }
        return false;
    }

}
