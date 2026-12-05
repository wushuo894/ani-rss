package ani.rss.notification;

import ani.rss.commons.GsonStatic;
import ani.rss.entity.Ani;
import ani.rss.entity.NotificationConfig;
import ani.rss.enums.NotificationStatusEnum;
import ani.rss.enums.ServerChanTypeEnum;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ServerChanNotificationTest {

    private static final String VALID_SCX_KEY = "scx-12345-AbCdEfGhIjKlMnOpQrStUvWx";
    private static final String VALID_SCTP_KEY = "sctp12345tAbCdEf";
    private static final String VALID_SCT_KEY = "SCT12345TAbCdEf";

    @Test
    void resolveSendKeyUrlRoutesServerChanMaxPreservingCaseAndTrimming() {
        String expected = "https://12345.max.ft07.com/" + VALID_SCX_KEY + ".send";
        assertEquals(expected, ServerChanNotification.resolveSendKeyUrl(VALID_SCX_KEY));
        assertEquals(expected, ServerChanNotification.resolveSendKeyUrl("  " + VALID_SCX_KEY + " \n\t "));

        String maxUidKey = "scx-99999999999999999999-XyZ-01";
        assertEquals(
                "https://99999999999999999999.max.ft07.com/" + maxUidKey + ".send",
                ServerChanNotification.resolveSendKeyUrl(maxUidKey)
        );
    }

    @Test
    void resolveSendKeyUrlRoutesServerChan3AndTurbo() {
        assertEquals(
                "https://12345.push.ft07.com/send/" + VALID_SCTP_KEY + ".send",
                ServerChanNotification.resolveSendKeyUrl(" " + VALID_SCTP_KEY + " ")
        );
        assertEquals(
                "https://sctapi.ftqq.com/" + VALID_SCT_KEY + ".send",
                ServerChanNotification.resolveSendKeyUrl(" " + VALID_SCT_KEY + " ")
        );
    }

    @Test
    void resolveSendKeyUrlRejectsInvalidScxKeysWithoutFallbackOrLeak() {
        List<String> invalidKeys = List.of(
                "scx-0-abc",
                "scx-abc-def",
                "scx-1-",
                "scx-1",
                "scx--abc",
                "scx-123456789012345678901-abc"
        );

        for (String invalidKey : invalidKeys) {
            IllegalArgumentException ex = assertThrows(
                    IllegalArgumentException.class,
                    () -> ServerChanNotification.resolveSendKeyUrl(invalidKey),
                    "Expected invalid scx key to throw: " + invalidKey
            );
            String msg = ex.getMessage();
            assertNotNull(msg);
            assertFalse(msg.contains(invalidKey), "Error message must not leak raw sendKey");
            assertFalse(msg.contains("sctapi.ftqq.com"), "Must not mention fallback URL");
        }
    }

    @Test
    void resolveSendKeyUrlRejectsInvalidSctpKeysWithoutFallbackOrLeak() {
        List<String> invalidKeys = List.of("sctpabc", "sctp12345", "sctp-123tAbc");
        for (String invalidKey : invalidKeys) {
            IllegalArgumentException ex = assertThrows(
                    IllegalArgumentException.class,
                    () -> ServerChanNotification.resolveSendKeyUrl(invalidKey)
            );
            String msg = ex.getMessage();
            assertNotNull(msg);
            assertFalse(msg.contains(invalidKey), "Error message must not leak raw sendKey");
            assertFalse(msg.contains("sctapi.ftqq.com"), "Must not mention fallback URL");
        }
    }

    @Test
    void resolveUrlHandlesAllServerChanTypes() {
        assertEquals("serverChanMax", ServerChanTypeEnum.SERVER_CHAN_MAX.getType());
        assertEquals("scx-", ServerChanTypeEnum.SERVER_CHAN_MAX.getSendkeyPrefix());

        assertEquals(
                "https://12345.max.ft07.com/" + VALID_SCX_KEY + ".send",
                ServerChanNotification.resolveUrl(ServerChanTypeEnum.SERVER_CHAN_MAX, VALID_SCX_KEY, "")
        );
        assertEquals(
                "https://12345.max.ft07.com/" + VALID_SCX_KEY + ".send",
                ServerChanNotification.resolveUrl(ServerChanTypeEnum.SERVER_CHAN, VALID_SCX_KEY, "")
        );
        assertEquals(
                "https://12345.push.ft07.com/send/" + VALID_SCTP_KEY + ".send",
                ServerChanNotification.resolveUrl(ServerChanTypeEnum.SERVER_CHAN, VALID_SCTP_KEY, "")
        );
        assertEquals(
                "https://sctapi.ftqq.com/" + VALID_SCT_KEY + ".send",
                ServerChanNotification.resolveUrl(ServerChanTypeEnum.SERVER_CHAN, VALID_SCT_KEY, "")
        );
        assertEquals(
                "https://12345.push.ft07.com/send/" + VALID_SCTP_KEY + ".send",
                ServerChanNotification.resolveUrl(
                        ServerChanTypeEnum.SERVER_CHAN_3,
                        "",
                        " https://12345.push.ft07.com/send/" + VALID_SCTP_KEY + ".send "
                )
        );

        IllegalArgumentException nonScxEx = assertThrows(
                IllegalArgumentException.class,
                () -> ServerChanNotification.resolveUrl(ServerChanTypeEnum.SERVER_CHAN_MAX, VALID_SCT_KEY, "")
        );
        assertFalse(nonScxEx.getMessage().contains(VALID_SCT_KEY));

        String upperScx = "SCX-12345-AbCdEf";
        IllegalArgumentException upperEx = assertThrows(
                IllegalArgumentException.class,
                () -> ServerChanNotification.resolveUrl(ServerChanTypeEnum.SERVER_CHAN_MAX, upperScx, "")
        );
        assertFalse(upperEx.getMessage().contains(upperScx));
    }

    @Test
    void sendPostsExpectedUrlHeadersAndPayloadToMockHttpServer() throws IOException {
        AtomicInteger requestCount = new AtomicInteger();
        AtomicReference<String> receivedMethod = new AtomicReference<>();
        AtomicReference<String> receivedPath = new AtomicReference<>();
        AtomicReference<String> receivedContentType = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requestCount.incrementAndGet();
            receivedMethod.set(exchange.getRequestMethod());
            receivedPath.set(exchange.getRequestURI().getRawPath());
            receivedContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"code\":0,\"message\":\"\",\"data\":{}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();

        try {
            int port = server.getAddress().getPort();
            AtomicReference<String> capturedTargetUrl = new AtomicReference<>();

            ServerChanNotification notification = new ServerChanNotification() {
                @Override
                public String replaceNotificationTemplate(Ani ani, NotificationConfig notificationConfig, String text, NotificationStatusEnum notificationStatusEnum) {
                    return text;
                }

                @Override
                protected Boolean postNotification(String url, String body) {
                    capturedTargetUrl.set(url);
                    URI uri = URI.create(url);
                    String localUrl = "http://127.0.0.1:" + port + uri.getRawPath();
                    return super.postNotification(localUrl, body);
                }
            };

            Ani ani = new Ani()
                    .setTitle("TestAnime")
                    .setImage("https://example.com/cover.jpg");

            // 1. ServerChan Max via SERVER_CHAN_MAX
            NotificationConfig maxConfig = new NotificationConfig()
                    .setServerChanType(ServerChanTypeEnum.SERVER_CHAN_MAX)
                    .setServerChanSendKey("  " + VALID_SCX_KEY + "  ")
                    .setServerChanTitleAction(true);

            assertTrue(notification.send(maxConfig, ani, "Episode 01 downloaded", NotificationStatusEnum.DOWNLOAD_START));
            assertEquals("https://12345.max.ft07.com/" + VALID_SCX_KEY + ".send", capturedTargetUrl.get());
            assertEquals("POST", receivedMethod.get());
            assertEquals("/" + VALID_SCX_KEY + ".send", receivedPath.get());
            assertNotNull(receivedContentType.get());
            assertTrue(receivedContentType.get().toLowerCase().contains("application/json"));

            JsonObject maxPayload = GsonStatic.fromJson(receivedBody.get(), JsonObject.class);
            assertEquals("开始下载#TestAnime", maxPayload.get("title").getAsString());
            assertEquals("ani-rss", maxPayload.get("tags").getAsString());
            assertTrue(maxPayload.get("desp").getAsString().contains("Episode 01 downloaded"));

            // 2. ServerChan Max auto-routed via SERVER_CHAN
            NotificationConfig autoMaxConfig = new NotificationConfig()
                    .setServerChanType(ServerChanTypeEnum.SERVER_CHAN)
                    .setServerChanSendKey(VALID_SCX_KEY)
                    .setServerChanTitleAction(false);

            assertTrue(notification.send(autoMaxConfig, ani, "Auto Max", NotificationStatusEnum.DOWNLOAD_END));
            assertEquals("https://12345.max.ft07.com/" + VALID_SCX_KEY + ".send", capturedTargetUrl.get());
            assertEquals("/" + VALID_SCX_KEY + ".send", receivedPath.get());
            JsonObject autoMaxPayload = GsonStatic.fromJson(receivedBody.get(), JsonObject.class);
            assertEquals("TestAnime", autoMaxPayload.get("title").getAsString());
            assertEquals("ani-rss", autoMaxPayload.get("tags").getAsString());

            // 3. ServerChan3 auto-routed via SERVER_CHAN with sctp key
            NotificationConfig autoSc3Config = new NotificationConfig()
                    .setServerChanType(ServerChanTypeEnum.SERVER_CHAN)
                    .setServerChanSendKey(VALID_SCTP_KEY)
                    .setServerChanTitleAction(false);

            assertTrue(notification.send(autoSc3Config, ani, "Auto SC3", NotificationStatusEnum.DOWNLOAD_END));
            assertEquals("https://12345.push.ft07.com/send/" + VALID_SCTP_KEY + ".send", capturedTargetUrl.get());
            assertEquals("/send/" + VALID_SCTP_KEY + ".send", receivedPath.get());
            JsonObject sc3Payload = GsonStatic.fromJson(receivedBody.get(), JsonObject.class);
            assertEquals("ani-rss", sc3Payload.get("tags").getAsString());

            // 4. ServerChan Turbo via SERVER_CHAN with SCT key
            NotificationConfig turboConfig = new NotificationConfig()
                    .setServerChanType(ServerChanTypeEnum.SERVER_CHAN)
                    .setServerChanSendKey(VALID_SCT_KEY)
                    .setServerChanTitleAction(false);

            assertTrue(notification.send(turboConfig, ani, "Turbo msg", NotificationStatusEnum.DOWNLOAD_END));
            assertEquals("https://sctapi.ftqq.com/" + VALID_SCT_KEY + ".send", capturedTargetUrl.get());
            assertEquals("/" + VALID_SCT_KEY + ".send", receivedPath.get());
            JsonObject turboPayload = GsonStatic.fromJson(receivedBody.get(), JsonObject.class);
            assertEquals("TestAnime", turboPayload.get("title").getAsString());
            assertFalse(turboPayload.has("tags"));

            // 5. Invalid scx- key MUST throw and send ZERO HTTP requests
            int countBeforeInvalid = requestCount.get();
            for (String invalidKey : List.of("scx-0-abc", "scx-abc-def", "scx-1-", "scx-1")) {
                NotificationConfig invalidConfig = new NotificationConfig()
                        .setServerChanType(ServerChanTypeEnum.SERVER_CHAN)
                        .setServerChanSendKey(invalidKey)
                        .setServerChanTitleAction(false);

                IllegalArgumentException ex = assertThrows(
                        IllegalArgumentException.class,
                        () -> notification.send(invalidConfig, ani, "Should fail", NotificationStatusEnum.ERROR)
                );
                assertFalse(ex.getMessage().contains(invalidKey));
            }
            assertEquals(countBeforeInvalid, requestCount.get(), "Invalid scx- keys must never trigger HTTP requests");
        } finally {
            server.stop(0);
        }
    }
}
