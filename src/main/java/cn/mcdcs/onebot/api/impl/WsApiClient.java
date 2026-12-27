package cn.mcdcs.onebot.api.impl;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.core.OneBotRequest;
import cn.mcdcs.onebot.core.OneBotResponse;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.EventParser;
import cn.mcdcs.onebot.event.OneBotEvent;
import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.internal.Log;

/**
 * 正向 WebSocket 传输：本库作为客户端连接 OneBot 的 {@code /api}、{@code /event}
 * 或 {@code /}（Universal）接口。
 *
 * <p>请求与响应通过 {@code echo} 字段配对，因此允许多线程并发调用。
 * 断线后自动重连，重连间隔按 1s、2s、4s… 递增，上限 30 秒。</p>
 */
public final class WsApiClient implements OneBotApi, AutoCloseable {

    private static final long DEFAULT_TIMEOUT_MILLIS = 15000L;
    private static final long MAX_RECONNECT_DELAY_MILLIS = 30000L;

    private final String apiUrl;
    private final String eventUrl;
    private final String universalUrl;
    private final String accessToken;
    private final long timeoutMillis;
    private final EventBus eventBus;

    private final AtomicLong sequence = new AtomicLong();
    private final Map<String, CompletableFuture<OneBotResponse>> pending =
            new ConcurrentHashMap<String, CompletableFuture<OneBotResponse>>();

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(new DaemonThreadFactory("onebot-ws"));

    private volatile Socket apiSocket;
    private volatile Socket eventSocket;
    private volatile boolean closed;
    private volatile ConnectionListener connectionListener;
    private volatile long initialReconnectDelay = 1000L;
    private volatile long reconnectDelay = 1000L;

    /** 初次重连等待，后续失败会退避到最多 30 秒。请在 start() 前调用。 */
    public void setInitialReconnectDelay(long millis) {
        if (millis < 250 || millis > MAX_RECONNECT_DELAY_MILLIS) {
            throw new IllegalArgumentException("重连等待必须在 250–30000ms 之间");
        }
        initialReconnectDelay = millis;
        reconnectDelay = millis;
    }

    // ------------------------------------------------------------------
    // 构造
    // ------------------------------------------------------------------

