package cn.mcdcs.onebot.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.api.impl.WsApiClient;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.GroupMessageEvent;
import cn.mcdcs.onebot.event.MessageEvent;
import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.model.LoginInfo;

/**
 * 正向 WebSocket 的端到端测试：本地起假的 OneBot WS 服务端。
 *
 * <p>重点验证：echo 配对（含并发乱序回包）、事件推送、事件注入 api、
 * 超时与未连接异常、坏报文隔离。</p>
 */
class WsApiClientTest {

    private FakeOneBotServer server;
    private WsApiClient client;
    private EventBus eventBus;

    @BeforeEach
    void setUp() throws Exception {
        eventBus = new EventBus();
        server = new FakeOneBotServer();
        server.startAndWait();
    }

    @AfterEach
    void tearDown() {
        if (client != null) {
            client.close();
        }
        if (server != null) {
            server.stopServer();
        }
    }

    @Test
    @DisplayName("Universal 连接可同时调用接口与接收事件")
    void universalCallAndEvent() throws Exception {
        client = WsApiClient.universal(server.url("/"), null, eventBus);
        client.start();
        assertTrue(client.awaitConnected(5, TimeUnit.SECONDS), "应当连接成功");

        LoginInfo info = client.getLoginInfo();
        assertNotNull(info);
        assertEquals(Long.valueOf(10001000L), info.getUserId());
        assertEquals("小不点", info.getNickname());

        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<GroupMessageEvent> received = new AtomicReference<GroupMessageEvent>();
        eventBus.on(GroupMessageEvent.class, event -> {
            received.set(event);
            latch.countDown();
        });

        server.pushEvent("{\"time\":1,\"self_id\":10001000,\"post_type\":\"message\","
                + "\"message_type\":\"group\",\"sub_type\":\"normal\",\"message_id\":5,"
                + "\"group_id\":777,\"user_id\":888,\"message\":\"你好\","
                + "\"sender\":{\"user_id\":888,\"nickname\":\"n\"}}");

        assertTrue(latch.await(5, TimeUnit.SECONDS), "应当收到事件");
        assertEquals(777L, received.get().getGroupId());
        assertEquals("你好", received.get().getPlainText());
        assertNotNull(received.get().getApi(), "事件应当被注入 api");
    }

