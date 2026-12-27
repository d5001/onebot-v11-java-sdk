# 扩展指南

## 新增一个标准 API

假设 OneBot 实现提供了新接口 `get_group_notice`。

### 1. 加 action 常量

```java
// core/Action.java
public static final String GET_GROUP_NOTICE = "get_group_notice";
```

### 2. 加响应模型（如有 data）

```java
// model/GroupNotice.java
public final class GroupNotice {
    @SerializedName("notice_id")   private String noticeId;
    @SerializedName("sender_id")   private Long senderId;
    @SerializedName("publish_time") private Long publishTime;
    @SerializedName("message")     private Message message;
    // getter...
}
```

### 3. 加 default 方法

```java
// api/OneBotApi.java
default List<GroupNotice> getGroupNotice(long groupId) {
    return ApiSupport.data(
            ApiSupport.execute(this, Action.GET_GROUP_NOTICE,
                    Params.create().put("group_id", groupId)),
            new TypeToken<List<GroupNotice>>() {});
}
```

就完成了。所有传输层立即获得这个能力，无需改动任何实现类。

### 不想改库怎么办

直接调底层方法：

```java
OneBotResponse response = api.call("get_group_notice",
        Params.create().put("group_id", 123L).toJson());
List<GroupNotice> notices = response.getData(new TypeToken<List<GroupNotice>>() {});
```

---

## 新增一个自定义消息段

协议里没有、但你的实现支持的段类型，直接构造：

```java
MessageSegment markdown = MessageSegment.of("markdown")
        .put("content", "# 标题\n正文");
api.sendGroupMsg(123456L, Message.of(markdown));
```

序列化结果：

```json
{"type":"markdown","data":{"content":"# 标题\n正文"}}
```

转 CQ 码时会自动按 `[CQ:markdown,content=...]` 编码。

如果需要类型安全，加常量即可：

```java
// message/SegmentType.java
public static final String MARKDOWN = "markdown";
```

---

## 新增一种事件类型

假设实现上报了一个协议没有的通知 `notice_type = group_lottery`。

### 方案 A：用 `UnknownEvent` 兜底读取

零改动，直接读原始 JSON：

```java
bot.on(UnknownEvent.class, event -> {
    JsonObject raw = event.getRaw();
    if (!"group_lottery".equals(raw.has("notice_type")
            ? raw.get("notice_type").getAsString() : null)) {
        return;
    }
    long groupId = raw.get("group_id").getAsLong();
    System.out.println("群 " + groupId + " 有抽奖");
});
```

### 方案 B：加正式的事件类

1. 新建事件类：

```java
package cn.mcdcs.onebot.event;

public final class GroupLotteryNoticeEvent extends NoticeEvent {
    private long groupId;
    private String prize;

    public long getGroupId() { return groupId; }
    public void setGroupId(long groupId) { this.groupId = groupId; }
    public String getPrize() { return prize; }
    public void setPrize(String prize) { this.prize = prize; }
}
```

2. 在 `EventParser.parseNotice` 里加分支：

```java
case "group_lottery": {
    GroupLotteryNoticeEvent event = new GroupLotteryNoticeEvent();
    event.setNoticeType(noticeType);
    event.setGroupId(optLong(json, "group_id", 0L));
    event.setPrize(optString(json, "prize"));
    return event;
}
```

3. 加测试用例（照 `EventParserTest` 现有风格）。

注意分支放在 `switch` 的 `default: return new UnknownEvent();` 之前。

---

## 新增一种传输后端

实现 `OneBotApi` 的唯一抽象方法即可。

```java
public final class NamedPipeTransport implements OneBotApi {

    private final Object lock = new Object();
    private long sequence;

    @Override
    public OneBotResponse call(String action, JsonObject params, CallOptions options) {
        String echo = String.valueOf(++sequence);
        OneBotRequest request = new OneBotRequest(action, params, new JsonPrimitive(echo));

        // 1. 把 request.toJson() 写进管道
        // 2. 从管道读一行响应
        String responseJson = writeAndRead(request.toJson(), options.getTimeoutMillis());

        // 3. 交给统一的响应解析器
        return OneBotResponse.parse(responseJson);
    }
}
```

然后在 `BotBuilder` 里加一个入口，或直接用：

