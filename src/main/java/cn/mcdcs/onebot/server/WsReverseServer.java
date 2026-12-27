package cn.mcdcs.onebot.server;

import com.google.gson.JsonObject;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.api.impl.ReverseApiConnection;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.core.OneBotResponse;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.EventParser;
import cn.mcdcs.onebot.event.OneBotEvent;
import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.internal.Log;

/**
 * 反向 WebSocket 服务端：本库监听端口，等 OneBot 主动连进来。
 *
 * <p>对应协议 {@code communication/ws-reverse.md}。握手头含义：</p>
 * <ul>
 *   <li>{@code X-Self-ID}：机器人 QQ 号</li>
 *   <li>{@code X-Client-Role}：{@code API} / {@code Event} / {@code Universal}</li>
 *   <li>{@code Authorization}：配置了 access token 时用于校验</li>
 * </ul>
 *
 * <p>本类同时实现 {@link OneBotApi}，内部自动挑选一条可用的 API 连接转发请求，
 * 因此可以直接把它当作 {@code Bot} 的 API 后端。</p>
 */
public final class WsReverseServer extends WebSocketServer implements OneBotApi, AutoCloseable {

    private static final long DEFAULT_TIMEOUT_MILLIS = 15000L;

    private final String accessToken;
    private final EventBus eventBus;
    private final long timeoutMillis;
    private final Map<WebSocket, Connection> connections = new ConcurrentHashMap<WebSocket, Connection>();

    private volatile ApiConnectionListener connectionListener;

    // ------------------------------------------------------------------
    // 构造
    // ------------------------------------------------------------------

    public WsReverseServer(int port, EventBus eventBus) {
        this(null, port, null, eventBus, DEFAULT_TIMEOUT_MILLIS);
    }

    public WsReverseServer(String host, int port, EventBus eventBus) {
        this(host, port, null, eventBus, DEFAULT_TIMEOUT_MILLIS);
    }

    public WsReverseServer(String host, int port, String accessToken, EventBus eventBus) {
        this(host, port, accessToken, eventBus, DEFAULT_TIMEOUT_MILLIS);
    }

    /**
     * @param host         监听地址，{@code null} 表示绑定所有网卡
     * @param port         监听端口
     * @param accessToken  非空时校验 {@code Authorization} 头
     * @param eventBus     事件分发器
     * @param timeoutMillis API 调用默认超时
     */
    public WsReverseServer(String host, int port, String accessToken, EventBus eventBus,
                           long timeoutMillis) {
        super(host == null || host.isEmpty()
                ? new InetSocketAddress(port)
                : new InetSocketAddress(host, port));
        this.accessToken = accessToken == null || accessToken.isEmpty() ? null : accessToken;
        this.eventBus = eventBus;
        this.timeoutMillis = timeoutMillis > 0 ? timeoutMillis : DEFAULT_TIMEOUT_MILLIS;
        setReuseAddr(true);
        setConnectionLostTimeout(60);
    }

    public void setConnectionListener(ApiConnectionListener listener) {
        this.connectionListener = listener;
    }

    /** 当前在线连接数。 */
    public int getConnectionCount() {
        return connections.size();
    }

    /** 是否有可用的 API 通道。 */
    public boolean hasApiConnection() {
        return selectApiConnection(null) != null;
    }

    // ------------------------------------------------------------------
    // WebSocketServer 回调
    // ------------------------------------------------------------------

    @Override
    public void onStart() {
        Log.info("反向 WebSocket 服务端已启动: " + getAddress());
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        String role = handshake.getFieldValue("X-Client-Role");
        String selfIdHeader = handshake.getFieldValue("X-Self-ID");
        String authorization = handshake.getFieldValue("Authorization");

        if (!checkToken(authorization)) {
            Log.warn("反向 WebSocket 鉴权失败，来自 " + conn.getRemoteSocketAddress());
            conn.close(4003, "invalid access token");
            return;
        }

        long selfId = parseLong(selfIdHeader, 0L);
        String normalizedRole = role == null || role.trim().isEmpty() ? "Universal" : role.trim();
        boolean apiRole = "api".equalsIgnoreCase(normalizedRole) || "universal".equalsIgnoreCase(normalizedRole);
        boolean eventRole = "event".equalsIgnoreCase(normalizedRole) || "universal".equalsIgnoreCase(normalizedRole);

        if (!apiRole && !eventRole) {
            Log.warn("反向 WebSocket 收到未知角色 [" + normalizedRole + "]，按 Universal 处理");
            apiRole = true;
            eventRole = true;
        }

        ReverseApiConnection api = new ReverseApiConnection(conn, selfId, normalizedRole, timeoutMillis);
        Connection connection = new Connection(selfId, normalizedRole, apiRole, eventRole, api);
        connections.put(conn, connection);

        Log.info("反向 WebSocket 连接建立: selfId=" + selfId + ", role=" + normalizedRole
                + ", remote=" + conn.getRemoteSocketAddress());

        ApiConnectionListener listener = connectionListener;
        if (listener != null) {
            try {
                listener.onOpen(selfId, normalizedRole, conn.getRemoteSocketAddress());
            } catch (RuntimeException e) {
                Log.error("连接监听器抛出异常", e);
            }
        }
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        Connection connection = connections.remove(conn);
        if (connection != null) {
            connection.api.failAllPending(new TransportException("反向 WebSocket 连接已断开"));
            Log.info("反向 WebSocket 连接关闭: selfId=" + connection.selfId
                    + ", code=" + code + ", reason=" + reason);
            ApiConnectionListener listener = connectionListener;
            if (listener != null) {
                try {
                    listener.onClose(connection.selfId, connection.role, code, reason);
                } catch (RuntimeException e) {
                    Log.error("连接监听器抛出异常", e);
                }
            }
        }
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        Connection connection = connections.get(conn);
        if (connection == null) {
            return;
        }
        JsonObject object;
        try {
            object = Json.parseObject(message);
        } catch (RuntimeException e) {
            Log.warn("收到无法解析的反向 WebSocket 报文");
            return;
        }
        if (object.has("echo") && object.has("status")) {
            if (connection.apiRole) {
                connection.api.handleResponse(object);
            }
            return;
        }
        if (connection.eventRole) {
            dispatchEvent(object, connection);
        }
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        Log.warn("反向 WebSocket 异常"
                + (conn == null ? "" : " (" + conn.getRemoteSocketAddress() + ")")
                + ": " + ex.getMessage());
    }

