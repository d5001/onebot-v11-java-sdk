# 文档索引

本目录分两套文档，面向不同读者。

## 教学文档（面向使用者）

从零接入、发消息、收事件、踩坑排查。每篇的代码都可直接复制运行。

1. [快速开始](guide/01-quickstart.md) — 5 分钟连上并发出第一条消息
2. [通信方式怎么选](guide/02-communication.md) — 四种方式的区别与 OneBot 侧配置
3. [发送消息](guide/03-sending.md) — 文本、图片、@、回复、合并转发、撤回
4. [接收事件](guide/04-receiving.md) — 监听、类型化处理、过滤器
5. [CQ 码与数组格式](guide/05-cqcode.md) — 两种格式的互转与转义坑
6. [快速操作](guide/06-quick-operation.md) — HTTP POST 模式下的即时回复与处置
7. [实战配方](guide/07-recipes.md) — 20 个常见需求的完整代码
8. [故障排查](guide/08-troubleshooting.md) — 连不上、401、收不到事件、乱码
9. [常见问题](guide/09-faq.md) — 多账号、限速、异步、风控

## 开发文档（面向维护者 / 二次开发）

架构设计、协议映射、扩展点、测试与兼容性。

1. [整体架构](development/01-architecture.md) — 分层、依赖方向、核心设计取舍
2. [协议映射表](development/02-protocol-mapping.md) — 每个 action / 事件 / 消息段对应的类
3. [数据模型](development/03-data-model.md) — Message / MessageSegment / 三态解析
4. [传输层实现](development/04-transport.md) — 四种通信方式的细节与线程模型
5. [扩展指南](development/05-extending.md) — 加自定义 action、事件、传输后端
6. [测试指南](development/06-testing.md) — 测试分层与如何跑假 OneBot
7. [Java 8 兼容](development/07-compat.md) — 红线清单与如何升级

## 其他

- [示例索引](examples.md)
- [变更记录](CHANGELOG.md)