```java
OneBotApi api = new NamedPipeTransport();
api.sendGroupMsg(123456L, "走管道");
```

### 需要遵守的约定

| 约定 | 原因 |
| --- | --- |
| `params` 可能为 `null` | 表示无参数（如 `get_login_info`） |
| `options` 一定非 `null` | `ApiSupport` 保证 |
| `action` 可能带 `_async` / `_rate_limited` 后缀 | `CallOptions.resolveAction` 已处理 |
| 返回 `OneBotResponse`，不要返回 `null` | `ApiSupport` 会抛 `TransportException` |
| 失败抛 `TransportException` | 协议失败交给 `ApiSupport` 判 `status` |
| 处理器在 `status=failed` 时不要自己抛 `ApiException` | 统一由 `ApiSupport.execute` 处理，保持行为一致 |

---

## 定制事件分发

`EventBus` 是普通类，可以替换。需要更复杂的能力（优先级、异步顺序、指标）时，自己实现一个分发器：

```java
public final class PriorityEventBus {

    private final List<Entry> entries = new CopyOnWriteArrayList<Entry>();

    public <T extends OneBotEvent> void on(Class<T> type, int priority, Consumer<T> handler) {
        entries.add(new Entry(type, priority, handler));
        entries.sort(Comparator.comparingInt((Entry e) -> -e.priority));
    }

    @SuppressWarnings("unchecked")
    public void dispatch(OneBotEvent event) {
        for (Entry entry : entries) {
            if (entry.type.isInstance(event)) {
                ((Consumer<OneBotEvent>) entry.handler).accept(event);
            }
        }
    }
}
```

`Bot` 内部固定用 `EventBus`，想完全掌控就自己装配各传输层：

```java
EventBus bus = new EventBus();
HttpApiClient api = new HttpApiClient("http://127.0.0.1:5700");
WsApiClient ws = WsApiClient.universal("ws://127.0.0.1:6700/", null, bus);
ws.start();

// 自己分发
bus.on(GroupMessageEvent.class, event -> { ... });
```

---

## 定制日志

`internal.Log` 是薄封装，直接调 JUL：

```java
Logger logger = Logger.getLogger("cn.mcdcs.onebot");
logger.setLevel(Level.FINE);
for (Handler handler : logger.getParent().getHandlers()) {
    handler.setFormatter(new MyFormatter());
}
```

本库自身只输出这几类：

| 级别 | 内容 |
| --- | --- |
| INFO | 连接建立/断开、服务端启动、Bot 启动/关闭 |
| WARNING | 鉴权失败、坏报文、重连失败、关闭资源失败 |
| SEVERE | 未预期异常、事件处理器抛异常 |
| FINE | `debug(...)` 调用（当前用得很少） |

---

## 定制 HTTP 客户端行为

需要代理、连接复用、自定义 TLS 时，不必改库——用 `HttpApiClient` 作为参考自己实现：

```java
public class ProxyHttpTransport implements OneBotApi {
    private final OkHttpClient client;
    private final String baseUrl;
    private final String token;

    @Override
    public OneBotResponse call(String action, JsonObject params, CallOptions options) {
        Request request = new Request.Builder()
                .url(baseUrl + "/" + action)
                .header("Authorization", "Bearer " + token)
                .post(RequestBody.create(MediaType.parse("application/json"),
                        params == null ? "{}" : params.toString()))
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new TransportException("HTTP " + response.code());
            }
            return OneBotResponse.parse(response.body().string());
        } catch (IOException e) {
            throw new TransportException("请求失败", e);
        }
    }
}
```

---

## 扩展检查清单

改完代码后逐项确认：

- [ ] `mvn -q compile` 通过
- [ ] 新增的 default 方法在 `OneBotApi` 里，且只依赖 `ApiSupport.execute`
- [ ] 新增的 model 类用 `@SerializedName` 映射下划线字段，可选值用包装类型
- [ ] 新增的事件分支放在 `default` 之前，未知情况仍走 `UnknownEvent`
- [ ] 加了测试（新 API 至少覆盖参数序列化与响应解析）
- [ ] `mvn -q verify` 通过 animal-sniffer（没有误用 Java 9+ API）
- [ ] 同步更新 `docs/development/02-protocol-mapping.md`
