# 测试指南

## 测试分层

| 层 | 测试类 | 特点 |
| --- | --- | --- |
| 单元 | `CQCodeTest` `MessageTest` `MessageTypeAdapterTest` | 纯内存，无 IO |
| 单元 | `ResponseTest` `EventParserTest` `SignatureTest` | 纯函数，无 IO |
| 集成 | `HttpApiClientTest` `WsApiClientTest` | 起假 OneBot 端点，真网络 + 真协议 |
| 集成 | `WsReverseServerTest` `HttpPostServerTest` | 本库当服务端，假 OneBot 当客户端 |
| 装配 | `BotTest` | 校验 `BotBuilder` 组合逻辑 |

当前规模：**120 个测试，全绿，总耗时约 3 秒**。

## 运行

```bash
# 全部
mvn test

# 单个类
mvn test -Dtest=CQCodeTest

# 单个方法
mvn test -Dtest=CQCodeTest#roundTrip

# 带 Java 8 API 校验
mvn verify
```

## 集成测试怎么搭的

### 假 OneBot（HTTP）

用 JDK 内建的 `com.sun.net.httpserver.HttpServer`，绑定端口 0 让系统分配：

```java
server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
server.createContext("/", new Handler());
server.start();

String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
```

`Handler` 按 `action` 返回不同 JSON，并把收到的请求体存进 `ConcurrentHashMap` 供断言：

```java
lastRequest.put(action, readFully(exchange.getRequestBody()));
lastAuth.put(action, exchange.getRequestHeaders().getFirst("Authorization"));
```

这样能验证：

- 请求路径对不对
- 鉴权头带了没
- `message` 是不是数组格式
- 参数类型对不对

### 假 OneBot（WebSocket）

用 `Java-WebSocket` 的 `WebSocketServer`，同样绑定端口 0。关键是要等绑定完成再取端口：

```java
void startAndWait() throws InterruptedException {
    start();
    if (!started.await(5, TimeUnit.SECONDS)) {
        throw new IllegalStateException("启动超时");
    }
}

@Override
public void onStart() {
    started.countDown();      // 绑定时触发
}
```

> 直接 `start()` 后立刻 `getPort()` 可能拿到 0，因为绑定是异步的。必须用 `CountDownLatch` 等 `onStart()`。

### 测乱序响应

协议不保证响应顺序，所以要专门测。做法是把请求先缓存起来，再倒序发：

```java
server.setBufferReplies(true);

Future<LoginInfo> first = pool.submit(() -> client.getLoginInfo());
Future<LoginInfo> second = pool.submit(() -> client.getLoginInfo());
Future<LoginInfo> third = pool.submit(() -> client.getLoginInfo());

server.awaitBuffered(3, 5, TimeUnit.SECONDS);
server.flushRepliesReversed();       // 倒序回包

// 三个都应该拿到正确结果
assertEquals("小不点", first.get(5, TimeUnit.SECONDS).getNickname());
```

如果客户端靠 FIFO 猜响应，这个测试会失败。

### 假 OneBot（反向 WS 客户端）

`WsReverseServerTest` 里反过来，本库当服务端：

```java
class FakeOneBot extends WebSocketClient {
    FakeOneBot(int port, long selfId, String role, String token, String path) {
        super(URI.create("ws://127.0.0.1:" + port + path));
        addHeader("X-Self-ID", String.valueOf(selfId));
        addHeader("X-Client-Role", role);
        if (token != null) {
            addHeader("Authorization", "Bearer " + token);
        }
    }
}
```

用它验证握手头解析、角色识别、鉴权拒绝。

### 假 OneBot（HTTP POST 上报）

直接用 `HttpURLConnection` 发事件：

```java
Response response = post(server.getPort(), "/", body,
        SignatureVerifier.sign(SECRET, body.getBytes(UTF_8)));
assertEquals(204, response.statusCode);
```

## 测试用例设计原则

### 1. 每个断言都对着协议原文

例如 `parseUrlWithAmpersand`：

```java
Message message = CQCode.parse("[CQ:share,url=http://baidu.com/?a=1&amp;b=2]");
assertEquals("http://baidu.com/?a=1&b=2", message.get(0).getString("url"));
```

