# 快速操作

快速操作是 HTTP POST 模式下独有的能力：处理完事件后，直接在**响应正文**里告诉 OneBot 要做什么，省掉一次额外的 API 调用。

## 原理

```
OneBot ──POST / 事件JSON──▶ 你的服务
       ◀──200 快速操作JSON──
```

如果响应 204 或空正文，表示什么也不做。

## 配置

```java
Bot bot = Bot.builder()
        .reverseHttp(6800, "my-secret")     // 接收上报
        .quickOperationHandler(event -> {
            if (!(event instanceof GroupMessageEvent)) {
                return QuickOperation.none();
            }
            GroupMessageEvent message = (GroupMessageEvent) event;
            if ("脏话".equals(message.getPlainText())) {
                return QuickOperation.create()
                        .reply("请不要说脏话")
                        .atSender(true)
                        .delete(true);
            }
            return QuickOperation.none();
        })
        .build();
```

也可以只监听事件、在处理器里用 API 回复，两种方式并存。

## 支持的操作

| 方法 | 含义 | 适用事件 |
| --- | --- | --- |
| `reply(String)` / `reply(Message)` | 回复内容 | 消息事件 |
| `autoEscape(boolean)` | `reply` 是否当纯文本 | 消息事件 |
| `atSender(boolean)` | 回复开头 @ 发送者 | 群消息 |
| `delete(boolean)` | 撤回该条消息 | 群消息 |
| `kick(boolean)` | 踢出发送者 | 群消息 |
| `ban(boolean)` | 禁言发送者 | 群消息 |
| `banDuration(long)` | 禁言秒数，默认 30 分钟 | 群消息 |
| `approve(boolean)` | 同意请求 | 请求事件 |
| `remark(String)` | 同意加好友后的备注 | 加好友请求 |
| `reason(String)` | 拒绝理由 | 加群请求 |

未设置的字段不会出现在响应 JSON 里，OneBot 保持默认行为。

## 完整示例：入群审核

```java
Bot bot = Bot.builder()
        .reverseHttp(6800, "secret")
        .quickOperationHandler(event -> {
            if (!(event instanceof GroupRequestEvent)) {
                return null;
            }
            GroupRequestEvent request = (GroupRequestEvent) event;
            if (request.isInvite()) {
                return QuickOperation.create().approve(true);
            }
            String comment = request.getComment();
            if (comment != null && comment.contains("暗号ABC")) {
                return QuickOperation.create().approve(true);
            }
            return QuickOperation.create()
                    .approve(false)
                    .reason("验证信息不正确，请填写正确暗号");
        })
        .build();
```

## 完整示例：刷屏自动处置

```java
Bot bot = Bot.builder()
        .reverseHttp(6800)
        .quickOperationHandler(event -> {
            if (!(event instanceof GroupMessageEvent)) {
                return null;
            }
            GroupMessageEvent message = (GroupMessageEvent) event;
            String text = message.getPlainText();
            if (text.length() > 300) {
                return QuickOperation.create()
                        .delete(true)
                        .ban(true)
                        .banDuration(600L)
                        .reply("超长消息已删除并禁言 10 分钟");
            }
            return null;
        })
        .build();
```

## 与 WebSocket 的等价写法

其他通信方式下没有「响应即操作」的通道，但可以用隐藏 API `.handle_quick_operation` 达到同样效果：

```java
QuickOperationHandler myHandler = event -> {
    // 你的判断逻辑
    return QuickOperation.create().reply("收到");
};

bot.on(GroupMessageEvent.class, event -> {
    QuickOperation operation = myHandler.handle(event);
    if (operation != null && !operation.isEmpty()) {
        event.getApi().handleQuickOperation(event, operation);
    }
});
```

本库已封装：

```java
api.handleQuickOperation(event,
        QuickOperation.create().reply("收到").atSender(true));
```

## 注意

- 快速操作是**同步阻塞**的：OneBot 会等你的响应，超时（默认由实现决定）后才继续。处理器里不要做耗时操作。
- 想耗时就异步处理，处理器里立刻返回 `null`，然后用 API 通道异步回复。
- 只有 `reverseHttp` 方式才有快速操作；正向 HTTP / WebSocket 都没有这个通道。
