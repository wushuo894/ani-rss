package ani.rss.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
@Schema(description = "全局变量")
public class Global implements Serializable {
    public static List<String> ARGS = new ArrayList<>();

    public static final ThreadLocal<HttpServletRequest> REQUEST = new ThreadLocal<>();
    public static final ThreadLocal<HttpServletResponse> RESPONSE = new ThreadLocal<>();

    /**
     * 获取当前请求的 HttpServletRequest，优先读取 WebFilter 绑定的上下文，缺失时回退至 Spring RequestContextHolder。
     */
    public static HttpServletRequest getRequest() {
        HttpServletRequest request = REQUEST.get();
        if (request != null) {
            return request;
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }

    /**
     * 获取当前请求的 HttpServletResponse，优先读取 WebFilter 绑定的上下文，缺失时回退至 Spring RequestContextHolder。
     */
    public static HttpServletResponse getResponse() {
        HttpServletResponse response = RESPONSE.get();
        if (response != null) {
            return response;
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getResponse();
        }
        return null;
    }
}
