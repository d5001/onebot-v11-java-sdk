package cn.mcdcs.onebot.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.FriendRequestEvent;
import cn.mcdcs.onebot.event.GroupMessageEvent;
import cn.mcdcs.onebot.event.OneBotEvent;

/**
 * 反向 HTTP（HTTP POST）上报的端到端测试。
 *
 * <p>用 {@link HttpURLConnection} 冒充 OneBot 发事件，验证签名校验、
 * 快速操作回传、事件分发。</p>
 */
class HttpPostServerTest {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final String SECRET = "my-secret";

    private HttpPostServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    @DisplayName("事件被解析并分发，无快速操作时返回 204")
    void dispatchEventAndReturn204() throws Exception {
        EventBus eventBus = new EventBus();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<GroupMessageEvent> received = new AtomicReference<GroupMessageEvent>();
        eventBus.on(GroupMessageEvent.class, event -> {
            received.set(event);
            latch.countDown();
        });

        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .secret(SECRET)
                .eventBus(eventBus)
                .build();
        server.start();

        String body = "{\"time\":1,\"self_id\":10001000,\"post_type\":\"message\","
                + "\"message_type\":\"group\",\"group_id\":42,\"user_id\":7,"
                + "\"message\":\"你好\",\"raw_message\":\"你好\"}";
        Response response = post(server.getPort(), "/", body, SignatureVerifier.sign(SECRET, body.getBytes(UTF_8)));

        assertEquals(204, response.statusCode);
        assertTrue(latch.await(5, TimeUnit.SECONDS), "事件应当被分发");
        assertEquals(42L, received.get().getGroupId());
        assertEquals("你好", received.get().getPlainText());
        assertNotNull(received.get().getRaw());
    }

    @Test
    @DisplayName("返回快速操作时响应体为对应 JSON")
    void returnQuickOperation() throws Exception {
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .eventBus(new EventBus())
                .quickOperationHandler(new QuickOperationHandler() {
                    @Override
                    public QuickOperation handle(OneBotEvent event) {
                        if (!(event instanceof GroupMessageEvent)) {
                            return QuickOperation.none();
                        }
                        GroupMessageEvent message = (GroupMessageEvent) event;
                        if ("脏话".equals(message.getPlainText())) {
                            return QuickOperation.create()
                                    .reply("请不要说脏话")
                                    .atSender(true)
                                    .delete(true);
                        }
                        return QuickOperation.none();
                    }
                })
                .build();
        server.start();

        String body = "{\"post_type\":\"message\",\"message_type\":\"group\","
                + "\"group_id\":1,\"user_id\":2,\"message\":\"脏话\"}";
        Response response = post(server.getPort(), "/", body, null);

        assertEquals(200, response.statusCode);
        assertTrue(response.body.contains("\"reply\":\"请不要说脏话\""), response.body);
        assertTrue(response.body.contains("\"at_sender\":true"), response.body);
        assertTrue(response.body.contains("\"delete\":true"), response.body);
    }

    @Test
    @DisplayName("加好友请求可以返回 approve 快速操作")
    void approveFriendRequest() throws Exception {
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .eventBus(new EventBus())
                .quickOperationHandler(new QuickOperationHandler() {
                    @Override
                    public QuickOperation handle(OneBotEvent event) {
                        if (event instanceof FriendRequestEvent
                                && "求加".equals(((FriendRequestEvent) event).getComment())) {
                            return QuickOperation.create().approve(true).remark("好友");
                        }
                        return null;
                    }
                })
                .build();
        server.start();

        String body = "{\"post_type\":\"request\",\"request_type\":\"friend\","
                + "\"user_id\":5,\"comment\":\"求加\",\"flag\":\"f\"}";
        Response response = post(server.getPort(), "/", body, null);

        assertEquals(200, response.statusCode);
        assertTrue(response.body.contains("\"approve\":true"), response.body);
        assertTrue(response.body.contains("\"remark\":\"好友\""), response.body);
    }

    @Test
    @DisplayName("签名错误返回 403")
    void rejectWrongSignature() throws Exception {
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .secret(SECRET)
                .eventBus(new EventBus())
                .build();
        server.start();

        Response response = post(server.getPort(), "/", "{\"post_type\":\"meta_event\"}",
                "sha1=deadbeef");
        assertEquals(403, response.statusCode);
    }

    @Test
    @DisplayName("缺少签名返回 403")
    void rejectMissingSignature() throws Exception {
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .secret(SECRET)
                .eventBus(new EventBus())
                .build();
        server.start();

        Response response = post(server.getPort(), "/", "{}", null);
        assertEquals(403, response.statusCode);
    }

    @Test
    @DisplayName("配置了 secret 但用正确签名时放行")
    void acceptCorrectSignature() throws Exception {
        final AtomicLong counter = new AtomicLong();
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .secret(SECRET)
                .eventBus(new EventBus())
                .build();
        server.start();

        String body = "{\"post_type\":\"meta_event\",\"meta_event_type\":\"heartbeat\","
                + "\"interval\":15000}";
        Response response = post(server.getPort(), "/", body,
                SignatureVerifier.sign(SECRET, body.getBytes(UTF_8)));
        assertEquals(204, response.statusCode);
        assertEquals(0L, counter.get());
    }

    @Test
    @DisplayName("非法 JSON 返回 400")
    void rejectBadJson() throws Exception {
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .eventBus(new EventBus())
                .build();
        server.start();

        Response response = post(server.getPort(), "/", "not json", null);
        assertEquals(400, response.statusCode);
    }

    @Test
    @DisplayName("GET 请求返回 405")
    void rejectGet() throws Exception {
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .eventBus(new EventBus())
                .build();
        server.start();

        HttpURLConnection connection = (HttpURLConnection) new URL(
                "http://127.0.0.1:" + server.getPort() + "/").openConnection();
        connection.setRequestMethod("GET");
        assertEquals(405, connection.getResponseCode());
        connection.disconnect();
    }

    @Test
    @DisplayName("自定义上报路径生效")
    void customPath() throws Exception {
        server = HttpPostServer.builder()
                .host("127.0.0.1").port(0)
                .path("/onebot/event")
                .eventBus(new EventBus())
                .build();
        server.start();

        Response response = post(server.getPort(), "/onebot/event",
                "{\"post_type\":\"meta_event\",\"meta_event_type\":\"lifecycle\"}", null);
        assertEquals(204, response.statusCode);
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    private static Response post(int port, String path, String body, String signature)
            throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(
                "http://127.0.0.1:" + port + path).openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        if (signature != null) {
            connection.setRequestProperty("X-Signature", signature);
        }
        byte[] bytes = body.getBytes(UTF_8);
        connection.setFixedLengthStreamingMode(bytes.length);
        OutputStream output = connection.getOutputStream();
        output.write(bytes);
        output.close();

        int statusCode = connection.getResponseCode();
        InputStream input = statusCode >= 400
                ? connection.getErrorStream()
                : connection.getInputStream();
        String text = input == null ? "" : readFully(input);
        connection.disconnect();
        return new Response(statusCode, text);
    }

    private static String readFully(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        while ((read = input.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        input.close();
        return new String(buffer.toByteArray(), UTF_8);
    }

    private static final class Response {

        private final int statusCode;
        private final String body;

        Response(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }
}
