# 快速开始

目标：5 分钟内让你的 Java 程序连上一个 OneBot 实现，并且能收发消息。

## 1. 准备 OneBot 实现

本库是**客户端 SDK**，你还需要一个 OneBot v11 实现（负责真正登录 QQ 并转发协议）。常见的实现有 NapCat、Lagrange、go-cqhttp 等，任选其一装好并登录成功。

以「反向 WebSocket」为例，在实现侧配置：

```yaml
ws_reverse:
  enable: true
  url: "ws://127.0.0.1:6701/"
  access_token: "your-token"
  use_universal_client: true
```

含义：OneBot 会主动连到 `127.0.0.1:6701`，用一条 Universal 连接同时提供 API 与事件推送。

## 2. 加依赖

Maven：

```xml
<dependency>
    <groupId>cn.mcdcs.onebot</groupId>
    <artifactId>onebot11-java</artifactId>
    <version>1.0.0</version>
</dependency>
```

Gradle：

```groovy
implementation 'cn.mcdcs.onebot:onebot11-java:1.0.0'
```

## 3. 写第一个机器人

```java
import cn.mcdcs.onebot.Bot;
import cn.mcdcs.onebot.event.GroupMessageEvent;

public class FirstBot {
    public static void main(String[] args) {
        Bot bot = Bot.builder()
                .reverseWs(6701)             // 本库监听 6701，等 OneBot 连进来
                .accessToken("your-token")   // 和实现侧配置保持一致
                .build();

        bot.on(GroupMessageEvent.class, event -> {
            System.out.println("收到群 " + event.getGroupId()
                    + " 的消息: " + event.getPlainText());
            if ("#ping".equals(event.getPlainText().trim())) {
                event.reply("pong");
            }
        });

        bot.start();
        bot.join();       // 阻塞主线程，Ctrl+C 结束
    }
}
```

运行后，在群里发 `#ping`，机器人会回 `pong`。

## 4. 换成别的通信方式

如果 OneBot 实现开放的端口你能直接访问，用正向连接更简单：

```java
// 正向 WebSocket（最省事，收发都有）
Bot bot = Bot.builder()
        .wsForward("ws://127.0.0.1:6700")
        .accessToken("your-token")
        .build();
```

```java
// 只要调接口，不需要收事件
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")
        .accessToken("your-token")
        .build();

long id = bot.api().sendGroupMsg(123456L, "部署完成");
```

```java
// 两种方式混用：HTTP 调接口 + WS 收事件
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")
        .wsForwardEvent("ws://127.0.0.1:6700/event")
        .accessToken("your-token")
        .build();
```

## 5. 启动时自检

`start()` 不会阻塞，建议顺手打印一下登录信息，能立刻发现配置问题：

```java
bot.start();

try {
    LoginInfo me = bot.api().getLoginInfo();
    System.out.println("已登录: " + me.getNickname() + " (" + me.getUserId() + ")");
} catch (RuntimeException e) {
    System.err.println("连接失败，检查端口/token/OneBot 侧配置: " + e.getMessage());
}
```

注意：反向 WebSocket 模式下，OneBot 连上来之前调用接口会抛 `TransportException`。如果要等它就绪，可以轮询：

```java
while (true) {
    try {
        bot.api().getLoginInfo();
        break;
    } catch (RuntimeException e) {
        Thread.sleep(500L);
    }
}
```

## 下一步

- 想发图片、@人、合并转发 → [发送消息](03-sending.md)
- 想处理入群申请、撤回、戳一戳 → [接收事件](04-receiving.md)
- 连不上或者收不到事件 → [故障排查](08-troubleshooting.md)