    private WsApiClient(Builder builder) {
        this.apiUrl = builder.apiUrl;
        this.eventUrl = builder.eventUrl;
        this.universalUrl = builder.universalUrl;
        this.accessToken = builder.accessToken;
        this.timeoutMillis = builder.timeoutMillis;
        this.eventBus = builder.eventBus;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** 单连接通用模式：一条连接同时收发（对应 {@code /} 接口）。 */
    public static WsApiClient universal(String url, String accessToken, EventBus eventBus) {
        return builder().universal(url).accessToken(accessToken).eventBus(eventBus).build();
    }

    /** 分离模式：{@code /api} 负责调用，{@code /event} 负责接收事件。 */
    public static WsApiClient split(String apiUrl, String eventUrl, String accessToken, EventBus eventBus) {
        return builder().api(apiUrl).event(eventUrl).accessToken(accessToken).eventBus(eventBus).build();
    }

    /** 只调用接口，不接收事件。 */
    public static WsApiClient apiOnly(String apiUrl, String accessToken) {
        return builder().api(apiUrl).accessToken(accessToken).build();
    }

    /** 只接收事件，不能调用接口。 */
    public static WsApiClient eventOnly(String eventUrl, String accessToken, EventBus eventBus) {
        return builder().event(eventUrl).accessToken(accessToken).eventBus(eventBus).build();
    }

    // ------------------------------------------------------------------
    // 生命周期
    // ------------------------------------------------------------------

    /**
     * 发起连接。不会阻塞等待连接建立成功，连接结果通过 {@link ConnectionListener} 通知。
     */
    public void start() {
        if (closed) {
            throw new IllegalStateException("客户端已关闭，不能再次启动");
        }
        if (universalUrl != null) {
            Socket socket = createSocket(universalUrl, true, true);
            apiSocket = socket;
            eventSocket = socket;
            socket.connect();
            return;
        }
        if (apiUrl != null) {
            apiSocket = createSocket(apiUrl, true, false);
            apiSocket.connect();
        }
        if (eventUrl != null) {
            eventSocket = createSocket(eventUrl, false, true);
            eventSocket.connect();
        }
    }

    /** 阻塞等待 API 连接建立，超时抛异常。 */
    public boolean awaitConnected(long timeout, TimeUnit unit) {
        long deadline = System.currentTimeMillis() + unit.toMillis(timeout);
        while (System.currentTimeMillis() < deadline) {
            Socket socket = apiSocket;
            if (socket != null && socket.isOpen()) {
                return true;
            }
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        Socket socket = apiSocket;
        return socket != null && socket.isOpen();
    }

    @Override
    public void close() {
        closed = true;
        scheduler.shutdownNow();
        closeQuietly(apiSocket);
        if (eventSocket != apiSocket) {
            closeQuietly(eventSocket);
        }
        failAllPending(new TransportException("WebSocket 客户端已关闭"));
    }

    public boolean isOpen() {
        Socket socket = apiSocket;
        return socket != null && socket.isOpen();
    }

    public void setConnectionListener(ConnectionListener listener) {
        this.connectionListener = listener;
    }

    // ------------------------------------------------------------------
    // API 调用
    // ------------------------------------------------------------------

    @Override
    public OneBotResponse call(String action, JsonObject params, CallOptions options) {
        Socket socket = apiSocket;
        if (socket == null || !socket.isOpen()) {
            throw new TransportException("WebSocket 未连接，无法调用 " + action + "（地址: "
                    + (apiUrl != null ? apiUrl : universalUrl) + "）");
        }

        String echo = String.valueOf(sequence.incrementAndGet());
        OneBotRequest request = new OneBotRequest(action, params, new JsonPrimitive(echo));
        CompletableFuture<OneBotResponse> future = new CompletableFuture<OneBotResponse>();
        pending.put(echo, future);

        try {
            socket.send(request.toJson());
        } catch (RuntimeException e) {
            pending.remove(echo);
            throw new TransportException("发送 " + action + " 失败: " + e.getMessage(), e);
        }

        long timeout = options != null && options.getTimeoutMillis() > 0
                ? options.getTimeoutMillis()
                : timeoutMillis;
        try {
            return future.get(timeout, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            pending.remove(echo);
            throw new TransportException("调用 " + action + " 超时（" + timeout + "ms）");
        } catch (InterruptedException e) {
            pending.remove(echo);
            Thread.currentThread().interrupt();
            throw new TransportException("调用 " + action + " 被中断", e);
        } catch (ExecutionException e) {
            pending.remove(echo);
            throw new TransportException("调用 " + action + " 失败: " + e.getMessage(), e.getCause());
        }
    }

    // ------------------------------------------------------------------
    // 内部实现
    // ------------------------------------------------------------------

    private Socket createSocket(String url, boolean apiRole, boolean eventRole) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("非法的 WebSocket 地址: " + url, e);
        }
        return new Socket(uri, apiRole, eventRole);
    }

    private void handleMessage(String message) {
        JsonObject object;
        try {
            object = Json.parseObject(message);
        } catch (RuntimeException e) {
            Log.warn("收到无法解析的 WebSocket 报文");
            return;
        }

        if (object.has("echo") && object.has("status")) {
            String echo = object.get("echo").isJsonNull() ? null : object.get("echo").getAsString();
            if (echo != null) {
                CompletableFuture<OneBotResponse> future = pending.remove(echo);
                if (future != null) {
                    future.complete(OneBotResponse.parse(object));
                    return;
                }
            }
        }

        dispatchEvent(object);
    }

    private void dispatchEvent(JsonObject object) {
        if (eventBus == null) {
            return;
        }
        try {
            OneBotEvent event = EventParser.parse(object);
            event.setApi(this);
            eventBus.dispatch(event);
        } catch (RuntimeException e) {
            Log.warn("解析/分发 WebSocket 事件失败: " + e.getClass().getSimpleName());
        }
    }

    private void failAllPending(Throwable cause) {
        for (Map.Entry<String, CompletableFuture<OneBotResponse>> entry : pending.entrySet()) {
            CompletableFuture<OneBotResponse> future = pending.remove(entry.getKey());
            if (future != null) {
                future.completeExceptionally(cause);
            }
        }
    }

    private void scheduleReconnect(final boolean apiRole, final boolean eventRole, final String url) {
        if (closed) {
            return;
        }
        final long delay = reconnectDelay;
        reconnectDelay = Math.min(reconnectDelay * 2, MAX_RECONNECT_DELAY_MILLIS);
        Log.info("WebSocket 将在 " + delay + "ms 后重连: " + url);
        try {
            scheduler.schedule(new Runnable() {
                @Override
                public void run() {
                    if (closed) {
                        return;
                    }
                    try {
                        Socket socket = createSocket(url, apiRole, eventRole);
                        if (apiRole) {
                            apiSocket = socket;
                        }
                        if (eventRole) {
                            eventSocket = socket;
                        }
                        socket.connect();
                    } catch (RuntimeException e) {
                        Log.warn("重连失败: " + url + " - " + e.getMessage());
                        scheduleReconnect(apiRole, eventRole, url);
                    }
                }
            }, delay, TimeUnit.MILLISECONDS);
        } catch (RuntimeException e) {
            Log.warn("调度重连任务失败: " + e.getMessage());
        }
    }

    private static void closeQuietly(WebSocketClient client) {
        if (client == null) {
            return;
        }
        try {
            client.close();
        } catch (RuntimeException ignored) {
            // ignore
        }
    }

    // ------------------------------------------------------------------
    // 内部类
    // ------------------------------------------------------------------

    private final class Socket extends WebSocketClient {

        private final boolean apiRole;
        private final boolean eventRole;
        private final String url;

        Socket(URI serverUri, boolean apiRole, boolean eventRole) {
            super(serverUri);
            this.url = serverUri.toString();
            this.apiRole = apiRole;
            this.eventRole = eventRole;
            if (accessToken != null) {
                addHeader("Authorization", "Bearer " + accessToken);
            }
            setConnectionLostTimeout(30);
        }

        @Override
        public void onOpen(ServerHandshake handshake) {
            reconnectDelay = initialReconnectDelay;
            Log.info("WebSocket 已连接: " + url);
            ConnectionListener listener = connectionListener;
            if (listener != null) {
                try {
                    listener.onOpen(apiRole);
                } catch (RuntimeException e) {
                    Log.error("连接监听器抛出异常", e);
                }
            }
        }

        @Override
        public void onMessage(String message) {
            WsApiClient.this.handleMessage(message);
        }

        @Override
        public void onClose(int code, String reason, boolean remote) {
            Log.info("WebSocket 已断开: " + url + " code=" + code + " reason=" + reason);
            if (apiRole) {
                failAllPending(new TransportException("WebSocket 连接已断开: " + url));
            }
            ConnectionListener listener = connectionListener;
            if (listener != null) {
                try {
                    listener.onClose(apiRole, code, reason);
                } catch (RuntimeException e) {
                    Log.error("连接监听器抛出异常", e);
                }
            }
            scheduleReconnect(apiRole, eventRole && eventSocket == this, url);
        }

        @Override
        public void onError(Exception ex) {
            Log.warn("WebSocket 异常: " + url + " - " + ex.getMessage());
            ConnectionListener listener = connectionListener;
            if (listener != null) {
                try {
                    listener.onError(apiRole, ex);
                } catch (RuntimeException e) {
                    Log.error("连接监听器抛出异常", e);
                }
            }
        }
    }

    /** 连接状态回调。 */
    public interface ConnectionListener {

        void onOpen(boolean apiChannel);

        void onClose(boolean apiChannel, int code, String reason);

        void onError(boolean apiChannel, Exception ex);
    }

    private static final class DaemonThreadFactory implements ThreadFactory {

        private final String prefix;
        private final AtomicLong counter = new AtomicLong();

        DaemonThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, prefix + "-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }

    // ------------------------------------------------------------------
    // 建造者
    // ------------------------------------------------------------------

    public static final class Builder {

        private String apiUrl;
        private String eventUrl;
        private String universalUrl;
        private String accessToken;
        private long timeoutMillis = DEFAULT_TIMEOUT_MILLIS;
        private EventBus eventBus;

        public Builder api(String url) {
            this.apiUrl = url;
            return this;
        }

        public Builder event(String url) {
            this.eventUrl = url;
            return this;
        }

        public Builder universal(String url) {
            this.universalUrl = url;
            return this;
        }

        public Builder accessToken(String token) {
            this.accessToken = token == null || token.isEmpty() ? null : token;
            return this;
        }

        public Builder timeout(long millis) {
            this.timeoutMillis = millis > 0 ? millis : DEFAULT_TIMEOUT_MILLIS;
            return this;
        }

        public Builder eventBus(EventBus bus) {
            this.eventBus = bus;
            return this;
        }

        public WsApiClient build() {
            if (apiUrl == null && eventUrl == null && universalUrl == null) {
                throw new IllegalStateException("至少需要配置 api、event 或 universal 之一");
            }
            if (universalUrl != null && (apiUrl != null || eventUrl != null)) {
                throw new IllegalStateException("universal 不能与 api/event 同时配置");
            }
            return new WsApiClient(this);
        }
    }
}