对应 `message/string.md` 的转义表。

### 2. 边界必须有专门用例

| 边界 | 用例 |
| --- | --- |
| 未闭合 `[CQ:` | `parseUnclosedCqCodeAsText` |
| 空功能名 | `parseMixedExample` 覆盖不到，由 parser 逻辑保证 |
| 参数含 `=` | `parseValueWithEqualsSign` |
| 未转义逗号 | `parseToleratesUnescapedComma` |
| 双重解码 | `unescapeIsNotRecursive` |
| null 输入 | `nullSafety` |
| 缺失字段 | `missingOptionalFields` |

### 3. 未知输入不得抛异常

```java
@Test
void unknownEvent() {
    OneBotEvent event = EventParser.parse("{\"post_type\":\"something_new\"}");
    assertInstanceOf(UnknownEvent.class, event);
}

@Test
void missingPostType() {
    assertInstanceOf(UnknownEvent.class, EventParser.parse("{\"time\":1}"));
}
```

协议会演进，实现会加字段，SDK 不能因此崩溃。

### 4. 异常路径也要断言

```java
@Test
void failedResponseThrowsApiException() {
    ApiException exception = assertThrows(ApiException.class,
            () -> client.getGroupInfo(999L, false));
    assertEquals(1404, exception.getRetcode());
    assertEquals("get_group_info", exception.getAction());
}
```

## 常见测试陷阱

### 端口写死导致 flaky

**错误**：

```java
new WsReverseServer("127.0.0.1", 6701, ...);   // 端口冲突就挂
```

**正确**：传 0 让系统分配，再从 `getPort()` 读实际值。

```java
server = new WsReverseServer("127.0.0.1", 0, ...);
server.start();
int port = awaitPort(server);     // 轮询直到 > 0
```

### 异步分发导致断言时机不对

`EventBus` 默认同步分发（`new EventBus()` 的 executor 为 null），但 `Bot` 默认异步。写测试时：

```java
// 要同步断言就用 latch
CountDownLatch latch = new CountDownLatch(1);
bus.on(GroupMessageEvent.class, e -> latch.countDown());
bus.dispatch(event);
assertTrue(latch.await(5, TimeUnit.SECONDS));

// 或者显式关掉异步
Bot bot = Bot.builder().asyncDispatch(false).build();
```

### 忘记清理资源导致 JVM 不退出

每个测试类都要在 `@AfterEach` 里关掉自己创建的东西：

```java
@AfterEach
void tearDown() {
    if (client != null) client.close();
    if (server != null) server.close();
}
```

否则 Java-WebSocket 的线程会一直活着（虽然是 daemon，但会干扰下一个测试的端口）。

### 假服务端的回复逻辑要覆盖足够分支

`HttpApiClientTest.Handler` 里按 action 分支返回不同数据，包括：

- 正常成功
- `status=failed` + `retcode=1404`
- HTTP 500

这样才能测到 `ApiSupport.execute` 的三条路径。

## 加新测试的模板

```java
package cn.mcdcs.onebot.xxx;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MyFeatureTest {

    @BeforeEach
    void setUp() { }

    @AfterEach
    void tearDown() { }

    @Test
    @DisplayName("用中文描述行为，而不是方法名")
    void behaviorInChinese() {
        // given
        // when
        // then
    }
}
```

项目风格：

- `@DisplayName` 写中文，直接说「会怎样」
- 断言用 `assertEquals` / `assertTrue` / `assertThrows`
- 一个测试只验证一件事
- 不 mock 自己写的类，用真实对象 + 假端点

## 覆盖率不是目标

本项目不追求行覆盖率数字，而是追求**协议条款覆盖**：

- 每条转义规则有用例
- 每种事件类型有用例
- 每个 API 的参数拼装有断言
- 每条异常路径有断言

`EventParserTest` 的 23 个用例逐一对应协议 `event/*.md` 的每一节，这比覆盖率报告有用。

## CI 建议

```yaml
- run: mvn -B verify
```

`verify` 阶段会额外跑 animal-sniffer，能拦住「在 Java 8 项目里误用 Java 9+ API」这类问题。这个检查比编译更重要，因为 `source/target 1.8` 只校验语法，不校验 API。
