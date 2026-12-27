package cn.mcdcs.onebot;

import java.io.Closeable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.api.impl.HttpApiClient;
import cn.mcdcs.onebot.api.impl.WsApiClient;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.OneBotEvent;
import cn.mcdcs.onebot.server.HttpPostServer;
import cn.mcdcs.onebot.server.QuickOperationHandler;
import cn.mcdcs.onebot.server.WsReverseServer;

/**
 * {@link Bot} 的建造者。
 *
 * <p>四种通信方式可以自由组合，例如「用 HTTP 调接口 + 用正向 WebSocket 收事件」，
 * 或者「用反向 WebSocket 同时收发」。</p>
 */
public final class BotBuilder {

    private static final long DEFAULT_TIMEOUT_MILLIS = 15000L;

    // 正向 HTTP
    private String httpBaseUrl;
    private String httpToken;

    // 正向 WebSocket
    private String wsApiUrl;
    private String wsEventUrl;
    private String wsUniversalUrl;
    private String wsToken;

    // 反向 WebSocket
    private boolean reverseWsEnabled;
    private String reverseWsHost;
    private int reverseWsPort = 6700;
    private String reverseWsToken;

    // 反向 HTTP（HTTP POST）
    private boolean reverseHttpEnabled;
    private String reverseHttpHost;
    private int reverseHttpPort = 6800;
    private String reverseHttpPath = "/";
    private String reverseHttpSecret;

    private String accessToken;
    private long timeoutMillis = DEFAULT_TIMEOUT_MILLIS;
    private Executor dispatchExecutor;
    private boolean asyncDispatch = true;
    private QuickOperationHandler quickOperationHandler;
    private final List<Consumer<EventBus>> eventConfigurers =
            new ArrayList<Consumer<EventBus>>();

    BotBuilder() {
    }

    // ------------------------------------------------------------------
    // 正向 HTTP
    // ------------------------------------------------------------------

    /** 用正向 HTTP 调用接口，例如 {@code http://127.0.0.1:5700}。 */
    public BotBuilder http(String baseUrl) {
        return http(baseUrl, null);
    }

    public BotBuilder http(String baseUrl, String token) {
        this.httpBaseUrl = baseUrl;
        this.httpToken = token;
        return this;
    }

    // ------------------------------------------------------------------
    // 正向 WebSocket
    // ------------------------------------------------------------------

    /**
     * 正向 WebSocket。地址以 {@code /api} 结尾时只作 API 通道，以 {@code /event}
     * 结尾时只作事件通道，其它情况（如 {@code ws://host:6700/}）按 Universal 处理。
     */
    public BotBuilder wsForward(String url) {
        if (url == null) {
            return this;
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/api")) {
            this.wsApiUrl = trimmed;
        } else if (trimmed.endsWith("/event")) {
            this.wsEventUrl = trimmed;
        } else {
            this.wsUniversalUrl = trimmed;
        }
        return this;
    }

    public BotBuilder wsForwardApi(String url) {
        this.wsApiUrl = url;
        return this;
    }

    public BotBuilder wsForwardEvent(String url) {
        this.wsEventUrl = url;
        return this;
    }

    public BotBuilder wsForwardUniversal(String url) {
        this.wsUniversalUrl = url;
        return this;
    }

    /** 正向 WebSocket 的 access token，独立于 {@link #accessToken(String)}。 */
    public BotBuilder wsToken(String token) {
        this.wsToken = token;
        return this;
    }

    // ------------------------------------------------------------------
    // 反向 WebSocket
    // ------------------------------------------------------------------

    /** 在指定端口起 WS 服务端，等 OneBot 连进来（最常见的部署方式）。 */
    public BotBuilder reverseWs(int port) {
        this.reverseWsEnabled = true;
        this.reverseWsPort = port;
        return this;
    }

    public BotBuilder reverseWs(String host, int port, String token) {
        this.reverseWsEnabled = true;
        this.reverseWsHost = host;
        this.reverseWsPort = port;
        this.reverseWsToken = token;
        return this;
    }

    // ------------------------------------------------------------------
    // 反向 HTTP（HTTP POST）
    // ------------------------------------------------------------------

    /** 在指定端口起 HTTP 服务端，接收 OneBot 的事件上报。 */
    public BotBuilder reverseHttp(int port) {
        this.reverseHttpEnabled = true;
        this.reverseHttpPort = port;
        return this;
    }

    public BotBuilder reverseHttp(int port, String secret) {
        this.reverseHttpEnabled = true;
        this.reverseHttpPort = port;
        this.reverseHttpSecret = secret;
        return this;
    }

    public BotBuilder reverseHttp(String host, int port, String path, String secret) {
        this.reverseHttpEnabled = true;
        this.reverseHttpHost = host;
        this.reverseHttpPort = port;
        this.reverseHttpPath = path;
        this.reverseHttpSecret = secret;
        return this;
    }