    @Test
    @DisplayName("并发调用时 echo 乱序返回也能正确配对")
    void echoCorrelationWithOutOfOrderReplies() throws Exception {
        client = WsApiClient.universal(server.url("/"), null, eventBus);
        client.start();
        assertTrue(client.awaitConnected(5, TimeUnit.SECONDS));

        server.setBufferReplies(true);
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            Future<LoginInfo> first = pool.submit(() -> client.getLoginInfo());
            Future<LoginInfo> second = pool.submit(() -> client.getLoginInfo());
            Future<LoginInfo> third = pool.submit(() -> client.getLoginInfo());

            assertTrue(server.awaitBuffered(3, 5, TimeUnit.SECONDS), "应当收到 3 个请求");
            // 倒序回包
            server.flushRepliesReversed();

            assertEquals("小不点", first.get(5, TimeUnit.SECONDS).getNickname());
            assertEquals("小不点", second.get(5, TimeUnit.SECONDS).getNickname());
            assertEquals("小不点", third.get(5, TimeUnit.SECONDS).getNickname());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("未连接时调用抛出 TransportException")
    void callWithoutConnection() {
        client = WsApiClient.apiOnly("ws://127.0.0.1:1/api", null);
        assertThrows(TransportException.class, client::getLoginInfo);
    }

    @Test
    @DisplayName("服务端不回包时按超时抛出")
    void timeout() {
        client = WsApiClient.builder()
                .universal(server.url("/"))
                .timeout(300L)
                .eventBus(eventBus)
                .build();
        client.start();
        assertTrue(client.awaitConnected(5, TimeUnit.SECONDS));
        server.setIgnoreRequests(true);
        assertThrows(TransportException.class,
                () -> client.call("get_login_info", null, CallOptions.timeout(300L)));
    }

    @Test
    @DisplayName("坏报文不影响后续事件与接口调用")
    void badEventDoesNotBreakClient() throws Exception {
        client = WsApiClient.universal(server.url("/"), null, eventBus);
        client.start();
        assertTrue(client.awaitConnected(5, TimeUnit.SECONDS));

        server.pushEvent("this is not json");
        server.pushEvent("{\"post_type\":\"unknown_type\"}");

        final CountDownLatch latch = new CountDownLatch(1);
        eventBus.on(MessageEvent.class, event -> latch.countDown());
        server.pushEvent("{\"post_type\":\"message\",\"message_type\":\"private\","
                + "\"user_id\":1,\"message\":\"x\"}");

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertNotNull(client.getLoginInfo());
    }

    @Test
    @DisplayName("只配置 api 通道时也能正常调用")
    void apiOnlyMode() throws Exception {
        client = WsApiClient.apiOnly(server.url("/api"), null);
        client.start();
        assertTrue(client.awaitConnected(5, TimeUnit.SECONDS));
        assertEquals("小不点", client.getLoginInfo().getNickname());
    }

    @Test
    @DisplayName("多个客户端实例互不干扰")
    void multipleClients() {
        WsApiClient second = WsApiClient.universal(server.url("/"), null, new EventBus());
        try {
            client = WsApiClient.universal(server.url("/"), null, new EventBus());
            client.start();
            second.start();
            assertTrue(client.awaitConnected(5, TimeUnit.SECONDS));
            assertTrue(second.awaitConnected(5, TimeUnit.SECONDS));
            assertEquals("小不点", client.getLoginInfo().getNickname());
            assertEquals("小不点", second.getLoginInfo().getNickname());
        } finally {
            second.close();
        }
    }

    @Test
    @DisplayName("close 之后挂起请求被立即释放")
    void closeReleasesPending() throws Exception {
        client = WsApiClient.builder()
                .universal(server.url("/"))
                .timeout(30000L)
                .eventBus(eventBus)
                .build();
        client.start();
        assertTrue(client.awaitConnected(5, TimeUnit.SECONDS));
        server.setIgnoreRequests(true);

        final WsApiClient target = client;
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<?> call = pool.submit(() -> target.getLoginInfo());
            Thread.sleep(100L);
            client.close();
            try {
                call.get(5, TimeUnit.SECONDS);
                org.junit.jupiter.api.Assertions.fail("应当抛异常");
            } catch (java.util.concurrent.ExecutionException expected) {
                assertTrue(expected.getCause() instanceof TransportException);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    // ------------------------------------------------------------------
    // 假 OneBot WebSocket 服务端
    // ------------------------------------------------------------------

    private static final class FakeOneBotServer extends WebSocketServer {

        private final Set<String> receivedEchoes = Collections.newSetFromMap(
                new ConcurrentHashMap<String, Boolean>());
        private final List<String> connections = new java.util.concurrent.CopyOnWriteArrayList<String>();
        private final List<WebSocket> sockets = new java.util.concurrent.CopyOnWriteArrayList<WebSocket>();
        private final List<JsonObject> buffered = Collections.synchronizedList(new ArrayList<JsonObject>());
        private final CountDownLatch started = new CountDownLatch(1);

        private volatile boolean bufferReplies;
        private volatile boolean ignoreRequests;

        FakeOneBotServer() {
            super(new InetSocketAddress("127.0.0.1", 0));
            setReuseAddr(true);
        }

        void startAndWait() throws InterruptedException {
            start();
            if (!started.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("假 OneBot 服务端启动超时");
            }
        }

        String url(String path) {
            return "ws://127.0.0.1:" + getPort() + path;
        }

        void setBufferReplies(boolean value) {
            this.bufferReplies = value;
        }

        void setIgnoreRequests(boolean value) {
            this.ignoreRequests = value;
        }

        boolean awaitBuffered(int count, long timeout, TimeUnit unit) throws InterruptedException {
            long deadline = System.currentTimeMillis() + unit.toMillis(timeout);
            while (System.currentTimeMillis() < deadline) {
                synchronized (buffered) {
                    if (buffered.size() >= count) {
                        return true;
                    }
                }
                Thread.sleep(10L);
            }
            synchronized (buffered) {
                return buffered.size() >= count;
            }
        }

        void flushRepliesReversed() {
            List<JsonObject> copy;
            synchronized (buffered) {
                copy = new ArrayList<JsonObject>(buffered);
                buffered.clear();
            }
            WebSocket socket = sockets.isEmpty() ? null : sockets.get(0);
            if (socket == null) {
                return;
            }
            for (int i = copy.size() - 1; i >= 0; i--) {
                sendReply(socket, copy.get(i));
            }
        }

        void pushEvent(String json) {
            for (WebSocket socket : sockets) {
                socket.send(json);
            }
        }

        void stopServer() {
            try {
                stop(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void onStart() {
            started.countDown();
        }

        @Override
        public void onOpen(WebSocket conn, ClientHandshake handshake) {
            sockets.add(conn);
            connections.add(conn.getRemoteSocketAddress().toString());
        }

        @Override
        public void onClose(WebSocket conn, int code, String reason, boolean remote) {
            sockets.remove(conn);
        }

        @Override
        public void onMessage(WebSocket conn, String message) {
            if (ignoreRequests) {
                return;
            }
            JsonObject request = Json.parseObject(message);
            String echo = request.has("echo") ? request.get("echo").getAsString() : null;
            if (echo != null) {
                receivedEchoes.add(echo);
            }
            if (bufferReplies) {
                buffered.add(request);
                return;
            }
            sendReply(conn, request);
        }

        private void sendReply(WebSocket conn, JsonObject request) {
            String action = request.get("action").getAsString();
            String echo = request.has("echo") ? request.get("echo").getAsString() : null;
            String data;
            if ("get_login_info".equals(action)) {
                data = "{\"user_id\":10001000,\"nickname\":\"小不点\"}";
            } else if ("send_group_msg".equals(action) || "send_private_msg".equals(action)) {
                data = "{\"message_id\":100}";
            } else {
                data = "null";
            }
            conn.send("{\"status\":\"ok\",\"retcode\":0,\"data\":" + data
                    + ",\"echo\":" + (echo == null ? "null" : "\"" + echo + "\"") + "}");
        }

        @Override
        public void onError(WebSocket conn, Exception ex) {
            // 测试中忽略
        }
    }
}
