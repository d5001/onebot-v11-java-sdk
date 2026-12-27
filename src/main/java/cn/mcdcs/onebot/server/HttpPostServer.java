package cn.mcdcs.onebot.server;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicLong;

import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.EventParser;
import cn.mcdcs.onebot.event.OneBotEvent;
import cn.mcdcs.onebot.internal.Log;

/**
 * 反向 HTTP（HTTP POST）上报服务端。
 *
 * <p>对应协议 {@code communication/http-post.md}：OneBot 把事件 POST 到我们配置的
 * 地址，我们校验 {@code X-Signature}，处理事件，并在响应正文里返回「快速操作」。</p>
 *
 * <p>注意：这种方式下事件是单向推送，不能通过响应调用 API。如果需要在事件里回复消息，
 * 必须再配一个 HTTP 或 WebSocket 的 API 通道，通过
 * {@link Builder#apiSupplier(ApiSupplier)} 注入。</p>
 */
public final class HttpPostServer implements AutoCloseable {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final int NO_RESPONSE = 204;

    private final String host;
    private final int port;
    private final String path;
    private final String secret;
    private final EventBus eventBus;
    private final ApiSupplier apiSupplier;
    private final QuickOperationHandler quickOperationHandler;

    private HttpServer server;
    private ExecutorService executor;

    private HttpPostServer(Builder builder) {
        this.host = builder.host;
        this.port = builder.port;
        this.path = builder.path;
        this.secret = builder.secret;
        this.eventBus = builder.eventBus;
        this.apiSupplier = builder.apiSupplier;
        this.quickOperationHandler = builder.quickOperationHandler;
    }

    public static Builder builder() {
        return new Builder();
    }

    // ------------------------------------------------------------------
    // 生命周期
    // ------------------------------------------------------------------

    public void start() {
        if (server != null) {
            return;
        }
        try {
            InetSocketAddress address = host == null || host.isEmpty()
                    ? new InetSocketAddress(port)
                    : new InetSocketAddress(host, port);
            server = HttpServer.create(address, 0);
            executor = Executors.newFixedThreadPool(
                    Math.max(2, Runtime.getRuntime().availableProcessors()),
                    new DaemonThreadFactory("onebot-httppost"));
            server.setExecutor(executor);
            server.createContext(path, new Handler());
            server.start();
            Log.info("HTTP POST 上报服务端已启动: " + server.getAddress() + ", path=" + path
                    + ", 签名校验=" + (secret != null));
        } catch (IOException e) {
            throw new IllegalStateException("启动 HTTP POST 服务端失败（端口 " + port + "）: "
                    + e.getMessage(), e);
        }
    }

    public int getPort() {
        return server == null ? port : server.getAddress().getPort();
    }

    @Override
    public void close() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    // ------------------------------------------------------------------
    // 请求处理
    // ------------------------------------------------------------------

    private final class Handler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }

                byte[] body = readFully(exchange.getRequestBody());
                if (secret != null) {
                    String signature = exchange.getRequestHeaders().getFirst("X-Signature");
                    if (!SignatureVerifier.verify(secret, body, signature)) {
                        Log.warn("HTTP POST 上报签名校验失败，来自 " + exchange.getRemoteAddress());
                        exchange.sendResponseHeaders(403, -1);
                        return;
                    }
                }

                OneBotEvent event;
                try {
                    event = EventParser.parse(new String(body, UTF_8));
                } catch (RuntimeException e) {
                    Log.error("HTTP POST 上报内容无法解析", e);
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }

                if (apiSupplier != null) {
                    try {
                        event.setApi(apiSupplier.get());
                    } catch (RuntimeException e) {
                        Log.warn("获取 OneBotApi 失败: " + e.getMessage());
                    }
                }

                QuickOperation operation = null;
                if (quickOperationHandler != null) {
                    try {
                        operation = quickOperationHandler.handle(event);
                    } catch (RuntimeException e) {
                        Log.error("快速操作处理器抛出异常", e);
                    }
                }

                if (eventBus != null) {
                    eventBus.dispatch(event);
                }

                if (operation == null || operation.isEmpty()) {
                    exchange.sendResponseHeaders(NO_RESPONSE, -1);
                    return;
                }

                JsonObject responseJson = operation.toJson();
                byte[] responseBody = responseJson.toString().getBytes(UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(200, responseBody.length);
                OutputStream output = exchange.getResponseBody();
                try {
                    output.write(responseBody);
                    output.flush();
                } finally {
                    output.close();
                }
            } catch (IOException e) {
                Log.warn("处理 HTTP POST 上报时 IO 异常: " + e.getMessage());
            } catch (RuntimeException e) {
                Log.error("处理 HTTP POST 上报时发生未预期错误", e);
                try {
                    exchange.sendResponseHeaders(500, -1);
                } catch (IOException ignored) {
                    // ignore
                }
            } finally {
                exchange.close();
            }
        }
    }

    private static byte[] readFully(InputStream input) throws IOException {
        if (input == null) {
            return new byte[0];
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        try {
            while ((read = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
        } finally {
            input.close();
        }
        return buffer.toByteArray();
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

    /** 延迟获取可用的 OneBotApi。 */
    public interface ApiSupplier {

        OneBotApi get();
    }

    // ------------------------------------------------------------------
    // 建造者
    // ------------------------------------------------------------------

    public static final class Builder {

        private String host;
        private int port = 6800;
        private String path = "/";
        private String secret;
        private EventBus eventBus;
        private ApiSupplier apiSupplier;
        private QuickOperationHandler quickOperationHandler;

        public Builder() {
        }

        public Builder host(String value) {
            this.host = value;
            return this;
        }

        public Builder port(int value) {
            this.port = value;
            return this;
        }

        public Builder path(String value) {
            this.path = value == null || value.isEmpty() ? "/" : value;
            return this;
        }

        public Builder secret(String value) {
            this.secret = value == null || value.isEmpty() ? null : value;
            return this;
        }

        public Builder eventBus(EventBus bus) {
            this.eventBus = bus;
            return this;
        }

        public Builder apiSupplier(ApiSupplier supplier) {
            this.apiSupplier = supplier;
            return this;
        }

        public Builder quickOperationHandler(QuickOperationHandler handler) {
            this.quickOperationHandler = handler;
            return this;
        }

        public HttpPostServer build() {
            return new HttpPostServer(this);
        }
    }
}
