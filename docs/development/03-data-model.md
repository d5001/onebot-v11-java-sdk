# 数据模型

## 三层结构

```
Message（一串消息段，等价于协议的消息段数组）
  └── MessageSegment（{type, data}）
        └── JsonObject data（任意键值，值是 JsonElement）
```

CQ 码不是独立模型，只是 `Message` 的一种字符串表示，由 `CQCode` 负责双向转换。

## MessageSegment

```java
public final class MessageSegment {
    private final String type;         // 不可变
    private final JsonObject data;     // 可变，默认空对象
}
```

设计要点：

- **`type` 不可变**：段的语义类型不应被改写。
- **`data` 可变**：同一段可能需要链式追加参数（如 `put("cache","0")`）。`getData()` 返回内部引用，文档已注明需谨慎。
- **`data` 永不为 null**：空对象代替 `null`，避免每个读取点都判空。

读取方法都做了类型容错：

```java
segment.getString("file");      // 不存在 / null → 返回 null
segment.getLong("id", -1L);     // 不存在 / 非数字 → 返回默认值
segment.getInt("id", 0);
segment.has("url");
segment.is(SegmentType.IMAGE);
```

`put` 有多个重载，注意语义差异：

| 重载 | 行为 |
| --- | --- |
| `put(String, String)` | 直接写字符串，`null` 时忽略 |
| `put(String, Number)` | 写数字（JSON number） |
| `put(String, boolean)` | **写成 `"1"` / `"0"`**，符合协议「0 和 1 可替代 true/false」的约定 |
| `put(String, JsonElement)` | 原样写入，用于嵌套结构 |

`put(String, boolean)` 特意不走 JSON boolean，因为协议里大量开关字段都是 `0`/`1` 的字符串形式，这样输出和主流实现一致。

## Message

```java
public final class Message extends AbstractList<MessageSegment> implements RandomAccess {
    private final List<MessageSegment> segments = new ArrayList<>();
}
```

只实现了 `get` / `size` / `add(int, e)` / `set` / `remove(int)` / `clear`，其余方法由 `AbstractList` 提供。

`RandomAccess` 标记让 `for (int i...)` 循环走下标访问而非迭代器。

### 与协议字段的对应

| 协议 | 本库 |
| --- | --- |
| `message`（字符串） | `CQCode.parse(s)` → `Message` |
| `message`（数组） | `MessageJson.fromJsonArray(a)` |
| `message`（单对象） | `MessageJson.fromJson(o)` |
| `raw_message` | 保留原样，不转换 |

### 序列化

调用 API 时，`message` 参数**永远**序列化为数组：

```json
{"group_id": 123, "message": [{"type":"text","data":{"text":"hi"}}]}
```

这样做的原因：

1. 避免 CQ 码转义错误（用户文字里的 `[CQ:...]` 不会被误解）
2. 数组能表达嵌套（合并转发节点）
3. 与协议「数组格式表达能力更强」的定位一致

要发字符串格式，显式调用 `message.toCQCode()`。

## CQCode

### 转义顺序

```java
public static String escape(String text) {
    return text.replace("&", "&amp;")     // 必须最先
               .replace("[", "&#91;")
               .replace("]", "&#93;");
}

public static String unescape(String text) {
    return text.replace("&#44;", ",")     // 必须最后解 &amp;
               .replace("&#91;", "[")
               .replace("&#93;", "]")
               .replace("&amp;", "&");
}
```

**为什么 `&amp;` 必须最先替换（encode）/最后还原（decode）**：

- encode 时先换 `&`，之后生成的 `&#91;` 里的 `&` 不会被再次替换，否则会变成 `&amp;#91;`（双重转义）。
- decode 时最后换 `&amp;`，否则 `&amp;#91;` 会先变成 `&#91;` 再被解成 `[`，产生**双重解码**。这个坑有专门的测试用例 `unescapeIsNotRecursive`。

### 参数值转义

CQ 码参数值里逗号是分隔符，必须额外转义：

```java
escapeParam(v) = escape(v).replace(",", "&#44;")
```

### 解析算法

```
扫描 "[CQ:"
  ├─ 找不到 → 剩余全部是文本
  ├─ 找到但后面没有 "]" → 未闭合，剩余全部是文本
  └─ 找到完整片段
       ├─ 先把 "[" 之前的文本 flush 成 text 段
       ├─ 取 "[CQ:" 到第一个 "," 或 "]" 之间为功能名
       ├─ 第一个 "," 之后到 "]" 之间按 "," 切分参数
       │    └─ 每个片段找第一个 "="，前为键、后为值
       └─ 生成 MessageSegment
```

