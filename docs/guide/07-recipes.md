# 实战配方

以下片段均为完整可用代码，按需拼装。

## 1. 关键词自动回复

```java
bot.on(GroupMessageEvent.class, event -> {
    String text = event.getPlainText().trim();
    if ("#帮助".equals(text)) {
        event.reply("可用指令：\n#帮助 显示帮助\n#ping 测试存活\n#名片 查看你的名片");
    }
});
```

## 2. 指令 + 参数

```java
bot.on(GroupMessageEvent.class, textStartsWith("#echo "), event -> {
    String content = event.getPlainText().substring("#echo ".length());
    event.reply(content);
});
```

## 3. 入群欢迎 + 自动改名片

```java
bot.on(GroupIncreaseNoticeEvent.class, event -> {
    event.welcome("欢迎新成员 " + event.getUserId() + "！请先看群公告。");
    event.getApi().setGroupCard(event.getGroupId(), event.getUserId(), "新人-" + event.getUserId());
});
```

## 4. 退群播报

```java
bot.on(GroupDecreaseNoticeEvent.class, event -> {
    String reason = event.isLeave() ? "主动退群" : "被移出群聊";
    event.getApi().sendGroupMsg(event.getGroupId(),
            "成员 " + event.getUserId() + " " + reason);
});
```

## 5. 关键词违禁词检测

```java
private static final List<String> BAD_WORDS = Arrays.asList("违禁词1", "违禁词2");

bot.on(GroupMessageEvent.class, event -> {
    String text = event.getPlainText();
    for (String word : BAD_WORDS) {
        if (text.contains(word)) {
            event.recall();
            event.mute(600L);
            event.reply("请不要发违规内容");
            return;
        }
    }
});
```

## 6. 群管理指令（权限校验）

```java
bot.on(GroupMessageEvent.class, textStartsWith("#ban "), event -> {
    MessageSender sender = event.getSender();
    if (sender == null || !sender.isAdmin()) {
        event.reply("你没有权限");
        return;
    }
    String[] parts = event.getPlainText().trim().split("\\s+");
    if (parts.length < 2) {
        event.reply("用法：#ban QQ号 [秒数]");
        return;
    }
    long target = Long.parseLong(parts[1]);
    long duration = parts.length > 2 ? Long.parseLong(parts[2]) : 600L;
    event.getApi().setGroupBan(event.getGroupId(), target, duration);
    event.reply("已禁言 " + target + " " + duration + " 秒");
});
```

## 7. 图片消息保存

```java
bot.on(GroupMessageEvent.class, event -> {
    for (MessageSegment segment : event.getMessage()) {
        if (!segment.is(SegmentType.IMAGE)) {
            continue;
        }
        String url = segment.getString("url");
        String file = segment.getString("file");
        if (url != null) {
            System.out.println("图片地址: " + url);
        }
        // 需要落地到本地时，用 get_image 拿路径（要求 OneBot 与你在同一机器）
        String localPath = event.getApi().getImage(file);
        System.out.println("本地路径: " + localPath);
    }
});
```

## 8. 定时推送

```java
ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
scheduler.scheduleAtFixedRate(() -> {
    try {
        bot.api().sendGroupMsg(123456L, "每小时提醒：记得喝水");
    } catch (RuntimeException e) {
        System.err.println("推送失败: " + e.getMessage());
    }
}, 0, 1, TimeUnit.HOURS);
```

## 9. 多群广播

```java
void broadcast(List<Long> groupIds, String text) {
    for (Long groupId : groupIds) {
        try {
            bot.api().sendGroupMsg(groupId, text);
            Thread.sleep(500L);          // 避免触发频率限制
        } catch (RuntimeException | InterruptedException e) {
            System.err.println("群 " + groupId + " 发送失败: " + e.getMessage());
        }
    }
}
```

## 10. 消息存档到文件

