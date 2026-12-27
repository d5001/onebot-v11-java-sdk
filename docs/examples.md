# 示例索引

| 示例 | 位置 | 演示内容 |
| --- | --- | --- |
| EchoBot | `src/main/java/cn/mcdcs/onebot/demo/EchoBot.java` | 最小可运行机器人：私聊回显 + 群指令 |
| 关键词回复 | [配方 1](guide/07-recipes.md#1-关键词自动回复) | 精确匹配指令 |
| 指令带参数 | [配方 2](guide/07-recipes.md#2-指令--参数) | 截取参数 |
| 入群欢迎 | [配方 3](guide/07-recipes.md#3-入群欢迎--自动改名片) | 通知事件 + 主动发消息 |
| 退群播报 | [配方 4](guide/07-recipes.md#4-退群播报) | 区分退群原因 |
| 违禁词检测 | [配方 5](guide/07-recipes.md#5-关键词违禁词检测) | 撤回 + 禁言 |
| 群管理指令 | [配方 6](guide/07-recipes.md#6-群管理指令权限校验) | 权限校验 |
| 图片处理 | [配方 7](guide/07-recipes.md#7-图片消息保存) | 遍历消息段 |
| 定时推送 | [配方 8](guide/07-recipes.md#8-定时推送) | 外部调度器调 API |
| 多群广播 | [配方 9](guide/07-recipes.md#9-多群广播) | 循环 + 限速 |
| 消息存档 | [配方 10](guide/07-recipes.md#10-消息存档到文件) | 写文件 |
| 撤回补发 | [配方 11](guide/07-recipes.md#11-撤回后补发) | 通知事件 |
| 戳一戳互动 | [配方 12](guide/07-recipes.md#12-戳一戳互动) | notify 事件 |
| 自动加好友 | [配方 13](guide/07-recipes.md#13-加好友自动通过带条件) | 请求事件 |
| 心跳监控 | [配方 14](guide/07-recipes.md#14-心跳监控) | 元事件 |
| 上线通知 | [配方 15](guide/07-recipes.md#15-启动后主动通知) | lifecycle 事件 |
| 合并转发 | [配方 16](guide/07-recipes.md#16-合并转发聊天记录) | node 消息段 |
| 群成员统计 | [配方 17](guide/07-recipes.md#17-群成员统计) | 列表接口 |
| 消息去重 | [配方 18](guide/07-recipes.md#18-消息去重防止重复响应) | 集合去重 |
| 优雅停机 | [配方 19](guide/07-recipes.md#19-优雅停机) | ShutdownHook |
| 纯 HTTP 推送 | [配方 20](guide/07-recipes.md#20-只用-http不接收事件) | 无事件模式 |
| 自定义传输层 | [开发文档](development/05-extending.md#新增一种传输后端) | 实现 `OneBotApi` |
| 新增 API | [开发文档](development/05-extending.md#新增一个标准-api) | 扩展 default 方法 |
| 新增事件 | [开发文档](development/05-extending.md#新增一种事件类型) | 扩展 `EventParser` |

## 运行 EchoBot

```bash
# 编译
mvn -q package

# 运行（需要先把 OneBot 实现的 5700/6700 端口准备好）
mvn -q exec:java -Dexec.mainClass=cn.mcdcs.onebot.demo.EchoBot
```

没装 exec 插件的话，直接用 java：

```bash
mvn -q dependency:build-classpath -Dmdep.outputFile=cp.txt
java -cp "target/classes;$(cat cp.txt)" cn.mcdcs.onebot.demo.EchoBot
```

Windows 用 `;` 分隔 classpath，Linux/macOS 用 `:`。

## 测试用例也是示例

`src/test/java` 下的集成测试本身就是完整的可运行示例，尤其是：

- `HttpApiClientTest` — 假 OneBot HTTP 服务端的完整实现
- `WsApiClientTest` — 假 OneBot WebSocket 服务端的完整实现
- `WsReverseServerTest` — 冒充 OneBot 的反向 WS 客户端
- `HttpPostServerTest` — 用 `HttpURLConnection` 上报事件

想了解「对端到底长什么样」，读这些比读文档快。
