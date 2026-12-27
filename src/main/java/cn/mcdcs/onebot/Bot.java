package cn.mcdcs.onebot;

import java.io.Closeable;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.api.impl.HttpApiClient;
import cn.mcdcs.onebot.api.impl.WsApiClient;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.Filter;
import cn.mcdcs.onebot.event.OneBotEvent;
import cn.mcdcs.onebot.internal.Log;
import cn.mcdcs.onebot.server.WsReverseServer;

/**
 * 统一的机器人门面：把事件分发器和一到多个传输后端装配在一起。
 *
 * <pre>{@code
 * Bot bot = Bot.builder()
 *         .http("http://127.0.0.1:5700")
 *         .wsForward("ws://127.0.0.1:6700")
 *         .accessToken("token")
 *         .build();
 *
 * bot.on(GroupMessageEvent.class, e -> e.reply("pong"));
 * bot.start();
 * }</pre>
 */
public final class Bot implements AutoCloseable {

    private final EventBus eventBus;
    private final List<OneBotApi> apis;
    private final List<Runnable> starters;
    private final List<Closeable> resources;
    private final ExecutorService ownedExecutor;
    private final CountDownLatch stopLatch = new CountDownLatch(1);

    private volatile boolean started;
    private volatile boolean closed;

    Bot(EventBus eventBus, List<OneBotApi> apis, List<Runnable> starters,
        List<Closeable> resources, ExecutorService ownedExecutor) {
        this.eventBus = eventBus;
        this.apis = apis;
        this.starters = starters;
        this.resources = resources;
        this.ownedExecutor = ownedExecutor;
    }

    public static BotBuilder builder() {
        return new BotBuilder();
    }

    // ------------------------------------------------------------------
    // 事件
    // ------------------------------------------------------------------

    public EventBus events() {
        return eventBus;
    }

    public Bot on(Consumer<OneBotEvent> handler) {
        eventBus.on(handler);
        return this;
    }

    public <T extends OneBotEvent> Bot on(Class<T> type, Consumer<T> handler) {
        eventBus.on(type, handler);
        return this;
    }

    public <T extends OneBotEvent> Bot on(Class<T> type, Filter filter, Consumer<T> handler) {
        eventBus.on(type, filter, handler);
        return this;
    }

    // ------------------------------------------------------------------
    // API
    // ------------------------------------------------------------------

    /**
     * 返回当前可用的 API 后端；都不可用时返回第一个配置的后端（调用时才会报错）。
     */
    public OneBotApi api() {
        for (OneBotApi api : apis) {
            if (isAvailable(api)) {
                return api;
            }
        }
        return apis.isEmpty() ? null : apis.get(0);
    }

    /** 按类型取后端，没有配置时返回 {@code null}。 */
    @SuppressWarnings("unchecked")
    public <T> T api(Class<T> type) {
        for (OneBotApi api : apis) {
            if (type.isInstance(api)) {
                return (T) api;
            }
        }
        return null;
    }

    public List<OneBotApi> apis() {
        return Collections.unmodifiableList(apis);
    }

    private static boolean isAvailable(OneBotApi api) {
        if (api instanceof WsApiClient) {
            return ((WsApiClient) api).isOpen();
        }
        if (api instanceof WsReverseServer) {
            return ((WsReverseServer) api).hasApiConnection();
        }
        return api instanceof HttpApiClient;
    }

    // ------------------------------------------------------------------
    // 生命周期
    // ------------------------------------------------------------------

    public Bot start() {
        if (started) {
            return this;
        }
        started = true;
        for (Runnable starter : starters) {
            try {
                starter.run();
            } catch (RuntimeException e) {
                Log.error("启动传输后端失败", e);
                throw e;
            }
        }
        Log.info("Bot 已启动，共 " + apis.size() + " 个传输后端");
        return this;
    }

    public boolean isStarted() {
        return started;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (int i = resources.size() - 1; i >= 0; i--) {
            try {
                resources.get(i).close();
            } catch (Exception e) {
                Log.warn("关闭资源失败: " + e.getMessage());
            }
        }
        if (ownedExecutor != null) {
            ownedExecutor.shutdownNow();
        }
        stopLatch.countDown();
        Log.info("Bot 已关闭");
    }

    /** 阻塞当前线程直到 {@link #close()} 被调用，示例程序的 main 里常用。 */
    public void join() {
        try {
            stopLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    static ExecutorService newDispatchExecutor() {
        return Executors.newFixedThreadPool(
                Math.max(2, Runtime.getRuntime().availableProcessors()),
                new DaemonThreadFactory("onebot-dispatch"));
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
}