```java
bot.on(GroupMessageEvent.class, event -> {
    String line = String.format("%d\t%d\t%d\t%s%n",
            event.getTime(), event.getGroupId(), event.getUserId(), event.getPlainText());
    try {
        Files.write(Paths.get("messages.log"),
                line.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    } catch (IOException e) {
        e.printStackTrace();
    }
});
```

## 11. 撤回后补发

```java
bot.on(GroupRecallNoticeEvent.class, event -> {
    long operator = event.getOperatorId();
    event.getApi().sendGroupMsg(event.getGroupId(),
            "有人撤回了一条消息（操作者 " + operator + "）");
});
```

## 12. 戳一戳互动

```java
bot.on(PokeNoticeEvent.class, event -> {
    if (event.getTargetId() != event.getSelfId()) {
        return;                       // 不是戳我，忽略
    }
    if ("126".equals(event.getSubType())) {
        event.pokeBack();
    }
});
```

## 13. 加好友自动通过（带条件）

```java
bot.on(FriendRequestEvent.class, event -> {
    String comment = event.getComment();
    if (comment != null && comment.contains("从群123456来的")) {
        event.approve("群友");
    } else {
        event.reject();
    }
});
```

## 14. 心跳监控

```java
private volatile long lastHeartbeat = System.currentTimeMillis();

bot.on(HeartbeatMetaEvent.class, event -> {
    lastHeartbeat = System.currentTimeMillis();
});

// 另起线程检查
Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate(() -> {
    if (System.currentTimeMillis() - lastHeartbeat > 60_000L) {
        System.err.println("超过 60 秒没收到心跳，连接可能已断");
    }
}, 0, 30, TimeUnit.SECONDS);
```

## 15. 启动后主动通知

```java
bot.on(LifecycleMetaEvent.class, event -> {
    if (event.isConnect()) {
        try {
            bot.api().sendPrivateMsg(10001000L, "机器人已上线");
        } catch (RuntimeException ignored) {
            // 可能还没就绪
        }
    }
});
```

## 16. 合并转发聊天记录

```java
void sendHistory(long groupId, List<String> lines) {
    Message forward = new Message();
    for (String line : lines) {
        forward.add(MessageSegment.node(10001000L, "记录", Message.text(line)));
    }
    bot.api().sendGroupMsg(groupId, forward);
}
```

## 17. 群成员统计

```java
void printStats(long groupId) {
    List<GroupMemberInfo> members = bot.api().getGroupMemberList(groupId);
    long owners = members.stream().filter(m -> "owner".equals(m.getRole())).count();
    long admins = members.stream().filter(m -> "admin".equals(m.getRole())).count();
    System.out.println("总人数 " + members.size()
            + "，群主 " + owners + "，管理员 " + admins);

    for (GroupMemberInfo member : members) {
        System.out.println(member.getUserId() + " " + member.getDisplayName()
                + " 入群时间 " + member.getJoinTime());
    }
}
```

## 18. 消息去重（防止重复响应）

```java
private final Set<Long> handled = Collections.newSetFromMap(
        new ConcurrentHashMap<Long, Boolean>());

bot.on(GroupMessageEvent.class, event -> {
    if (!handled.add(event.getMessageId())) {
        return;                        // 已经处理过
    }
    if ((event.getPlainText().trim()).equals("#ping")) {
        event.reply("pong");
    }
});
```

## 19. 优雅停机

```java
Runtime.getRuntime().addShutdownHook(new Thread(() -> {
    try {
        bot.api().sendGroupMsg(123456L, "机器人维护中，稍后回来");
    } catch (RuntimeException ignored) {
        // 已经断开了
    }
    bot.close();
}));
```

## 20. 只用 HTTP，不接收事件

```java
// 后台任务主动推送，不需要 WS
public class Pusher {
    public static void main(String[] args) {
        Bot bot = Bot.builder()
                .http("http://127.0.0.1:5700")
                .accessToken("token")
                .build();

        bot.start();

        for (int i = 0; i < 3; i++) {
            bot.api().sendGroupMsg(123456L, "第 " + (i + 1) + " 条推送");
            try {
                Thread.sleep(1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        bot.close();
    }
}
```