    @Override
    public void stop() throws InterruptedException {
        for (Connection connection : connections.values()) {
            connection.api.failAllPending(new TransportException("反向 WebSocket 服务端已停止"));
        }
        connections.clear();
        super.stop();
    }

    @Override
    public void close() {
        try {
            stop();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------
    // OneBotApi
    // ------------------------------------------------------------------

    @Override
    public OneBotResponse call(String action, JsonObject params, CallOptions options) {
        ReverseApiConnection connection = selectApiConnection(null);
        if (connection == null) {
            throw new TransportException("没有可用的反向 WebSocket API 连接，"
                    + "请确认 OneBot 端的反向 WS 已配置并连接成功");
        }
        return connection.call(action, params, options);
    }

    /**
     * 指定机器人 QQ 号调用，多账号场景使用。
     */
    public OneBotResponse callAs(long selfId, String action, JsonObject params, CallOptions options) {
        ReverseApiConnection connection = selectApiConnection(Long.valueOf(selfId));
        if (connection == null) {
            throw new TransportException("没有 selfId=" + selfId + " 的反向 WebSocket API 连接");
        }
        return connection.call(action, params, options);
    }

    /** 取指定账号的 API 门面。 */
    public OneBotApi api(long selfId) {
        final ReverseApiConnection connection = selectApiConnection(Long.valueOf(selfId));
        if (connection == null) {
            return null;
        }
        return connection;
    }

    private ReverseApiConnection selectApiConnection(Long selfId) {
        ReverseApiConnection firstOpen = null;
        for (Connection connection : connections.values()) {
            if (!connection.apiRole || !connection.api.isOpen()) {
                continue;
            }
            if (selfId == null) {
                if (firstOpen == null) {
                    firstOpen = connection.api;
                }
            } else if (connection.selfId == selfId.longValue()) {
                return connection.api;
            }
        }
        // 指定了 selfId 却没匹配到，不拿别的账号顶替，避免串号
        return firstOpen;
    }

    // ------------------------------------------------------------------
    // 内部
    // ------------------------------------------------------------------

    private void dispatchEvent(JsonObject object, Connection connection) {
        if (eventBus == null) {
            return;
        }
        try {
            OneBotEvent event = EventParser.parse(object);
            long selfId = event.getSelfId();
            if (connection.selfId > 0 && selfId > 0 && connection.selfId != selfId) {
                return;
            }
            long account = selfId > 0 ? selfId : connection.selfId;
            event.setApi(connection.apiRole ? connection.api : (account > 0 ? api(account) : null));
            eventBus.dispatch(event);
        } catch (RuntimeException e) {
            Log.warn("解析/分发反向 WebSocket 事件失败: " + e.getClass().getSimpleName());
        }
    }

    private boolean checkToken(String authorization) {
        if (accessToken == null) {
            return true;
        }
        if (authorization == null) {
            return false;
        }
        String value = authorization.trim();
        if (value.regionMatches(true, 0, "Bearer ", 0, 7)) {
            value = value.substring(7).trim();
        }
        return accessToken.equals(value);
    }

    private static long parseLong(String text, long defaultValue) {
        if (text == null || text.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static final class Connection {

        private final long selfId;
        private final String role;
        private final boolean apiRole;
        private final boolean eventRole;
        private final ReverseApiConnection api;

        Connection(long selfId, String role, boolean apiRole, boolean eventRole,
                   ReverseApiConnection api) {
            this.selfId = selfId;
            this.role = role;
            this.apiRole = apiRole;
            this.eventRole = eventRole;
            this.api = api;
        }
    }

    /** 连接事件回调。 */
    public interface ApiConnectionListener {

        void onOpen(long selfId, String role, java.net.SocketAddress remoteAddress);

        void onClose(long selfId, String role, int code, String reason);
    }

    /** 便于外部排查：当前所有连接描述。 */
    public List<String> describeConnections() {
        List<String> result = new ArrayList<String>();
        for (Connection connection : connections.values()) {
            result.add("selfId=" + connection.selfId + ", role=" + connection.role
                    + ", api=" + connection.apiRole + ", event=" + connection.eventRole
                    + ", open=" + connection.api.isOpen());
        }
        return result;
    }
}
