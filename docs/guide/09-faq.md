# 常见问题

## 一个 Bot 实例能连多个账号吗

能。反向 WebSocket 模式下，多个 OneBot 实现可以用不同的 `X-Self-ID` 连到同一个端口：

```java
Bot bot = Bot.builder().reverseWs(6701).build();
bot.start();

WsReverseServer server = bot.api(WsReverseServer.class);

OneBotApi accountA = server.api(10001000L);
OneBotApi accountB = server.api(20002000L);

accountA.sendGroupMsg(123456L, "来自 A");
accountB.sendGroupMsg(123456L, "来自 B");
```

正向模式也可以起多个 `Bot` 实例，或者多个 `HttpApiClient`。

## 事件里的 `getApi()` 是哪个后端

事件由哪个后端收到，就注入哪个后端：

- 正向 WS 收到 → `WsApiClient`
- 反向 WS 收到 → 那条连接对应的 `ReverseApiConnection`（多账号不会串号）
- HTTP POST 收到 → `Bot.api()` 选出的可用后端

所以多账号场景下，`event.getApi()` 天然指向正确账号，不用手动指定。

## 为什么异步调用拿不到 message_id

协议规定：异步调用的响应 `status` 为 `async`，`data` 永远为 `null`。本库据此返回 `-1`。想拿 ID 就用同步调用。

## 发送太快被风控怎么办

用限速调用，让 OneBot 侧排队：

```java
api.callRateLimited("send_group_msg", params);
```

或者自己在业务层加间隔：

```java
Thread.sleep(500L);
```

各实现的限速间隔不同，go-cqhttp 的 `api.rate_limit_interval` 默认 500ms。

## 支持 WebSocket 断线重连吗

正向 WebSocket 支持，自动重连，指数退避 1s→30s。

反向 WebSocket 由 OneBot 负责重连（协议要求实现不断尝试重连），本库只需保持服务端在监听。

## 连接断了，挂起的请求会怎样

立即以 `TransportException` 结束，不会一直挂到超时。这由 `failAllPending` 保证，且写线程池里没有泄漏。

## 能在 Spring Boot 里用吗

能。把 `Bot` 声明成 Bean，用 `@PostConstruct` 启动、`@PreDestroy` 关闭：

```java
@Configuration
public class BotConfig {

    private Bot bot;

    @PostConstruct
    public void init() {
        bot = Bot.builder()
                .reverseWs(6701)
                .accessToken("token")
                .build();
        bot.on(GroupMessageEvent.class, event -> {
            if ("#ping".equals(event.getPlainText().trim())) {
                event.reply("pong");
            }
        });
        bot.start();
    }

    @Bean
    public OneBotApi oneBotApi() {
        return bot.api();
    }

    @PreDestroy
    public void destroy() {
        bot.close();
    }
}
```

注意 `Bot.close()` 会关掉内部的线程池，容器重启时不会有残留线程。

## 为什么类名都叫 `XxxEvent` 而不是 `XxxMessage`

为了和协议字段对齐：`post_type=message` 对应 `MessageEvent`，`post_type=notice` 对应 `NoticeEvent`，而不是按「聊天消息」这一狭义理解命名。

## 消息段为什么继承 `AbstractList`

为了能直接当集合用：

```java
message.add(MessageSegment.text("a"));
message.addAll(other);
message.get(0);
for (MessageSegment s : message) { ... }
```

同时序列化时仍输出为数组，符合协议。

## `Message.isEmpty()` 和 `isBlank()` 的区别

- `isEmpty()`：没有任何消息段
- `isBlank()`：没有消息段，或者只有空白文本段

判断「这条消息有没有实质内容」用 `isBlank()`。

## 能只依赖 HTTP 吗

能，但只能调接口、收不到事件。需要在 `pom.xml` 里排除 WebSocket 依赖：

```xml
<dependency>
    <groupId>cn.mcdcs.onebot</groupId>
    <artifactId>onebot11-java</artifactId>
    <version>1.0.0</version>
    <exclusions>
        <exclusion>
            <groupId>org.java-websocket</groupId>
            <artifactId>Java-WebSocket</artifactId>
        </exclusion>
    </exclusions>
</dependency>
```

注意：`WsReverseServer` 与 `WsApiClient` 会因为缺类而无法加载，只要不碰它们就没事。

## 日志能换成 SLF4J 吗

本库自身用 `java.util.logging`，不绑定任何门面。调整级别：

```java
Logger.getLogger("cn.mcdcs.onebot").setLevel(Level.WARNING);
```

Java-WebSocket 用的是 SLF4J，加个 binding 即可（`slf4j-simple`、`logback-classic` 等）。

## 事件字段为什么会缺

协议明确写了 `sender` 等字段是「尽最大努力提供」的，缓存过期或数据不全时会缺。本库所有可选数值字段用包装类型，缺失时返回 `null`，不会抛 NPE：

```java
MessageSender sender = event.getSender();
if (sender != null && sender.getAge() != null) {
    System.out.println("年龄 " + sender.getAge());
}
```

需要实现私有的字段时，从原始 JSON 取：

```java
JsonObject raw = event.getRaw();
if (raw.has("some_impl_field")) {
    System.out.println(raw.get("some_impl_field").getAsString());
}
```

## 支持 OneBot v12 吗

不支持。v12 的协议结构差异较大（事件模型、消息段、鉴权都变了），需要另做适配层。

## 怎么升级 Java 版本

改 `pom.xml` 的 `maven.compiler.source/target` 即可，源码没有用到 Java 8 之后才有的语法，因此升到 11/17/21 无需改代码。详见 [Java 8 兼容](../development/07-compat.md)。
