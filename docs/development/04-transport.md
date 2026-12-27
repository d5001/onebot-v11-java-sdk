# 传输层实现

四种通信方式的实现细节。所有传输层都实现同一个 `OneBotApi.call(action, params, options)`，差异只在「怎么把请求送出去、怎么把响应拿回来」。

## 概览

| 实现类 | 角色 | 请求-响应配对方式 |
| --- | --- | --- |
| `HttpApiClient` | HTTP 客户端 | HTTP 本身（一问一答） |
| `WsApiClient` | WS 客户端 | `echo` + `CompletableFuture` |
| `ReverseApiConnection` | WS 服务端上的单条连接 | 同上 |
| `HttpPostServer` | HTTP 服务端 | 无（只有事件 + 快速操作） |

---

## HttpApiClient

### 请求

```
POST http://127.0.0.1:5700/send_group_msg
Content-Type: application/json; charset=UTF-8
Authorization: Bearer <token>

{"group_id":123,"message":[...],"auto_escape":false}
```

### 关键实现点

```java
connection.setRequestMethod("POST");
connection.setDoOutput(true);
connection.setConnectTimeout(timeout);
connection.setReadTimeout(timeout);
```

- 用 `setFixedLengthStreamingMode(body.length)`：避免 `HttpURLConnection` 在长度未知时缓冲整个请求体。
- 无参数时发送 `{}` 而不是空 body：部分实现对空 body 会返回 400。
- 非 200 时读 `getErrorStream()`（不是 `getInputStream()`）：否则拿不到错误详情。
- 状态码与协议对应关系：

| HTTP | 协议含义 | 本库行为 |
| --- | --- | --- |
| 200 | 正常 | 解析 JSON |
| 400 | 正文格式错误 | `TransportException`，附 body 片段 |
| 401 | 未提供 token | 同上 |
| 403 | token 不符 | 同上 |
| 404 | action 不存在 | 同上 |
| 406 | Content-Type 不支持 | 同上 |

> 为什么 4xx 抛 `TransportException` 而不是 `ApiException`？因为协议规定这些状态码下响应体不是标准的 `{status,retcode,data}` 结构，属于传输层故障。

### baseUrl 规范化

```java
while (normalized.endsWith("/")) {
    normalized = normalized.substring(0, normalized.length() - 1);
}
```

`http://host:5700///` 会变成 `http://host:5700`，拼 `action` 时不会出现双斜杠。

### 探活

`ping()` 调 `get_login_info` 并吞掉异常，返回 `boolean`。适合健康检查接口。

---

## WsApiClient

### 三种目标

```java
WsApiClient.universal(url, token, bus)         // 一条连接，收发都可以
WsApiClient.split(apiUrl, eventUrl, token, bus) // 两条连接，分工
WsApiClient.apiOnly(apiUrl, token)             // 只发请求
WsApiClient.eventOnly(eventUrl, token, bus)    // 只收事件
```

`BotBuilder.wsForward(url)` 按后缀自动判断目标：

```java
if (url.endsWith("/api"))        → apiUrl
else if (url.endsWith("/event")) → eventUrl
else                             → universalUrl
```

### echo 配对

协议用 `echo` 字段关联请求与响应，且**不保证顺序**。

```java
String echo = String.valueOf(sequence.incrementAndGet());
pending.put(echo, future);
socket.send(request.toJson());
return future.get(timeout, MILLISECONDS);
```

响应到达：

```java
if (object.has("echo") && object.has("status")) {
    CompletableFuture<OneBotResponse> future = pending.remove(echo);
    if (future != null) {
        future.complete(OneBotResponse.parse(object));
        return;                     // 是响应，不当事件处理
    }
}
dispatchEvent(object);               // 没配对的才当事件
```

`pending.remove(echo)` 是原子的，重复响应不会二次完成。

### 超时处理

