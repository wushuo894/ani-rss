package ani.rss.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebFilterTest {

    @Test
    void innerIpSupportsIpv4AndIpv6() {
        assertTrue(WebFilter.isInnerIp("127.0.0.1"));
        assertTrue(WebFilter.isInnerIp("192.168.1.10"));
        assertTrue(WebFilter.isInnerIp("10.0.0.5"));
        assertTrue(WebFilter.isInnerIp("::1"));
        assertTrue(WebFilter.isInnerIp("0:0:0:0:0:0:0:1"));
        assertTrue(WebFilter.isInnerIp("fe80::1"));
        assertTrue(WebFilter.isInnerIp("fd12:3456:789a::1"));

        assertFalse(WebFilter.isInnerIp("8.8.8.8"));
        assertFalse(WebFilter.isInnerIp("2001:4860:4860::8888"));
        assertFalse(WebFilter.isInnerIp(""));
        assertFalse(WebFilter.isInnerIp(null));
    }
}
