# 通信方式怎么选

OneBot v11 定义了四种通信方式。本库全部支持，可以单独用，也可以组合用。

## 一张表看清区别

| 方式 | 谁发起连接 | 能调接口 | 能收事件 | 典型场景 |
| --- | --- | --- | --- | --- |
| 正向 HTTP | 本库 → OneBot | ✅ | ❌ | 定时推送、后台任务发通知 |
| HTTP POST（反向 HTTP） | OneBot → 本库 | ❌ | ✅ | 轻量接收，配快速操作回复 |
| 正向 WebSocket | 本库 → OneBot | ✅ | ✅ | 本库与 OneBot 同机/同网 |
| 反向 WebSocket | OneBot → 本库 | ✅ | ✅ | **本库在公网、容器、内网穿透后面** |

## 正向 HTTP

OneBot 启动一个 HTTP 服务端，监听 `/:action`。本库把参数 POST 过去。

```java
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")
        .accessToken("token")            // 可选
        .build();

bot.api().sendGroupMsg(123456L, "来自 HTTP");
```

OneBot 侧配置（go-cqhttp 风格）：

```yaml
http:
  enable: true
  host: 0.0.0.0
  port: 5700
  access_token: "token"
```

特点：简单、无状态，但**没有事件推送**，也不能主动接收消息。

## HTTP POST（反向 HTTP）

OneBot 把事件 POST 到你指定的地址。本库需要起一个 HTTP 服务端。

```java
Bot bot = Bot.builder()
        .reverseHttp(6800)               // 本库监听 6800
        .reverseHttp(6800, "my-secret")  // 带签名校验
        .build();

bot.on(GroupMessageEvent.class, event -> {
    System.out.println(event.getPlainText());
});
```

OneBot 侧配置：

```yaml
http_post:
  enable: true
  url: "http://你的服务器IP:6800/"
  secret: "my-secret"                # 配了就校验 X-Signature
```

特点：单向。想在事件里**回复消息**，必须再配一个 API 通道：

```java
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")   // 提供 API 能力
        .reverseHttp(6800, "my-secret") // 接收事件
        .accessToken("token")
        .build();
```

这样事件里的 `event.reply(...)` 才会走 HTTP 把消息发出去。如果只配了 `reverseHttp`，`reply` 会抛异常并提示「该事件没有关联可用的 OneBotApi」。

另一种回复方式是**快速操作**，不需要额外 API 通道，见 [快速操作](06-quick-operation.md)。

## 正向 WebSocket

OneBot 启动 WS 服务端，本库连过去。三个路径含义不同：

| 路径 | 作用 |
| --- | --- |
| `/api` | 只能调接口 |
| `/event` | 只能收事件 |
| `/` | 两者都能（Universal） |

```java
// Universal：一条连接全搞定（推荐）
Bot bot = Bot.builder()
        .wsForward("ws://127.0.0.1:6700/")
        .build();

// 分离：api 与 event 各一条
Bot bot = Bot.builder()
        .wsForwardApi("ws://127.0.0.1:6700/api")
        .wsForwardEvent("ws://127.0.0.1:6700/event")
        .build();
```

`wsForward(url)` 会按 URL 后缀自动判断：

```java
wsForward("ws://host:6700/api")     // → API 通道
wsForward("ws://host:6700/event")   // → 事件通道
wsForward("ws://host:6700/")        // → Universal
```

断线会自动重连，间隔 1s、2s、4s… 上限 30 秒。

## 反向 WebSocket（最常用）

本库起 WS 服务端，OneBot 主动连过来。适合本库在容器里、在内网穿透后面、或者你不想暴露 OneBot 的端口。

```java
Bot bot = Bot.builder()
        .reverseWs(6701)
        .accessToken("token")
        .build();
```

OneBot 侧配置：

```yaml
ws_reverse:
  enable: true
  url: "ws://你的服务器IP:6701/"
  access_token: "token"
  use_universal_client: true        # 一条连接同时收发，推荐
```

`use_universal_client: false` 时 OneBot 会建两条连接（一条 `X-Client-Role: API`，一条 `Event`），本库会自动识别角色并分别使用，无需额外配置。

### 多账号

OneBot 侧会用不同的 `X-Self-ID` 连进来，本库按 selfId 建立索引：

```java
Bot bot = Bot.builder().reverseWs(6701).build();
bot.start();

// 等连接就绪后
WsReverseServer server = bot.api(WsReverseServer.class);

long selfId = 10001000L;
OneBotApi apiOfThatAccount = server.api(selfId);
apiOfThatAccount.sendGroupMsg(123456L, "我是 10001000");
```

注意 `server.api(selfId)` 在对应账号尚未连接时返回 `null`。

## 组合使用

四种方式可以任意组合，`bot.api()` 按「HTTP → 正向 WS → 反向 WS」的顺序挑选当前可用的后端：

```java
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")     // 优先用它调接口
        .wsForward("ws://127.0.0.1:6700")  // 用它收事件
        .reverseWs(6701)                   // 同时开启反向 WS 作为备用
        .build();
```

想精确拿某个后端：

```java
HttpApiClient http = bot.api(HttpApiClient.class);
WsApiClient ws = bot.api(WsApiClient.class);
WsReverseServer reverse = bot.api(WsReverseServer.class);
```

## 选择建议

- 本库与 OneBot 在同一台机器 → **正向 WebSocket**
- 本库在服务器、OneBot 在本地/家用机 → **反向 WebSocket**
- 只需要机器人定时发通知，不需要响应消息 → **正向 HTTP**
- 只想收事件，回复靠快速操作 → **反向 HTTP**
- 不确定 → 先试反向 WebSocket，通用性最好