### 容错设计

| 情况 | 处理 |
| --- | --- |
| 未闭合 `[CQ:` | 整体当文本，不丢内容 |
| 空功能名 `[CQ:]` | 当文本 |
| 参数片段没有 `=` | 若有上一个参数，用逗号拼回它的值（兼容不转义逗号的实现） |
| 参数值含 `=` | 只按第一个 `=` 切分 |
| 同一参数重复 | 后者覆盖前者 |
| 键为空 | 跳过该片段 |

这些行为都有测试（`CQCodeTest` 共 14 个用例）。

### 嵌套：node 的 content

`node` 段的 `content` 可以本身是一条消息。两种存储：

```java
MessageSegment.node(userId, nickname, Message)   // content 存为 JsonArray
MessageSegment.nodeCq(userId, nickname, String)  // content 存为字符串
```

编码成 CQ 码时：

- `JsonArray` → 先 `toCQCode` 变成字符串，再整体 `escapeParam`
- `String` → 直接 `escapeParam`

结果与协议示例一致：

```
[CQ:node,user_id=10001000,nickname=某人,content=&#91;CQ:face&#44;id=123&#93;哈喽～]
```

## Gson 适配

`Json` 里注册了两个适配器：

```java
new GsonBuilder()
    .disableHtmlEscaping()      // 不把 = & < > 写成 \u003d
    .registerTypeAdapter(Message.class, new MessageJson.MessageAdapter())
    .registerTypeAdapter(MessageSegment.class, new MessageJson.SegmentAdapter())
    .create();
```

### 为什么要 disableHtmlEscaping

Gson 默认会把 `<` `>` `&` `=` `'` 转成 `\uXXXX`。这虽然是合法 JSON，但会让：

- 日志里的报文难以阅读
- CQ 码、URL 看起来是乱码
- 某些实现的日志打印错乱

关掉后协议语义完全不变。

### MessageAdapter 的三态解析

```java
public Message deserialize(JsonElement json, ...) {
    if (json.isJsonPrimitive())  return CQCode.parse(json.getAsString());  // 字符串
    if (json.isJsonArray())      return fromJsonArray(...);                 // 数组
    if (json.isJsonObject())     return Message.of(fromJson(...));          // 单对象
    return Message.empty();
}
```

这覆盖了协议里 `message` 字段的所有允许形态，也兼容了「单段消息传对象」的写法。

## POJO 与 Gson

`model` 包下的类全部用 `@SerializedName` 映射下划线字段：

```java
public final class GroupInfo {
    @SerializedName("group_id")      private Long groupId;
    @SerializedName("group_name")    private String groupName;
    @SerializedName("member_count")  private Integer memberCount;
    @SerializedName("max_member_count") private Integer maxMemberCount;
}
```

**为什么用包装类型**：协议明确这些字段「尽最大努力提供」，可能缺失。用 `Long` 而非 `long` 能表达「没有」，避免 `0` 与「未知」混淆。

**为什么有 `raw` 字段**：`StatusInfo` 与 `VersionInfo` 的协议允许多余字段（`……`），用 `transient JsonObject raw` 保留完整 JSON，需要实现私有字段时直接读。

`transient` 让 Gson 跳过序列化/反序列化，不会造成循环引用。

## 事件模型的字段策略

事件类用普通 JavaBean（getter/setter），不用 Gson 注解。原因：

1. 字段由 `EventParser` 手工填充，不需要反射
2. setter 让解析代码可读
3. 事件对象不参与序列化（只在内部流转），无需 Gson 支持

`time` / `selfId` / `messageId` 用原始类型 `long`，默认 `0` / `-1`；`sender`、`anonymous` 等复杂对象用引用类型，缺失为 `null`。

`messageId` 缺失时默认 `-1`，这样误用 `recall()` 会传一个明显非法的 ID，而不是 `0`。

## 不变性与线程安全

| 对象 | 线程安全 | 说明 |
| --- | --- | --- |
| `MessageSegment` | 否 | `data` 可变，不要跨线程改 |
| `Message` | 否 | `ArrayList` 封装 |
| `OneBotResponse` | 是 | 全 final 字段 |
| `OneBotEvent` | 解析期单线程，分发后只读 | setter 是给解析器用的 |
| `EventBus` | 是 | `CopyOnWriteArrayList` |
| `Bot` | 是 | 状态用 `volatile` |

事件对象在分发前完成填充，之后处理器只应读取。故意没有做防御性拷贝，避免每条消息多一次分配。
