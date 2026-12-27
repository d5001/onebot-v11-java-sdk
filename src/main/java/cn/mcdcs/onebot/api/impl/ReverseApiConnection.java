package cn.mcdcs.onebot.api.impl;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import org.java_websocket.WebSocket;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.core.OneBotRequest;
import cn.mcdcs.onebot.core.OneBotResponse;

/**
 * 反向 WebSocket 中，某一条连接上的 API 通道。
 *
 * <p>OneBot 主动连到我们之后，这条连接既可以收事件，也可以被用来调用 API：
 * 我们发 {@code {action, params, echo}}，OneBot 回 {@code {status, retcode, data, echo}}。</p>
 */
public final class ReverseApiConnection implements OneBotApi {

    private static final long DEFAULT_TIMEOUT_MILLIS = 15000L;

    private final WebSocket socket;
    private final long selfId;
    private final String role;
    private final long timeoutMillis;

    private final AtomicLong sequence = new AtomicLong();
    private final Map<String, CompletableFuture<OneBotResponse>> pending =
            new ConcurrentHashMap<String, CompletableFuture<OneBotResponse>>();

    public ReverseApiConnection(WebSocket socket, long selfId, String role, long timeoutMillis) {
        this.socket = socket;
        this.selfId = selfId;
        this.role = role;
        this.timeoutMillis = timeoutMillis > 0 ? timeoutMillis : DEFAULT_TIMEOUT_MILLIS;
    }

    public long getSelfId() {
        return selfId;
    }

    /** {@code API} / {@code Event} / {@code Universal}。 */
    public String getRole() {
        return role;
    }

    public boolean isOpen() {
        return socket != null && socket.isOpen();
    }

    public String getRemoteAddress() {
        return socket == null || socket.getRemoteSocketAddress() == null
                ? "unknown"
                : socket.getRemoteSocketAddress().toString();
    }

    @Override
    public OneBotResponse call(String action, JsonObject params, CallOptions options) {
        if (!isOpen()) {
            throw new TransportException("反向 WebSocket 连接已关闭，无法调用 " + action);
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

    /** 收到一条带 {@code echo} 的响应时调用。 */
    public void handleResponse(JsonObject object) {
        if (object == null || !object.has("echo")) {
            return;
        }
        String echo = object.get("echo").isJsonNull() ? null : object.get("echo").getAsString();
        if (echo == null) {
            return;
        }
        CompletableFuture<OneBotResponse> future = pending.remove(echo);
        if (future != null) {
            future.complete(OneBotResponse.parse(object));
        }
    }

    /** 连接断开时清理所有挂起请求。 */
    public void failAllPending(Throwable cause) {
        for (Map.Entry<String, CompletableFuture<OneBotResponse>> entry : pending.entrySet()) {
            CompletableFuture<OneBotResponse> future = pending.remove(entry.getKey());
            if (future != null) {
                future.completeExceptionally(cause);
            }
        }
    }

    @Override
    public String toString() {
        return "ReverseApiConnection{selfId=" + selfId + ", role=" + role
                + ", remote=" + getRemoteAddress() + '}';
    }
}
