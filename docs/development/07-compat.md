# Java 8 兼容

## 目标

- 源码：`maven.compiler.source=1.8` / `target=1.8`
- 字节码：`major version: 52`
- API：只能调用 Java 8 存在的公开 API

前两者编译器会保证，**第三者编译器不保证**——在 JDK 21 上编译 `source=1.8`，仍然可以随意调用 `List.of(...)`，因为编译器的 bootclasspath 是 JDK 21。所以需要 animal-sniffer。

## 双重保障

### 1. 编译目标

```xml
<maven.compiler.source>1.8</maven.compiler.source>
<maven.compiler.target>1.8</maven.compiler.target>
```

保证生成的字节码能在 Java 8 的 JVM 上加载。

### 2. API 校验

```xml
<plugin>
    <groupId>org.codehaus.mojo</groupId>
    <artifactId>animal-sniffer-maven-plugin</artifactId>
    <version>1.23</version>
    <configuration>
        <signature>
            <groupId>org.codehaus.mojo.signature</groupId>
            <artifactId>java18</artifactId>
            <version>1.0</version>
        </signature>
    </configuration>
    <executions>
        <execution>
            <phase>verify</phase>
            <goals><goal>check</goal></goals>
        </execution>
    </executions>
</plugin>
```

跑 `mvn verify` 时，如果用了 Java 9+ 才有的类或方法，会直接报错并指出具体位置。

**为什么不用 `maven.compiler.release=8`**：`release` 参数要求 JDK 9+，在 JDK 8 上构建会失败。本库需要在 JDK 8/11/17/21 上都能构建，所以用 source/target + animal-sniffer 的组合。

## 红线清单

### 语言特性

| 不可用 | 出现版本 | 替代 |
| --- | --- | --- |
| `var` 局部变量推断 | 10 | 写完整类型 |
| `record` | 16 | 普通类 + getter |
| switch 表达式 `->` | 14 | 传统 `switch/case` |
| 文本块 `"""` | 15 | 字符串拼接 |
| `instanceof` 模式匹配 | 16 | 显式强制转换 |
| sealed class | 17 | 普通继承 |
| 增强 for 里的 `var` | 10 | 显式类型 |

### 标准库 API

| 不可用 | 出现版本 | 本库替代 |
| --- | --- | --- |
| `List.of` / `Map.of` / `Set.of` | 9 | `new ArrayList<>()` / `Collections.unmodifiableList` |
| `String.isBlank` | 11 | `trim().isEmpty()` |
| `String.strip` | 11 | `trim()`（或自己实现 Unicode strip） |
| `String.repeat` | 11 | `StringBuilder` 循环 |
| `InputStream.readAllBytes` | 9 | 自写 `ByteArrayOutputStream` 循环 |
| `HttpClient` | 11 | `HttpURLConnection` |
| `CompletableFuture.orTimeout` | 9 | `future.get(timeout, unit)` |
| `Optional.isEmpty` | 11 | `!optional.isPresent()` |
| `Files.readString` / `writeString` | 11 | `Files.readAllBytes` + `String` 构造 |
| `Objects.requireNonNullElse` | 9 | 手写三元判断 |
| `ProcessHandle` | 9 | 不用（本库无需求） |
| `Flow`（响应式流） | 9 | 不用 |
| `StackWalker` | 9 | 不用 |

### 已检查的几处关键位置

| 文件 | 潜在坑 | 实际写法 |
| --- | --- | --- |
| `HttpApiClient` | 读响应体 | `ByteArrayOutputStream` 循环，不用 `readAllBytes` |
| `WsApiClient` | 等待响应 | `future.get(timeout)`，不用 `orTimeout` |
| `SignatureVerifier` | 十六进制编码 | 手写 `toHex`，不用 `HexFormat` |
| `HttpPostServer` | 读请求体 | 同上自写读流 |
| 所有集合 | 创建不可变集合 | `Collections.unmodifiableList(new ArrayList<>(...))` |
| `Bot` | 判断是否为空 | `ap.isEmpty()`，不用 `isEmpty()` 之外的 Java 11 方法 |

### Gson 的版本要求

`JsonParser.parseString(...)` 是 Gson 2.8.6+ 的静态方法，替代了已废弃的 `new JsonParser().parse(...)`。Gson 2.10.1 支持 Java 7+，兼容。

不要用 `GsonBuilder.setStrictness(...)`（2.11+ 才需要，2.10 没有）。

## 字节码验证

```bash
mvn -q package
javap -verbose -cp target/classes cn.mcdcs.onebot.Bot | grep major
#  major version: 52
```

`52` = Java 8。如果看到 `55`（11）、`61`（17）、`65`（21），说明编译目标没生效，检查 pom 的 compiler 配置是否被 IDE 覆盖。

## 在 Java 8 上运行

```bash
mvn -q package
java -cp target/classes:$(mvn -q dependency:build-classpath -Dmdep.outputFile=/dev/stdout) \
     cn.mcdcs.onebot.demo.EchoBot
```

依赖 `Java-WebSocket 1.5.6` 要求 Java 8+，`gson 2.10.1` 要求 Java 7+，都满足。

## 升级到更高版本

源码没有用到 Java 8 之后的语法，升级只需改 pom：

```xml
<maven.compiler.source>11</maven.compiler.source>
<maven.compiler.target>11</maven.compiler.target>
```

同时把 animal-sniffer 的 signature 换成 `java11`：

```xml
<artifactId>java11</artifactId>
<version>1.0</version>
```

或者干脆删掉 animal-sniffer（如果你不再需要兼容旧版本）。

升级后可以顺手用上新特性：

| 位置 | 可优化点 | 收益 |
| --- | --- | --- |
| `HttpApiClient` 读流 | `readAllBytes()` | 少 8 行 |
| `SignatureVerifier.toHex` | `HexFormat.of().formatHex` | 少 10 行 |
| `WsApiClient` 超时 | `future.orTimeout(t, unit)` | 少一个 catch 分支 |
| `BotBuilder` | `List.of()` 构建不可变列表 | 语义更清楚 |
| 匿名内部类 | lambda | 可读性 |
| `HttpPostServer` | 用 `HttpClient` 替代 `HttpURLConnection` | 支持 HTTP/2、更简洁 |

但这些都不是必须的，**保持 Java 8 兼容是当前的设计约束**。

## 常见问题

### 为什么不用 `maven.compiler.release`

`release` 需要 JDK 9+。本库要能在 JDK 8 上构建（有些用户 CI 还在用 JDK 8），所以不能用。

### animal-sniffer 报错但我确实需要那个 API

说明你在破坏 Java 8 兼容。两个选择：

1. 用 Java 8 的写法重写（推荐）
2. 把那个类隔离到单独的模块/可选依赖里，并在文档中标注最低 Java 版本

不要简单地把类加进 `<ignores>`，那只是屏蔽检查，运行时仍会 `NoSuchMethodError`。

### JDK 8 编译时提示 "source value 8 is obsolete"

这是 JDK 21 的警告，不影响构建。想消掉的话可以加 `-Xlint:-options`，但没必要。

### 我用 JDK 8 构建，测试跑不起来

JUnit 5.10 要求 Java 8+，本身没问题。但 Maven Surefire 3.2.5 在 JDK 8 上运行 JUnit 5 需要确认没有用到 JDK 9+ 的反射 API——本项目实测在 JDK 8/11/17/21 上都通过。

如果遇到问题，把 surefire 降到 `3.0.0-M7`，它对 JDK 8 更宽容。