    // ------------------------------------------------------------------
    // 通用
    // ------------------------------------------------------------------

    /** 正向 HTTP 与正向 WebSocket 共用的 access token。 */
    public BotBuilder accessToken(String token) {
        this.accessToken = token;
        return this;
    }

    public BotBuilder timeout(long millis) {
        this.timeoutMillis = millis > 0 ? millis : DEFAULT_TIMEOUT_MILLIS;
        return this;
    }

    /** 自定义事件分发的线程池；不设置时由本库创建并在 {@code close()} 时关闭。 */
    public BotBuilder dispatchExecutor(Executor executor) {
        this.dispatchExecutor = executor;
        return this;
    }

    /** 是否异步分发事件，默认 {@code true}；设为 {@code false} 可在 IO 线程同步处理（便于调试）。 */
    public BotBuilder asyncDispatch(boolean value) {
        this.asyncDispatch = value;
        return this;
    }

    /** 处理 HTTP POST 上报时要返回的快速操作。 */
    public BotBuilder quickOperationHandler(QuickOperationHandler handler) {
        this.quickOperationHandler = handler;
        return this;
    }

    public BotBuilder on(Consumer<OneBotEvent> handler) {
        eventConfigurers.add(bus -> bus.on(handler));
        return this;
    }

    public <T extends OneBotEvent> BotBuilder on(Class<T> type, Consumer<T> handler) {
        eventConfigurers.add(bus -> bus.on(type, handler));
        return this;
    }

    // ------------------------------------------------------------------
    // 构建
    // ------------------------------------------------------------------

    public Bot build() {
        final AtomicReference<Bot> botReference = new AtomicReference<Bot>();

        ExecutorService ownedExecutor = null;
        Executor executor;
        if (!asyncDispatch) {
            executor = null;
        } else if (dispatchExecutor != null) {
            executor = dispatchExecutor;
        } else {
            ownedExecutor = Bot.newDispatchExecutor();
            executor = ownedExecutor;
        }

        EventBus eventBus = new EventBus(executor);
        for (Consumer<EventBus> configurer : eventConfigurers) {
            configurer.accept(eventBus);
        }

        List<OneBotApi> apis = new ArrayList<OneBotApi>();
        List<Runnable> starters = new ArrayList<Runnable>();
        List<Closeable> resources = new ArrayList<Closeable>();

        // 1) 正向 HTTP
        if (httpBaseUrl != null) {
            apis.add(new HttpApiClient(httpBaseUrl,
                    httpToken != null ? httpToken : accessToken, timeoutMillis));
        }

        // 2) 正向 WebSocket
        if (wsUniversalUrl != null || wsApiUrl != null || wsEventUrl != null) {
            final WsApiClient client = WsApiClient.builder()
                    .api(wsApiUrl)
                    .event(wsEventUrl)
                    .universal(wsUniversalUrl)
                    .accessToken(wsToken != null ? wsToken : accessToken)
                    .eventBus(eventBus)
                    .timeout(timeoutMillis)
                    .build();
            apis.add(client);
            starters.add(new Runnable() {
                @Override
                public void run() {
                    client.start();
                }
            });
            resources.add(new Closeable() {
                @Override
                public void close() {
                    client.close();
                }
            });
        }

        // 3) 反向 WebSocket
        if (reverseWsEnabled) {
            final WsReverseServer server = new WsReverseServer(reverseWsHost, reverseWsPort,
                    reverseWsToken != null ? reverseWsToken : accessToken, eventBus, timeoutMillis);
            apis.add(server);
            starters.add(new Runnable() {
                @Override
                public void run() {
                    server.start();
                }
            });
            resources.add(new Closeable() {
                @Override
                public void close() {
                    server.close();
                }
            });
        }

        // 4) 反向 HTTP
        if (reverseHttpEnabled) {
            final HttpPostServer server = HttpPostServer.builder()
                    .host(reverseHttpHost)
                    .port(reverseHttpPort)
                    .path(reverseHttpPath)
                    .secret(reverseHttpSecret)
                    .eventBus(eventBus)
                    .quickOperationHandler(quickOperationHandler)
                    .apiSupplier(new HttpPostServer.ApiSupplier() {
                        @Override
                        public OneBotApi get() {
                            Bot bot = botReference.get();
                            return bot == null ? null : bot.api();
                        }
                    })
                    .build();
            starters.add(new Runnable() {
                @Override
                public void run() {
                    server.start();
                }
            });
            resources.add(new Closeable() {
                @Override
                public void close() {
                    server.close();
                }
            });
        }

        if (apis.isEmpty() && !reverseHttpEnabled) {
            throw new IllegalStateException("至少需要配置一种通信方式："
                    + "http / wsForward / reverseWs / reverseHttp");
        }

        Bot bot = new Bot(eventBus, apis, starters, resources, ownedExecutor);
        botReference.set(bot);
        return bot;
    }
}
