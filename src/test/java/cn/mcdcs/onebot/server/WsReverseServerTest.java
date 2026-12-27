package cn.mcdcs.onebot.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.GroupMessageEvent;
import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.model.LoginInfo;

/**
 * 反向 WebSocket 的端到端测试：本库当服务端，假的 OneBot 当客户端连进来。
 *
 * <p>验证握手头解析（X-Self-ID / X-Client-Role / Authorization）、
 * 通过该连接调用 API、事件分发、鉴权失败拒连。</p>
 */
class WsReverseServerTest {

    private WsReverseServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    @DisplayName("Universal 连接：能调用 API 也能收事件")
    void universalConnection() throws Exception {
        EventBus eventBus = new EventBus();
        server = new WsReverseServer("127.0.0.1", 0, null, eventBus);
        server.start();
        int port = awaitPort(server);

        FakeOneBot bot = new FakeOneBot(port, 10001000L, "Universal", null, "/");
        assertTrue(bot.connectBlocking(5, TimeUnit.SECONDS));

        awaitApiConnection(server, 5, TimeUnit.SECONDS);

        LoginInfo info = server.getLoginInfo();
        assertNotNull(info);
        assertEquals(Long.valueOf(10001000L), info.getUserId());
        assertEquals("小不点", info.getNickname());

        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<GroupMessageEvent> received = new AtomicReference<GroupMessageEvent>();
        eventBus.on(GroupMessageEvent.class, event -> {
            received.set(event);
            latch.countDown();
        });

        bot.pushEvent("{\"time\":1,\"self_id\":10001000,\"post_type\":\"message\","
                + "\"message_type\":\"group\",\"group_id\":9,\"user_id\":8,\"message\":\"hi\"}");

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertEquals(9L, received.get().getGroupId());
        assertNotNull(received.get().getApi(), "事件应注入该连接的 api");

        bot.closeBlocking();
    }

    @Test
    @DisplayName("X-Client-Role 为 API 时不接收事件但仍可调用")
    void apiRoleOnly() throws Exception {
        EventBus eventBus = new EventBus();
        server = new WsReverseServer("127.0.0.1", 0, null, eventBus);
        server.start();
        int port = awaitPort(server);

        FakeOneBot bot = new FakeOneBot(port, 222L, "API", null, "/ws/api");
        assertTrue(bot.connectBlocking(5, TimeUnit.SECONDS));
        awaitApiConnection(server, 5, TimeUnit.SECONDS);

        assertEquals("小不点", server.getLoginInfo().getNickname());
        assertTrue(server.describeConnections().toString().contains("api=true"));
        bot.closeBlocking();
    }

    @Test
    @DisplayName("配置了 token 时，错误的 Authorization 会被拒连")
    void rejectWrongToken() throws Exception {
        server = new WsReverseServer("127.0.0.1", 0, "secret-token", new EventBus());
        server.start();
        int port = awaitPort(server);

        FakeOneBot bad = new FakeOneBot(port, 1L, "Universal", "wrong-token", "/");
        bad.connectBlocking(5, TimeUnit.SECONDS);
        Thread.sleep(300L);

        assertFalse(server.hasApiConnection(), "错误 token 不应建立可用连接");
        assertThrows(TransportException.class, server::getLoginInfo);
        bad.closeBlocking();
    }

    @Test
    @DisplayName("正确的 Bearer token 可以连上")
    void acceptCorrectToken() throws Exception {
        server = new WsReverseServer("127.0.0.1", 0, "secret-token", new EventBus());
        server.start();
        int port = awaitPort(server);

        FakeOneBot good = new FakeOneBot(port, 3L, "Universal", "secret-token", "/");
        assertTrue(good.connectBlocking(5, TimeUnit.SECONDS));
        awaitApiConnection(server, 5, TimeUnit.SECONDS);
        assertEquals("小不点", server.getLoginInfo().getNickname());
        good.closeBlocking();
    }

    @Test
    @DisplayName("没有连接时调用 API 抛出明确异常")
    void noConnection() throws Exception {
        server = new WsReverseServer("127.0.0.1", 0, null, new EventBus());
        server.start();
        awaitPort(server);
        assertFalse(server.hasApiConnection());
        TransportException exception = assertThrows(TransportException.class, server::getLoginInfo);
        assertTrue(exception.getMessage().contains("反向 WebSocket"));
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    private static int awaitPort(WsReverseServer server) throws InterruptedException {
        for (int i = 0; i < 200; i++) {
            int port = server.getPort();
            if (port > 0) {
                return port;
            }
            Thread.sleep(10L);
        }
        throw new IllegalStateException("服务端端口未就绪");
    }

    private static void awaitApiConnection(WsReverseServer server, long timeout, TimeUnit unit)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + unit.toMillis(timeout);
        while (System.currentTimeMillis() < deadline) {
            if (server.hasApiConnection()) {
                return;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("等待反向 WS 连接超时");
    }

    /** 冒充 OneBot 的反向 WS 客户端。 */
    private static final class FakeOneBot extends WebSocketClient {

        private final long selfId;
        private final String role;
        private final String token;
        private final Map<String, String> pending = new ConcurrentHashMap<String, String>();

        private volatile long lastSelfIdHeader;

        FakeOneBot(int port, long selfId, String role, String token, String path) {
            super(URI.create("ws://127.0.0.1:" + port + path));
            this.selfId = selfId;
            this.role = role;
            this.token = token;
            addHeader("X-Self-ID", String.valueOf(selfId));
            addHeader("X-Client-Role", role);
            if (token != null) {
                addHeader("Authorization", "Bearer " + token);
            }
            lastSelfIdHeader = selfId;
        }

        void pushEvent(String json) {
            send(json);
        }

        @Override
        public void onOpen(ServerHandshake handshake) {
            // no-op
        }

        @Override
        public void onMessage(String message) {
            JsonObject request = Json.parseObject(message);
            String action = request.get("action").getAsString();
            String echo = request.has("echo") ? request.get("echo").getAsString() : null;
            String data = "get_login_info".equals(action)
                    ? "{\"user_id\":10001000,\"nickname\":\"小不点\"}"
                    : "{\"message_id\":1}";
            send("{\"status\":\"ok\",\"retcode\":0,\"data\":" + data
                    + ",\"echo\":" + (echo == null ? "null" : "\"" + echo + "\"") + "}");
        }

        @Override
        public void onClose(int code, String reason, boolean remote) {
            // no-op
        }

        @Override
        public void onError(Exception ex) {
            // 测试中忽略
        }
    }
}
