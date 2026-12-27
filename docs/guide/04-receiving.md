# 接收事件

## 按类型监听

```java
import cn.mcdcs.onebot.event.*;

bot.on(GroupMessageEvent.class, event -> {
    System.out.println("群 " + event.getGroupId() + ": " + event.getPlainText());
});

bot.on(PrivateMessageEvent.class, event -> {
    System.out.println("私聊 " + event.getUserId() + ": " + event.getPlainText());
});
```

`on(Class<T>, Consumer<T>)` 会自动做类型判断，处理器里不需要 `instanceof`。

## 监听全部事件

```java
bot.on(event -> {
    System.out.println("[" + event.getEventType() + "] " + event.getTime());
});
```

## 事件一览

| 类 | 触发时机 | 关键字段 |
| --- | --- | --- |
| `PrivateMessageEvent` | 收到私聊 | `userId` `message` `sender` |
| `GroupMessageEvent` | 收到群消息 | `groupId` `userId` `anonymous` `sender` |
| `GroupUploadNoticeEvent` | 群文件上传 | `groupId` `file` |
| `GroupAdminNoticeEvent` | 管理员变动 | `subType`(set/unset) `userId` |
| `GroupDecreaseNoticeEvent` | 成员退群/被踢 | `subType`(leave/kick/kick_me) `operatorId` |
| `GroupIncreaseNoticeEvent` | 成员入群 | `subType`(approve/invite) `operatorId` |
| `GroupBanNoticeEvent` | 禁言/解除 | `subType`(ban/lift_ban) `duration` |
| `FriendAddNoticeEvent` | 加了好友 | `userId` |
| `GroupRecallNoticeEvent` | 群消息撤回 | `operatorId` `messageId` |
| `FriendRecallNoticeEvent` | 好友消息撤回 | `messageId` |
| `PokeNoticeEvent` | 群内戳一戳 | `userId` `targetId` |
| `LuckyKingNoticeEvent` | 红包运气王 | `userId` `luckyKingId` |
| `HonorNoticeEvent` | 荣誉变更 | `honorType`(talkative/performer/emotion) |
| `FriendRequestEvent` | 加好友请求 | `userId` `comment` `flag` |
| `GroupRequestEvent` | 加群请求/邀请 | `subType`(add/invite) `groupId` `flag` |
| `LifecycleMetaEvent` | 实现启停/连接 | `subType`(enable/disable/connect) |
| `HeartbeatMetaEvent` | 心跳 | `status` `interval` |
| `UnknownEvent` | 未识别类型 | 原始 JSON |

公共字段：`getTime()`、`getSelfId()`、`getPostType()`、`getRaw()`。

## 消息事件

```java
bot.on(GroupMessageEvent.class, event -> {
    long groupId = event.getGroupId();
    long userId = event.getUserId();
    long messageId = event.getMessageId();
    String text = event.getPlainText();      // 只取文字部分
    String raw = event.getRawMessage();      // 原始消息（可能是 CQ 码）
    Message message = event.getMessage();    // 消息段数组
    MessageSender sender = event.getSender();

    if (sender != null) {
        String name = sender.getDisplayName();   // 优先群名片
        String role = sender.getRole();          // owner / admin / member
        boolean isAdmin = sender.isAdmin();
    }

    // 遍历消息段
    for (MessageSegment segment : message) {
        switch (segment.getType()) {
            case SegmentType.TEXT:
                System.out.println("文字: " + segment.getString("text"));
                break;
            case SegmentType.IMAGE:
                System.out.println("图片: " + segment.getString("file"));
                break;
            case SegmentType.AT:
                System.out.println("at: " + segment.getString("qq"));
                break;
            default:
                break;
        }
    }
});
```

匿名消息：

```java
if (event.isAnonymous()) {
    Anonymous anonymous = event.getAnonymous();
    System.out.println("匿名用户: " + anonymous.getName());
    // 禁言匿名用户要传 flag
    api.setGroupAnonymousBan(event.getGroupId(), anonymous.getFlag(), 600L);
}
```

## 通知事件

