# CQ 码与数组格式

OneBot 支持两种消息表示：字符串格式（CQ 码）和数组格式（消息段数组）。本库以数组格式为内部模型，CQ 码只作为输入/输出的兼容层。

## 两种格式对照

字符串格式：

```
[CQ:face,id=178]看看我刚拍的照片[CQ:image,file=123.jpg]
```

数组格式：

```json
[
  {"type": "face", "data": {"id": "178"}},
  {"type": "text", "data": {"text": "看看我刚拍的照片"}},
  {"type": "image", "data": {"file": "123.jpg"}}
]
```

两种格式语义等价。

## 互转

```java
// 字符串 → 数组
Message message = CQCode.parse("[CQ:face,id=178]你好[CQ:image,file=1.jpg]");
// 或者
Message message2 = Message.parse("[CQ:face,id=178]你好");

// 数组 → 字符串
String cq = message.toCQCode();
// 或者
String cq2 = CQCode.toCQCode(message);
```

单段转换：

```java
MessageSegment segment = CQCode.parse("[CQ:image,file=1.jpg]").get(0);
String cq = segment.toCQCode();     // 或者 segment.toString()
```

## 转义规则（容易出错的地方）

协议规定消息文本里必须转义：

| 原文 | 转义后 |
| --- | --- |
| `&` | `&amp;` |
| `[` | `&#91;` |
| `]` | `&#93;` |

CQ 码**参数值**里额外转义逗号：

| 原文 | 转义后 |
| --- | --- |
| `,` | `&#44;` |

本库提供对应方法：

```java
CQCode.escape("数组 [1,2] & 对象");     // 数组 &#91;1,2&#93; &amp; 对象
CQCode.unescape("数组 &#91;1,2&#93; &amp; 对象");

CQCode.escapeParam("标题里,有逗号");    // 标题里&#44;有逗号
CQCode.unescapeParam("标题里&#44;有逗号");
```

### 为什么 `unescape` 要先处理 `&#44;` / `&#91;` / `&#93;`

如果先解 `&amp;`，`&amp;#91;` 会先变成 `&#91;`，再被当成 `[` 解掉，产生**双重解码**。本库的顺序是固定的，且有测试覆盖：

```java
CQCode.unescape("&amp;#91;")   // → "&#91;"，不是 "["
```

## 发送时用哪个格式

**结论：优先传 `Message` 对象。**

```java
api.sendGroupMsg(123456L, Message.of(
        MessageSegment.text("看到 [CQ:face,id=1] 这串字了吗"),
        MessageSegment.image("1.jpg")));
```

这样用户输入里的 `[CQ:...]` 永远是普通文字，不会被误解析。

三种传参方式的区别：

| 传参 | SDK 行为 | 服务端行为 |
| --- | --- | --- |
| `Message` / `MessageSegment` | 序列化成数组 | 不解析 CQ，原样显示 |
| `String` + `auto_escape=false`（默认） | 原样作为字符串 | **解析** CQ 码 |
| `String` + `auto_escape=true` | 原样作为字符串 | 不解析，纯文本 |

## 解析时的容错

协议对不规范实现没有强制约束，本库做了几处容错：

```java
// 1. 未闭合的 [CQ:  整体当纯文本
CQCode.parse("前缀[CQ:face,id=1");
// → 一个 text 段："前缀[CQ:face,id=1"

// 2. 空功能名当纯文本
CQCode.parse("[CQ:]正常文字");

// 3. 参数值里出现未转义的逗号（很多实现不转义 JSON）
CQCode.parse("[CQ:json,data={\"app\":\"a,b\"}]");
// → json 段的 data 值为 {"app":"a,b"}

// 4. 参数值里有等号，只按第一个 = 切分
CQCode.parse("[CQ:share,title=标题=带等号,url=http://a.com]");
// → title = "标题=带等号"
```

## 合并转发节点的嵌套

`node` 段的 `content` 本身又是一条消息，两种写法都支持：

```java
// 数组形式（推荐）
MessageSegment.node(10001000L, "张三",
        Message.of(MessageSegment.face(178), MessageSegment.text("哈喽")));

// 字符串形式
MessageSegment.nodeCq(10001000L, "张三", "[CQ:face,id=178]哈喽");
```

转成 CQ 码时，内层消息会被先编码再整体转义，结果与协议文档示例一致：

```
[CQ:node,user_id=10001000,nickname=某人,content=&#91;CQ:face&#44;id=123&#93;哈喽～]
```

## 读取事件的原始消息

事件里的 `message` 字段可能被 OneBot 实现配置成字符串或数组，本库两种都能解析：

```java
bot.on(GroupMessageEvent.class, event -> {
    Message message = event.getMessage();     // 统一成数组形式
    String raw = event.getRawMessage();       // 服务端原始字符串（通常是 CQ 码）
});
```

如果消息配置为字符串格式，`getMessage()` 会自动调用 `CQCode.parse` 转换。

## 常用片段示例

```java
// 取所有 @ 的号码
for (MessageSegment segment : message) {
    if (segment.is(SegmentType.AT)) {
        String qq = segment.getString("qq");   // 可能是 "all"
    }
}

// 取所有图片文件名
for (MessageSegment segment : message) {
    if (segment.is(SegmentType.IMAGE)) {
        String file = segment.getString("file");
        String url = segment.getString("url");   // 接收时通常有
    }
}

// 判断是否引用了某条消息
Long replyId = message.getReplyMessageId();

// 去掉所有 @ 后的剩余文字
String text = message.getPlainText();
```
