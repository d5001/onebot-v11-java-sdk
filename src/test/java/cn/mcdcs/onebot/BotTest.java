package cn.mcdcs.onebot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.net.URI;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.api.impl.HttpApiClient;
import cn.mcdcs.onebot.api.impl.WsApiClient;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.core.OneBotResponse;
import cn.mcdcs.onebot.event.EventBus;
import cn.mcdcs.onebot.event.GroupMessageEvent;
import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.server.WsReverseServer;

/**
 * Bot / BotBuilder 装配测试。
 */
class BotTest {

    private Bot bot;

    @AfterEach
    void tearDown() {
        if (bot != null) {
            bot.close();
        }
    }

    @Test
    @DisplayName("未配置任何通信方式时构建失败并给出明确提示")
    void requireAtLeastOneTransport() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> Bot.builder().build());
        assertTrue(exception.getMessage().contains("至少需要配置一种通信方式"));
    }

    @Test
    @DisplayName("只配置 http 时 api() 返回 HttpApiClient")
    void httpOnly() {
        bot = Bot.builder().http("http://127.0.0.1:5700").build();
        assertTrue(bot.api() instanceof HttpApiClient);
        assertEquals(1, bot.apis().size());
    }

    @Test
    @DisplayName("api(Class) 可按类型取后端")
    void apiByType() {
        bot = Bot.builder()
                .http("http://127.0.0.1:5700")
                .wsForward("ws://127.0.0.1:6700")
                .build();
        assertNotNull(bot.api(HttpApiClient.class));
        assertNotNull(bot.api(WsApiClient.class));
        assertEquals(null, bot.api(WsReverseServer.class));
    }

    @Test
    @DisplayName("事件处理器在 build 前注册也会生效")
    void handlersRegisteredBeforeBuild() {
        bot = Bot.builder()
                .http("http://127.0.0.1:5700")
                .asyncDispatch(false)
                .on(GroupMessageEvent.class, event -> event.setFont(777))
                .build();

        GroupMessageEvent event = new GroupMessageEvent();
        event.setGroupId(1L);
        bot.events().dispatch(event);
        assertEquals(777, event.getFont(), "build 前注册的处理器应当收到事件");
    }

    @Test
    @DisplayName("start 可重复调用且幂等")
    void startIsIdempotent() {
        bot = Bot.builder().http("http://127.0.0.1:5700").build();
        bot.start();
        bot.start();
        assertTrue(bot.isStarted());
    }

    @Test
    @DisplayName("close 可重复调用且幂等")
    void closeIsIdempotent() {
        bot = Bot.builder().http("http://127.0.0.1:5700").build();
        bot.start();
        bot.close();
        bot.close();
    }

    @Test
    @DisplayName("自定义分发线程池会被复用")
    void customExecutor() {
        java.util.concurrent.ExecutorService pool =
                java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            bot = Bot.builder()
                    .http("http://127.0.0.1:5700")
                    .dispatchExecutor(pool)
                    .build();
            assertNotNull(bot.api());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("同步分发模式可在当前线程直接处理")
    void syncDispatch() {
        final StringBuilder trace = new StringBuilder();
        bot = Bot.builder()
                .http("http://127.0.0.1:5700")
                .asyncDispatch(false)
                .on(event -> trace.append('x'))
                .build();
        bot.events().dispatch(new GroupMessageEvent());
        assertEquals("x", trace.toString());
    }

    @Test
    @DisplayName("wsForward 按 URL 后缀自动分流")
    void wsForwardAutoDetect() {
        bot = Bot.builder()
                .wsForward("ws://127.0.0.1:6700/api/")
                .build();
        assertEquals(1, bot.apis().size());
        assertTrue(bot.api() instanceof WsApiClient);
    }
}