```java
// 入群欢迎
bot.on(GroupIncreaseNoticeEvent.class, event -> {
    event.welcome("欢迎 " + event.getUserId() + " 加入本群！");
});

// 退群/被踢记录
bot.on(GroupDecreaseNoticeEvent.class, event -> {
    String reason = event.isLeave() ? "主动退群"
            : event.isKickMe() ? "机器人被踢" : "被管理员踢出";
    System.out.println(event.getUserId() + " " + reason);
});

// 禁言通知
bot.on(GroupBanNoticeEvent.class, event -> {
    if (event.isBan()) {
        System.out.println(event.getUserId() + " 被禁言 " + event.getDuration() + " 秒");
    }
});

// 撤回追踪
bot.on(GroupRecallNoticeEvent.class, event -> {
    System.out.println(event.getOperatorId() + " 撤回了 " + event.getMessageId());
});

// 戳一戳
bot.on(PokeNoticeEvent.class, event -> {
    if (event.getTargetId() == event.getSelfId()) {
        event.pokeBack();       // 谁戳我我戳回去
    }
});
```

## 请求事件

```java
bot.on(FriendRequestEvent.class, event -> {
    System.out.println("加好友: " + event.getUserId() + " 验证信息: " + event.getComment());
    event.approve("新朋友");       // 同意并设置备注
    // event.reject();             // 拒绝
});

bot.on(GroupRequestEvent.class, event -> {
    if (event.isInvite()) {
        event.approve();
    } else if (event.getComment().contains("暗号")) {
        event.approve();
    } else {
        event.reject("请填写正确暗号");
    }
});
```

## 元事件

```java
// 启动完成 / 断线重连成功
bot.on(LifecycleMetaEvent.class, event -> {
    if (event.isConnect()) {
        System.out.println("连接建立");
    }
});

// 心跳（可用于监控）
bot.on(HeartbeatMetaEvent.class, event -> {
    if (event.getStatus() != null && !event.getStatus().isGood()) {
        System.out.println("状态异常: " + event.getStatus().getRaw());
    }
});
```

## 过滤器

不想在每个处理器里写 `if`，就用过滤器：

```java
import static cn.mcdcs.onebot.event.Filters.*;

// 只处理某个群
bot.on(GroupMessageEvent.class, group(123456L), event -> { ... });

// 只处理某个人的消息
bot.on(GroupMessageEvent.class, sender(10001000L), event -> { ... });

// 指令前缀
bot.on(GroupMessageEvent.class, textStartsWith("#"), event -> {
    System.out.println("收到指令: " + event.getPlainText());
});

// 精确匹配
bot.on(GroupMessageEvent.class, textEquals("#help"), event -> event.reply("帮助..."));

// 包含关键词
bot.on(GroupMessageEvent.class, textContains("抽奖"), event -> { ... });

// 只处理 @ 了机器人的消息
final long selfId = 10001000L;          // 换成你的机器人 QQ 号
bot.on(GroupMessageEvent.class, mentions(selfId), event -> { ... });

// 组合
bot.on(GroupMessageEvent.class,
        group(123456L).and(textStartsWith("#admin")),
        event -> { ... });
```

可用过滤器：

| 方法 | 含义 |
| --- | --- |
| `all()` | 全部通过 |
| `group(long)` | 指定群的消息 |
| `groupMessage()` | 所有群消息 |
| `privateMessage()` | 所有私聊 |
| `sender(long)` | 指定发送者 |
| `groupSender(long, long)` | 指定群的指定发送者 |
| `textStartsWith(String)` | 文字以此开头 |
| `textEquals(String)` | 文字完全相等 |
| `textContains(String)` | 文字包含 |
| `mentions(long)` | @ 了某人或 @全体 |

`Filter` 支持 `and` / `or` / `negate` 组合。

## 处理器异常隔离

某个处理器抛异常不会影响其它处理器，也不会断掉连接，只会在日志里记录：

```java
bot.on(GroupMessageEvent.class, event -> {
    throw new RuntimeException("我不会影响别的处理器");
});
bot.on(GroupMessageEvent.class, event -> event.reply("我还能正常工作"));
```

## 同步还是异步

默认异步分发（线程池），以避免阻塞 WebSocket 读线程。调试时可以改成同步：

```java
Bot bot = Bot.builder()
        .reverseWs(6701)
        .asyncDispatch(false)     // 在 IO 线程直接执行，便于断点
        .build();
```

或者给一个自己的线程池：

```java
ExecutorService pool = Executors.newFixedThreadPool(8);
Bot bot = Bot.builder()
        .reverseWs(6701)
        .dispatchExecutor(pool)
        .build();
```

注意：异步分发时，处理器里的异常堆栈不会中断主流程，但会让调用方看不到失败。需要严格顺序的场景请自行加锁或改同步。