```java
try {
    return future.get(timeout, TimeUnit.MILLISECONDS);
} catch (TimeoutException e) {
    pending.remove(echo);           // 关键：清理，防泄漏
    throw new TransportException(...);
}
```

`CompletableFuture.get(timeout)` 不会自动取消，必须显式从 `pending` 移除，否则大量超时会让 Map 无限增长。这是刻意为之，因为 Java 8 没有 `orTimeout()`。

### 断线清理

```java
public void onClose(int code, String reason, boolean remote) {
    if (apiRole) {
        failAllPending(new TransportException("WebSocket 连接已断开: " + url));
    }
    scheduleReconnect(...);
}
```

挂起请求立刻以异常结束，而不是等 15 秒超时。使用者能更快感知故障。

### 重连

```java
private volatile long reconnectDelay = 1000L;

private void scheduleReconnect(...) {
    long delay = reconnectDelay;
    reconnectDelay = Math.min(reconnectDelay * 2, 30000L);
    scheduler.schedule(() -> { ... socket.connect(); }, delay, MILLISECONDS);
}
```

- 指数退避：1s → 2s → 4s → … → 30s 封顶
- 连接成功后 `onOpen` 里重置为 1s
- 重连动作在单线程 `ScheduledExecutorService` 上执行，不会并发重连
- `closed` 标志位阻止 `close()` 之后继续重连

### 角色区分

每个 `Socket` 内部类实例带两个布尔：

```java
private final boolean apiRole;      // 允许发 API 请求
private final boolean eventRole;    // 允许派发事件
```

`onClose` 里判断 `eventSocket == this`，避免 universal 模式下把同一个 socket 重连两次。

---

## ReverseApiConnection

反向 WS 的一条连接上的 API 通道。

与 `WsApiClient` 结构几乎一致（`echo` + `CompletableFuture`），差别在于：

- 连接由 `WsReverseServer` 在 `onOpen` 时创建并持有
- `call()` 的发送动作是 `socket.send(...)`，同一 `WebSocket` 对象
- 多账号时，每条连接有独立的 `selfId`，请求不会串到别的账号

### 多账号隔离

`WsReverseServer` 用 `Map<WebSocket, Connection>` 索引，`selectApiConnection(selfId)` 的逻辑：

```java
if (selfId == null) {
    返回任意一条 open 的 api 连接
} else {
    只返回 selfId 匹配的连接
    // 找不到就返回 null，绝不用别的账号顶替
}
```

这条规则很重要：如果允许「找不到就用别的连接」，多账号场景会发错人。测试 `selectApiConnection` 的行为由 `WsReverseServerTest` 覆盖（`apiRoleOnly`、`noConnection`）。

---

## WsReverseServer

### 握手头解析

```java
String role = handshake.getFieldValue("X-Client-Role");
String selfIdHeader = handshake.getFieldValue("X-Self-ID");
String authorization = handshake.getFieldValue("Authorization");
```

| 头 | 缺失时 |
| --- | --- |
| `X-Client-Role` | 按 `Universal` 处理 |
| `X-Self-ID` | `0`（不阻断连接） |
| `Authorization` | 配置了 token 时拒绝 |

### 角色判定

```java
boolean apiRole   = "api".equalsIgnoreCase(role)     || "universal".equalsIgnoreCase(role);
boolean eventRole = "event".equalsIgnoreCase(role)   || "universal".equalsIgnoreCase(role);
```

未知角色值会降级为 Universal 并打警告，而不是断开——考虑到各实现的取值大小写不一致。

### 鉴权

```java
boolean ok = authorization != null && (
    authorization.equals("Bearer " + token) ||
    authorization.equals(token));
```

两侧都 trim 并支持带/不带 `Bearer` 前缀。失败时 `conn.close(4003, "invalid access token")`。

> 4003 是自定义关闭码（WebSocket 私有区间 4000-4999），便于在客户端日志里辨认。

### 事件注入

