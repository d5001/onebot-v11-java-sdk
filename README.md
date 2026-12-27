# onebot11-java

Java 8+ 的 [OneBot v11](https://github.com/botuniverse/onebot-11) 标准协议 SDK。

覆盖协议的全部四种通信方式、全部公开 API、隐藏 API、全部消息段与事件类型。核心设计是**一个抽象方法 + 一堆 default 方法**：任何传输层只要实现 `call(action, params, options)` 一个方法，就自动拥有 45 个强类型接口。

```java
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")        // 调接口走正向 HTTP
        .wsForward("ws://127.0.0.1:6700")     // 收事件走正向 WebSocket
        .build();

bot.on(GroupMessageEvent.class, e -> {
    if ("#ping".equals(e.getPlainText())) {
        e.reply("pong");                       // 事件自带 api，一行回消息
    }
});

bot.start();
```

## 特性

- **Java 8 起**：`source/target 1.8`，animal-sniffer 校验，不使用任何 Java 9+ API
- **四种通信方式全支持**：正向 HTTP、HTTP POST 上报、正向 WebSocket、反向 WebSocket
- **强类型**：45 个 API 方法、18 种事件类型、23 种消息段，全部有对应类和常量
- **消息双格式**：CQ 码 ↔ 消息段数组无损互转，转义规则严格按协议实现
- **开箱即用**：`e.reply(...)`、`e.mute(...)`、`e.approve()` 这类便捷方法开箱可用
- **健壮**：事件处理器异常隔离、WebSocket 自动重连、echo 并发配对、原始 JSON 兜底
- **依赖极少**：只有 Gson 与 Java-WebSocket

## 安装

### Maven

```xml
<dependency>
    <groupId>cn.mcdcs.onebot</groupId>
    <artifactId>onebot11-java</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Gradle

```groovy
implementation 'cn.mcdcs.onebot:onebot11-java:1.0.0'
```

### 依赖说明

| 依赖 | 用途 | 是否必需 |
| --- | --- | --- |
| `com.google.code.gson:gson:2.10.1` | JSON 序列化 | 必需 |
| `org.java-websocket:Java-WebSocket:1.5.6` | WebSocket 客户端与服务端 | 只需 HTTP 时可排除 |
| `org.slf4j:slf4j-api` | Java-WebSocket 的日志门面 | 传递依赖，建议自行加 binding |

Java-WebSocket 会传递 `slf4j-api`。没有加 binding 时启动会打印一条 `No SLF4J providers were found` 提示，功能不受影响；想消掉提示就加 `slf4j-simple` 或 `logback-classic`。

## 四种通信方式怎么选

| 方式 | 谁主动 | 适合场景 | 配置方法 |
| --- | --- | --- | --- |
| 正向 HTTP | 本库 → OneBot | 只需要调接口，不需要实时收事件 | `.http("http://host:5700")` |
| 正向 WebSocket | 本库 → OneBot | 本库能访问到 OneBot 的端口，收发都要 | `.wsForward("ws://host:6700")` |
| 反向 WebSocket | OneBot → 本库 | **最常见**：本库在公网/容器里，OneBot 在别处 | `.reverseWs(6701)` |
| 反向 HTTP | OneBot → 本库 | 只想收事件，用快速操作回复 | `.reverseHttp(6800)` |

最常见的组合是「反向 WebSocket 一把梭」：

```java
Bot bot = Bot.builder()
        .reverseWs(6701)                      // 本库监听 6701
        .accessToken("your-token")
        .build();
```

对应 OneBot 实现侧（以 go-cqhttp / NapCat 风格配置为例）：

```yaml
# 反向 WebSocket
ws_reverse:
  enable: true
  url: "ws://你的服务器IP:6701/"
  access_token: "your-token"
  # 推荐用 Universal 客户端，一条连接同时收发
  use_universal_client: true
```

## 快速上手

```java
import cn.mcdcs.onebot.Bot;
import cn.mcdcs.onebot.event.GroupMessageEvent;
import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageSegment;

public class Demo {
    public static void main(String[] args) {
        Bot bot = Bot.builder().reverseWs(6701).build();

        // 关键词回复
        bot.on(GroupMessageEvent.class, e -> {
            if (e.getPlainText().trim().equals("#菜单")) {
                e.reply("可用指令：#ping / #菜单 / #图片");
            }
        });

        // 发富文本：@发送者 + 文字 + 图片
        bot.on(GroupMessageEvent.class, e -> {
            if (e.getPlainText().trim().equals("#图片")) {
                e.reply(Message.of(
                        MessageSegment.at(e.getUserId()),
                        MessageSegment.text(" 给你一张图"),
                        MessageSegment.image("https://example.com/a.png")));
            }
        });

        bot.start();
        bot.join();
    }
}
```

## 常用操作速查

```java
OneBotApi api = bot.api();

api.sendGroupMsg(123456L, "你好");                       // 发群消息
api.sendPrivateMsg(10001000L, "你好");                   // 发私聊
api.sendGroupMsg(123456L, Message.of(                     // 富文本
        MessageSegment.reply(messageId),
        MessageSegment.at(10001000L),
        MessageSegment.text(" 收到")));
api.deleteMsg(messageId);                                 // 撤回
api.setGroupBan(123456L, 10001000L, 600L);                // 禁言 10 分钟
api.setGroupKick(123456L, 10001000L);                     // 踢人
api.setGroupCard(123456L, 10001000L, "新名片");            // 改名片
api.getGroupMemberList(123456L);                          // 群成员列表
api.getFriendList();                                      // 好友列表
api.getStatus();                                          // 运行状态
```

事件的便捷方法：

```java
bot.on(GroupMessageEvent.class, e -> {
    e.reply("普通回复");
    e.replyAt("带 @ 的回复");
    e.recall();                 // 撤回这条
    e.mute(60L);                // 禁言发送者 60 秒
    e.kick();                   // 踢掉发送者
});

bot.on(FriendRequestEvent.class, e -> e.approve("备注"));
bot.on(GroupRequestEvent.class, e -> e.reject("本群不开放"));
```

## 自定义传输层

只有需要对接协议之外的东西时才用得上，实现一个方法即可：

```java
public class MyTransport implements OneBotApi {
    @Override
    public OneBotResponse call(String action, JsonObject params, CallOptions options) {
        // 把 action / params 发给你自己的通道
        // 把回来的 JSON 交给 OneBotResponse.parse(...)
        return OneBotResponse.parse(sendAndReceive(action, params));
    }
}

OneBotApi api = new MyTransport();
api.sendGroupMsg(123456L, "这样就有了全部 45 个方法");
```

## 文档

- [教学文档](docs/guide/01-quickstart.md) — 从零接入，面向使用者
- [开发文档](docs/development/01-architecture.md) — 架构与扩展，面向维护者
- [示例索引](docs/examples.md) — 可运行示例一览

## 兼容性

- Java 8 / 11 / 17 / 21 均通过编译与测试
- 字节码版本 `major version: 52`（Java 8）
- `mvn verify` 会跑 animal-sniffer 校验，确保没有误用 Java 9+ API

## 许可

MIT
