# 故障排查

## 连不上

### 正向连接超时

现象：`TransportException: 调用 get_login_info 时网络异常: Connection timed out`

排查顺序：

1. OneBot 实现是否启动？`curl http://127.0.0.1:5700/get_login_info`
2. 端口对不对？go-cqhttp 默认 HTTP 5700、正向 WS 6700
3. 地址里有没有多余的 `/`？`http://host:5700/` 和 `http://host:5700` 都可以，SDK 会规范化
4. 防火墙/安全组是否放行
5. OneBot 配置里 `http.host` 是不是 `127.0.0.1`（只监听本地），改成 `0.0.0.0` 才能被远程访问

### 反向 WebSocket 一直没连上

现象：`TransportException: 没有可用的反向 WebSocket API 连接`

排查：

1. 本库的 `reverseWs(6701)` 端口是否被占用/被防火墙拦
2. OneBot 侧 `url` 是否指向**本库所在机器**的 IP，而不是 `127.0.0.1`
3. OneBot 侧是否开启了 `ws_reverse.enable: true`
4. 看 OneBot 日志里有没有重连失败记录
5. 用 `server.describeConnections()` 打印当前连接：

```java
WsReverseServer server = bot.api(WsReverseServer.class);
System.out.println(server.describeConnections());
```

## 401 / 403

`401 Unauthorized`：没提供 access token，但 OneBot 要求。
`403 Forbidden`：token 不对。

```java
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")
        .accessToken("和 OneBot 配置里完全一致的值")
        .build();
```

常见坑：

- 只配了 `.wsToken(...)`，正向 HTTP 用的还是另一个 token
- 反向模式配的是 `.reverseWs(String host, int port, String token)` 的第三个参数，不是 `.accessToken(...)`（后者也会作为兜底生效，但显式传更清楚）
- token 里有空格或换行，YAML 里被截断

## 收不到事件

1. **只配了 HTTP**：正向 HTTP 不推送事件，必须加 `wsForward` 或 `reverseWs` 或 `reverseHttp`。
2. **HTTP POST 模式的签名不匹配**：OneBot 日志里能看到 403。检查 `secret` 是否一致。
3. **事件格式配置**：OneBot 侧 `event.message_format` 无论 `string` 还是 `array`，本库都能解析，不是问题。
4. **反向 WS 角色不对**：如果 OneBot 配置成 `use_universal_client: false`，会建 `API` 和 `Event` 两条连接。两条本库都能识别，但要确认两条都连上了：

```java
System.out.println(server.describeConnections());
// selfId=10001000, role=API, api=true, event=false, open=true
// selfId=10001000, role=Event, api=false, event=true, open=true
```

5. **处理器注册在 `start()` 之后**：没问题，`EventBus` 支持动态注册。但 `build()` 之后再注册需要走 `bot.on(...)`。
6. **过滤器写错**：比如 `group(123456L)` 里的群号写错，事件根本进不来。先用无过滤器的处理器确认能收到。

## 中文乱码

本库全程 UTF-8。乱码通常出在三个地方：

1. 你的 IDE 编译编码不是 UTF-8 → 设置 `-Dfile.encoding=UTF-8`
2. Maven 未指定 `project.build.sourceEncoding` → 本库 pom 已指定，你自己的项目也要指定
3. OneBot 实现的配置里编码不是 UTF-8

## 消息发不出去

`ApiException: 调用 send_group_msg 失败: status=failed, retcode=...`

`retcode` 的语义由具体实现决定（协议只固化 0 和 1）。常见原因：

- 机器人不在群里
- 被禁言
- 触发风控（内容敏感、发送过快）
- 图片 URL 无法访问（OneBot 侧下载失败）

用 `RetCode.describe(retcode)` 拿到协议层面的解释，其它情况看 OneBot 实现自己的日志。

## 超时

```
TransportException: 调用 send_group_msg 超时（15000ms）
```

调整超时：

```java
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")
        .timeout(30000L)          // 全局
        .build();

// 单次
bot.api().call("send_group_msg", params, CallOptions.timeout(60000L));
```

图片/语音等需要下载的接口本身较慢，建议单独放大超时。

## 事件处理器没执行

1. 类型写错：`on(GroupMessageEvent.class, ...)` 收不到私聊消息
2. 过滤器过严
3. 处理器里有 `return` 提前退出
4. 异步分发时异常被吞掉——看日志里的 `事件处理器抛出异常`

打开 JUL 的 FINE 级别可以看到更多：

```java
java.util.logging.Logger.getLogger("cn.mcdcs.onebot").setLevel(Level.FINE);
```

## 端口被占用

```
启动 HTTP POST 服务端失败（端口 6800）: Address already in use
```

换端口，或者找出占用进程：

```bash
# Windows
netstat -ano | findstr :6800
# Linux
lsof -i :6800
```

## 重连风暴

正向 WS 断开后会按 1s、2s、4s… 重连，上限 30 秒。如果 OneBot 一直不在，日志里会持续出现「WebSocket 将在 Xms 后重连」，这是预期行为。不想看到就把 JUL 级别调到 `WARNING`。

## 拿不到 message_id

异步调用（`callAsync`）或限速调用（`callRateLimited`）按协议返回 `status=async`、`data=null`，此时 `sendXxx` 返回 `-1`。

需要 ID 就用同步调用。

## 反向 HTTP 模式下 reply 报错

```
OneBotException: 该事件没有关联可用的 OneBotApi
```

`reverseHttp` 只是事件通道，不能调接口。加一个 API 通道：

```java
Bot bot = Bot.builder()
        .http("http://127.0.0.1:5700")     // 提供 API 能力
        .reverseHttp(6800)                  // 接收事件
        .build();
```

或者改用快速操作，见 [快速操作](06-quick-operation.md)。

## 还是不行

抓一份原始报文看看，问题通常一目了然：

```java
bot.on(event -> {
    System.out.println(event.getRaw());
});
```

原始 JSON 里能直接看到 OneBot 到底发了什么字段。