```java
OneBotEvent event = EventParser.parse(object);
event.setApi(connection == null ? this : connection.api);
eventBus.dispatch(event);
```

用 `connection.api` 而不是 `this`，确保多账号时事件里的 `getApi()` 指向**同一账号**的连接。

---

## HttpPostServer

### 请求处理流程

```
POST /  ──▶ 校验方法（非 POST → 405）
        ──▶ 读 body
        ──▶ 校验签名（配了 secret 时，失败 → 403）
        ──▶ 解析事件（失败 → 400）
        ──▶ 注入 api
        ──▶ 调 quickOperationHandler 拿操作
        ──▶ 分发事件
        ──▶ 有操作 → 200 + JSON；无 → 204
```

### 为什么先算快速操作再分发事件

快速操作是 OneBot **阻塞等待**的响应，越早返回越好。而事件分发可能很慢（用户处理器耗时）。所以顺序是：

1. 先在 IO 线程算出快速操作（用户在这里只应做轻量判断）
2. 立刻可以返回响应
3. 分发事件（可能异步）

严格说实现是先调 handler、再 dispatch、再写响应，但 dispatch 在异步模式下只是提交任务，不阻塞响应。

### 签名校验

```java
Mac mac = Mac.getInstance("HmacSHA1");
mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA1"));
byte[] digest = mac.doFinal(body);
```

比较用 `MessageDigest.isEqual`（定长比较），避免时序侧信道：

```java
return MessageDigest.isEqual(expected.getBytes(UTF_8), received.toLowerCase().getBytes(UTF_8));
```

### 线程池

```java
executor = Executors.newFixedThreadPool(
        Math.max(2, Runtime.getRuntime().availableProcessors()),
        new DaemonThreadFactory("onebot-httppost"));
server.setExecutor(executor);
```

`HttpServer` 默认用调用线程（单线程），并发上报会串行。所以显式给线程池。

### 关闭

```java
server.stop(0);          // 0 = 立即停止，不等待
executor.shutdownNow();
```

`stop(0)` 会立即关闭监听 socket 和所有连接，正在处理的任务被中断。

---

## 线程模型汇总

| 线程 | 来源 | 数量 | daemon |
| --- | --- | --- | --- |
| WS 读循环 | Java-WebSocket | 每连接 1 | 是 |
| WS 重连 | `ScheduledExecutorService` | 1 | 是 |
| HTTP 上报处理 | 固定线程池 | CPU 核数（≥2） | 是 |
| 事件分发 | `Bot` 的分发池 | CPU 核数（≥2） | 是 |
| 业务代码 | 分发池线程 | — | — |

**所有自建线程都是 daemon**，忘记 `close()` 也不会阻止 JVM 退出（虽然不推荐）。

## 阻塞点与死锁风险

| 位置 | 是否阻塞 | 说明 |
| --- | --- | --- |
| `WsApiClient.call` | 阻塞到响应或超时 | 使用者线程 |
| `ReverseApiConnection.call` | 同上 | 使用者线程 |
| `HttpApiClient.call` | 阻塞 IO | 使用者线程 |
| `EventBus.dispatch` | 异步模式下不阻塞 | 提交到线程池 |
| `WsReverseServer.onMessage` | 同步解析 + 分发提交 | Java-WebSocket 读线程 |

风险点：若在 `asyncDispatch(false)` 模式下事件处理器里同步调用 `api.sendGroupMsg(...)`，而该 API 走的正是同一个 WS 连接，会阻塞读线程 → 响应永远读不到 → 死锁到超时。

**因此默认 `asyncDispatch(true)`**。文档「接收事件」一节也提示了这一点。

## 关停顺序

`Bot.close()` 逆序关闭：

```
反向 HTTP 服务端 → 反向 WS 服务端 → 正向 WS 客户端 → 分发线程池
```

先停服务端避免新事件进入，再关客户端释放连接，最后关池。每一步都吞掉异常，保证后续继续执行。
