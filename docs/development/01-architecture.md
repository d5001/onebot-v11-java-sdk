# 整体架构

## 分层

```
┌─────────────────────────────────────────────┐
│  demo/     Bot 门面（Bot, BotBuilder）        │  给使用者
├─────────────────────────────────────────────┤
│  event/    事件模型 + 解析 + 分发             │
│  server/   快速操作、签名、反向服务端          │
├─────────────────────────────────────────────┤
│  api/      OneBotApi（45 个强类型方法）       │
│  api/impl  四种传输实现                       │
├─────────────────────────────────────────────┤
│  model/    协议数据 POJO                      │
├─────────────────────────────────────────────┤
│  message/  MessageSegment / Message / CQCode │
├─────────────────────────────────────────────┤
│  core/     Request / Response / Params / ... │
│  internal/ Json / Log                         │
└─────────────────────────────────────────────┘
```

依赖方向严格向下，没有反向依赖。上层可以替换下层，例如自己实现一个 `OneBotApi` 而不碰传输层。

## 核心设计：一个抽象方法 + 一堆 default 方法

```java
public interface OneBotApi {
    OneBotResponse call(String action, JsonObject params, CallOptions options);

    default long sendGroupMsg(long groupId, Message message, boolean autoEscape) { ... }
    // 还有 44 个
}
```

为什么这样设计：

1. **传输层极薄**。新增一种通信方式只需要把 `action + params` 发出去、把 JSON 解析成 `OneBotResponse`，其余全部免费。
2. **API 表面稳定**。传输层实现不参与类型转换，协议字段的变化只影响 `OneBotApi` 的 default 方法。
3. **可测试**。测试里用 lambda 就能造一个假后端：

```java
OneBotApi fake = (action, params, options) ->
        OneBotResponse.parse("{\"status\":\"ok\",\"retcode\":0,\"data\":{\"message_id\":1}}");
assertEquals(1L, fake.sendGroupMsg(1L, "hi"));
```

### 为什么不用抽象类

用接口是为了让使用者能：

- 用 lambda 快速造假实现（如上）
- 已有基类时仍能实现 `OneBotApi`（Java 单继承）
- 用 JDK 动态代理包装（日志、重试、熔断）

`ApiSupport` 承担了所有工具方法（`execute`、`messageId`、`data`），避免把这些方法塞进接口的公开表面。

## 消息模型的取舍

`Message extends AbstractList<MessageSegment>`：

- **好处**：能当集合用，`add` / `addAll` / `for-each` 都自然；序列化时仍是数组。
- **代价**：`AbstractList` 的 `isEmpty()` 语义是「没有段」，因此另加 `isBlank()` 表示「没有实质内容」。

`MessageSegment.data` 用 `JsonObject` 而不是 `Map<String, String>`：

- 协议里绝大多数参数是字符串，但 `node.content` 可以是段数组，`data` 也可能被实现塞入数字或布尔。
- 用 `JsonObject` 能无损保留，且 `put` 系列方法提供了字符串化的便捷写法。

## 事件模型：手工解析而不是 Gson 反射

`EventParser` 逐字段读取 `JsonObject`，而不是让 Gson 直接反序列化成子类。原因：

1. **字段可选**。协议明确 `sender` 等是「尽最大努力提供」，反射映射会静默给 `null`，但子类之间字段差异大，映射规则难以声明。
2. **多级派发**。事件类型由 `post_type` → `notice_type` → `sub_type` 三层决定，Gson 无法表达。
3. **向前兼容**。未知类型退化为 `UnknownEvent` 并保留原始 JSON，而不是抛异常。
4. **字段类型不一致**。不同实现对 `user_id` 可能给数字或字符串，手工读取能做容错。

代价是 `EventParser` 较长（约 300 行），但它是纯函数、无状态、易于逐条测试（现有 23 个用例覆盖全部事件类型）。

## 线程模型

| 组件 | 线程 |
| --- | --- |
| `WsApiClient` 读循环 | Java-WebSocket 自己的线程 |
| `WsReverseServer` 读循环 | Java-WebSocket 自己的线程 |
| `HttpPostServer` 处理 | 自建固定线程池（daemon） |
| 事件分发 | `Bot` 的分发线程池（daemon），或调用线程（`asyncDispatch(false)`） |
| 重连调度 | 单线程 `ScheduledExecutorService`（daemon） |
| `Close()` | 调用方线程 |

所有自建线程都是 daemon，即使忘记 `close()` 也不会阻止 JVM 退出。

事件处理器里**不要**做长时间阻塞操作，否则会占满分发线程池。需要耗时处理就自己再开线程池。

## 资源生命周期

`Bot.close()` 逆序关闭所有资源，并关闭自建的线程池。`Bot` 持有：

- `EventBus`：无状态，无需关闭
- `List<OneBotApi>`：按配置顺序（HTTP → 正向 WS → 反向 WS）
- `List<Closeable>`：实际需要释放的资源
- `ExecutorService ownedExecutor`：仅当没有外部注入时非空

`close()` 幂等，重复调用安全。

## 错误分层

```
OneBotException（RuntimeException）
├── TransportException     网络、超时、断开、HTTP 非 200
└── ApiException           协议层失败：status=failed，带 retcode
```

- 传输层故障 → `TransportException`
- OneBot 明确返回失败 → `ApiException`（可读 `getRetcode()`）
- 参数非法 → `IllegalArgumentException`
- 误用 → `IllegalStateException`

所有异常都是 unchecked，调用方可以不管；需要精细处理时 `catch` 对应子类。

## 为什么不引第三方 HTTP / JSON 之外的库

- HTTP 客户端用 `HttpURLConnection`：够用，零依赖，Java 8 可用。
- HTTP 服务端用 `com.sun.net.httpserver`：JDK 内建，避免引入 Netty/Tomcat。
- 只有 WebSocket 必须用第三方（JDK 8 没有 WS 实现），选了 `Java-WebSocket`，因为它同时提供客户端与服务端且单 jar。

最终依赖只有 `gson` + `Java-WebSocket`（其传递 `slf4j-api`）。
