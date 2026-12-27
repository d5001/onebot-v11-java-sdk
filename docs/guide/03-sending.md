# 发送消息

## 纯文本

```java
OneBotApi api = bot.api();

api.sendGroupMsg(123456L, "你好");
api.sendPrivateMsg(10001000L, "你好");
```

`sendGroupMsg(long, String)` 内部会包成只有一个 `text` 段的消息，按 CQ 码规则发送。文字里如果含 `[`、`]`、`&`，SDK 会自动按数组格式发送，不会误解析。

## 富文本

用 `Message` 拼装，按顺序追加消息段：

```java
import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageSegment;

Message message = Message.of(
        MessageSegment.at(10001000L),
        MessageSegment.text(" 你好"),
        MessageSegment.image("https://example.com/a.png"));
api.sendGroupMsg(123456L, message);
```

或者链式：

```java
Message message = new Message()
        .addAt(10001000L)
        .addText(" 你好")
        .addImage("https://example.com/a.png");
```

还有更短的 `Msg`：

```java
Message message = Msg.create()
        .at(10001000L).text(" 你好").image("https://example.com/a.png")
        .build();
```

## 图片

`file` 参数支持四种形式：

```java
api.sendGroupMsg(123456L, Message.of(MessageSegment.image("1a2b3c.jpg")));            // 收到的图片文件名
api.sendGroupMsg(123456L, Message.of(MessageSegment.image("file:///C:/pic/1.png"))); // 本地绝对路径
api.sendGroupMsg(123456L, Message.of(MessageSegment.image("https://a.com/1.png")));  // 网络 URL
api.sendGroupMsg(123456L, Message.of(MessageSegment.image("base64://iVBORw0KGgo..."))); // Base64
```

闪照：

```java
MessageSegment.imageFlash("https://a.com/1.png");
```

通过 URL 发送时还能控制缓存与超时：

```java
MessageSegment.imageByUrl("https://a.com/1.png",
        false,   // cache：不使用已缓存的文件
        true,    // proxy：通过代理下载
        30);     // timeout：30 秒
```

## 语音与视频

```java
MessageSegment.record("https://a.com/1.mp3");
MessageSegment.video("https://a.com/1.mp4");
```

语音转码成其他格式需要 OneBot 侧装了 ffmpeg，用 `get_record` 接口：

```java
String path = api.getRecord("0B38145AA44505000B38145AA4450500.silk", "mp3");
```

## @ 与回复

```java
Message.of(MessageSegment.at(10001000L), MessageSegment.text(" 开会了"));
Message.of(MessageSegment.atAll(), MessageSegment.text(" 全员注意"));

// 引用回复某条消息
Message.of(MessageSegment.reply(messageId), MessageSegment.text("收到"));
```

群消息事件里的组合写法：

```java
bot.on(GroupMessageEvent.class, event -> {
    event.reply("普通回复");
    event.replyAt("会 @ 你的回复");     // 自动 at 发送者
});
```

匿名消息时 `replyAt` 会自动退化成普通回复（匿名用户无法被 @）。

## 表情、戳一戳、其他

```java
MessageSegment.face(178);                        // QQ 表情
MessageSegment.poke("126", "2003");              // 戳一戳
MessageSegment.shake();                          // 窗口抖动
MessageSegment.rps();                            // 猜拳
MessageSegment.dice();                           // 掷骰子
MessageSegment.anonymous();                      // 匿名发送（群）
MessageSegment.share("https://a.com", "标题", "描述", "https://a.com/i.png"); // 链接分享
MessageSegment.contactFriend(10001000L);         // 推荐好友
MessageSegment.contactGroup(123456L);            // 推荐群
MessageSegment.location("39.8969426", "116.3109099", "位置", "说明");
MessageSegment.music("163", 28949129L);          // 音乐分享
MessageSegment.customMusic("https://a.com", "https://a.com/1.mp3", "歌名");
MessageSegment.xml("<msg .../>");                // XML 消息
MessageSegment.json("{\"app\":\"...\"}");        // JSON 消息
```

## 合并转发

```java
Message forward = Message.of(
        MessageSegment.node(10001000L, "张三", Message.text("第一句")),
        MessageSegment.node(20002000L, "李四", Message.text("第二句")),
        MessageSegment.node(30003000L, "王五",
                Message.of(MessageSegment.image("https://a.com/1.png"))));

api.sendGroupMsg(123456L, forward);
```

节点内容也可以直接给 CQ 码字符串：

```java
MessageSegment.nodeCq(10001000L, "张三", "[CQ:face,id=178]哈喽");
```

按已有消息 ID 转发：

```java
MessageSegment.nodeById("12345");
```

读取收到的合并转发内容：

```java
Message forwardMsg = api.getForwardMsg("12345");
for (MessageSegment node : forwardMsg) {
    System.out.println(node.getString("nickname") + ": " + node.getString("content"));
}
```

## 撤回

```java
api.deleteMsg(messageId);

// 事件里撤回自己刚发的
bot.on(GroupMessageEvent.class, event -> {
    long id = event.reply("这条马上删");
    api.deleteMsg(id);

    event.recall();     // 撤回触发事件的那条消息
});
```

`sendXxx` 系列都返回 `long` 类型的 `message_id`。异步调用时拿不到真实 ID（协议规定异步返回 `data` 为 `null`），此时返回 `-1`。

## auto_escape 什么时候用

```java
api.sendGroupMsg(123456L, Message.text("看到 [CQ:face,id=1] 这段字了吗"));
```

默认按消息段发送，用户文字里的 `[CQ:...]` 会被当作**普通文字**，这正是想要的效果。

只有当你**故意**想让一个字符串被 OneBot 当成 CQ 码解析时才需要：

```java
api.sendGroupMsg(123456L, "[CQ:face,id=178]你好", false);  // auto_escape=false，解析 CQ 码
```

反过来，想让含 `[` `]` 的字符串安全发送：

```java
api.sendGroupMsg(123456L, "数组 [1,2,3]", true);           // auto_escape=true，纯文本发送
```

**建议**：优先传 `Message` 对象，语义清晰，不受 CQ 转义影响。

## 限速与异步

发消息太频繁容易被风控，可以用限速调用：

```java
JsonObject params = Params.create()
        .put("group_id", 123456L)
        .put("message", Message.text("排队发送"))
        .toJson();

api.callRateLimited("send_group_msg", params);
```

或者异步（不等待结果）：

```java
api.callAsync("send_group_msg", params);
```

注意：这两个接口返回的 `status` 是 `async`，`data` 为 `null`，拿不到 `message_id`。
