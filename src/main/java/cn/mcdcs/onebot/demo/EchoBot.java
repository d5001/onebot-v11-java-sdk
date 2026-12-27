package cn.mcdcs.onebot.demo;

import java.util.concurrent.TimeUnit;

import cn.mcdcs.onebot.Bot;
import cn.mcdcs.onebot.event.GroupMessageEvent;
import cn.mcdcs.onebot.event.PrivateMessageEvent;
import cn.mcdcs.onebot.event.RequestEvent;
import cn.mcdcs.onebot.model.LoginInfo;

/**
 * 最小可运行示例：回声机器人。
 *
 * <p>默认连接本地 OneBot 实现的正向 HTTP（5700）与正向 WebSocket（6700）。
 * 如果你的实现只开了反向 WebSocket，把 {@code .wsForward(...)} 换成
 * {@code .reverseWs(6701)} 即可（本库监听 6701，由 OneBot 主动连过来）。</p>
 *
 * <p>运行：</p>
 * <pre>
 * mvn -q exec:java -Dexec.mainClass=cn.mcdcs.onebot.demo.EchoBot
 * </pre>
 */
public final class EchoBot {

    private EchoBot() {
    }

    public static void main(String[] args) throws Exception {
        Bot bot = Bot.builder()
                .http("http://127.0.0.1:5700")
                .wsForward("ws://127.0.0.1:6700")
                // .reverseWs(6701)                 // 反向 WebSocket：由 OneBot 连过来
                // .reverseHttp(6800)               // 反向 HTTP：接收事件上报
                // .accessToken("your-token")       // 需要鉴权时填
                .build();

        bot.on(PrivateMessageEvent.class, event ->
                event.reply("收到私聊：" + event.getPlainText()));

        bot.on(GroupMessageEvent.class, event -> {
            String text = event.getPlainText().trim();

            if (text.startsWith("#echo ")) {
                event.reply(text.substring("#echo ".length()));
            } else if ("#ping".equals(text)) {
                event.reply("pong");
            } else if ("#whoami".equals(text)) {
                event.reply(event.getSender() == null
                        ? "不知道你是谁"
                        : "你是 " + event.getSender().getDisplayName());
            }
        });

        bot.on(RequestEvent.class, event -> System.out.println("收到请求事件: " + event));

        bot.start();

        LoginInfo login = bot.api().getLoginInfo();
        System.out.println("机器人已登录: " + login.getNickname() + " (" + login.getUserId() + ")");

        Runtime.getRuntime().addShutdownHook(new Thread(bot::close));
        bot.join();
        TimeUnit.SECONDS.sleep(1L);
    }
}
