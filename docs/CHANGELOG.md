# 变更记录

本文件记录每个版本的变更内容。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)。

## [1.0.0] - 2024-01-01

首个发布版本，覆盖 OneBot v11 标准协议。

### 新增

#### 通信方式

- 正向 HTTP：`HttpApiClient`，`POST /{action}`，支持 access token
- 反向 HTTP（HTTP POST）：`HttpPostServer`，支持 HMAC-SHA1 签名校验与快速操作
- 正向 WebSocket：`WsApiClient`，支持 `/api`、`/event`、`/` 三种路径，`echo` 并发配对，断线指数退避重连
- 反向 WebSocket：`WsReverseServer`，解析 `X-Self-ID` / `X-Client-Role` / `Authorization`，多账号隔离

#### API

- `OneBotApi` 接口：1 个抽象方法 + 45 个强类型 default 方法（含重载）
- 覆盖协议全部公开 API（38 个）+ 隐藏 API（`.handle_quick_operation`），共 39 个 action
- 支持 `_async` 与 `_rate_limited` 后缀调用
- `ApiSupport` 统一处理失败判定与数据反序列化

#### 消息

- `MessageSegment`：23 种消息段工厂方法，支持自定义段
- `Message`：继承 `AbstractList`，支持链式构建、纯文本提取、回复 ID 提取
- `CQCode`：字符串/数组双向转换，严格实现转义规则
- 数组格式 / 字符串格式 / 单对象 三态解析

#### 事件

- 18 种强类型事件类 + `UnknownEvent` 兜底
- `EventParser`：三层派发（`post_type` → 二级类型 → `sub_type`）
- `EventBus`：类型化注册、过滤器、异常隔离、可选异步分发
- `Filters`：`group` / `sender` / `textStartsWith` / `mentions` 等 9 个常用过滤器
- 事件便捷方法：`reply` / `replyAt` / `recall` / `mute` / `kick` / `approve` / `reject` / `welcome` / `pokeBack`

#### 门面

- `Bot` / `BotBuilder`：四种通信方式自由组合，`api()` 自动选择可用后端
- `QuickOperation`：10 种快速操作字段，只输出已设置的项
- `SignatureVerifier`：HMAC-SHA1 签名与定长比较校验

#### 文档

- `README.md`：30 秒上手 + 通信方式对照 + 常用操作速查
- `docs/guide/`：9 篇教学文档
- `docs/development/`：7 篇开发文档
- `docs/examples.md`：示例索引

### 技术细节

- Java 8 兼容：`source/target 1.8`，animal-sniffer `java18` 校验
- 依赖只有 `gson 2.10.1` 与 `Java-WebSocket 1.5.6`
- 120 个测试，覆盖协议条款、边界情况与四种通信方式的端到端流程
- 所有自建线程均为 daemon

### 已知限制

- 不支持 OneBot v12（协议结构差异较大）
- `RetCode` 只固化协议明确规定的值，其余返回码语义由具体实现决定
- 异步调用拿不到 `message_id`（协议规定 `data` 为 `null`），返回 `-1`

## 版本号约定

采用语义化版本：

- 主版本：协议不兼容变更或 API 破坏性调整
- 次版本：新增协议支持、新增 API
- 补丁版本：缺陷修复、文档修正
