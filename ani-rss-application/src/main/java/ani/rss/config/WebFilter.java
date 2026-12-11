package ani.rss.config;

import ani.rss.auth.AuthUtil;
import ani.rss.controller.BaseController;
import ani.rss.entity.Config;
import ani.rss.entity.Global;
import ani.rss.entity.web.ResultCode;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.lang.PatternPool;
import cn.hutool.core.net.Ipv4Util;
import cn.hutool.core.util.StrUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.util.List;

import static ani.rss.controller.BaseController.setCacheControl;

@Component
public class WebFilter implements Filter {
    /**
     * 指定缓存的文件
     */
    private static final List<String> CACHE_EXT = List.of("css", "js", "jpg", "png", "svg", "ico");

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain filterChain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        Global.REQUEST.set(request);
        Global.RESPONSE.set(response);

        try {
            if (isPublicAccessForbidden()) {
                BaseController.writeHtml(ResultCode.HTTP_FORBIDDEN, "禁止公网访问");
                return;
            }

            String uri = request.getRequestURI();

            // 非 api
            if (!uri.startsWith("/api")) {
                String extName = FileUtil.extName(uri);

                if (StrUtil.isBlank(extName) && !uri.endsWith("/")) {
                    String htmlPath = uri + ".html";
                    request.getRequestDispatcher(htmlPath).forward(request, response);
                    return;
                }

                if (StrUtil.isNotBlank(extName) && CACHE_EXT.contains(extName)) {
                    setCacheControl(response, 86400);
                } else {
                    setCacheControl(response, 0);
                }
            }

            cors(response);
            filterChain.doFilter(req, res);
        } finally {
            Global.REQUEST.remove();
            Global.RESPONSE.remove();
        }
    }

    private boolean isPublicAccessForbidden() {
        if (!ConfigUtil.CONFIG.getInnerIP()) {
            return false;
        }
        return !isInnerIp(AuthUtil.getIp());
    }

    static boolean isInnerIp(String ip) {
        if (StrUtil.isBlank(ip)) {
            return false;
        }

        if (PatternPool.IPV4.matcher(ip).matches()) {
            return Ipv4Util.isInnerIP(ip);
        }

        // 兼容 IPv6 本机回环（::1）及链路本地/唯一本地私有地址（fe80::/10, fc00::/7）
        if (ip.contains(":")) {
            try {
                InetAddress address = InetAddress.getByName(ip);
                if (address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress()) {
                    return true;
                }
                byte[] bytes = address.getAddress();
                return bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
            } catch (Exception ignored) {
                return false;
            }
        }

        return false;
    }

    private void cors(HttpServletResponse response) {
        Config config = ConfigUtil.CONFIG;
        Boolean allowCors = config.getAllowCors();
        if (!allowCors) {
            return;
        }

        response.addHeader("Access-Control-Allow-Origin", "*");
        response.addHeader("Access-Control-Allow-Methods", "*");
        response.addHeader("Access-Control-Allow-Headers", "*");
        response.addHeader("Access-Control-Max-Age", "0");
    }
}
