package cn.mcdcs.onebot.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.ApiException;
import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.api.impl.HttpApiClient;
import cn.mcdcs.onebot.core.OneBotResponse;
import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageSegment;
import cn.mcdcs.onebot.model.GroupInfo;
import cn.mcdcs.onebot.model.LoginInfo;

/**
 * 正向 HTTP 的端到端测试：本地起一个假的 OneBot HTTP 服务端，
 * 验证请求路径、鉴权头、参数序列化与响应解析。
 */
class HttpApiClientTest {

    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private HttpServer server;
    private String baseUrl;
    private final Map<String, String> lastRequest = new ConcurrentHashMap<String, String>();
    private final Map<String, String> lastAuth = new ConcurrentHashMap<String, String>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", new Handler());
        server.setExecutor(null);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("get_login_info 正常返回")
    void getLoginInfo() {
        HttpApiClient client = new HttpApiClient(baseUrl);
        LoginInfo info = client.getLoginInfo();
        assertNotNull(info);
        assertEquals(Long.valueOf(10001000L), info.getUserId());
        assertEquals("小不点", info.getNickname());
    }

    @Test
    @DisplayName("调用会带上 Bearer access token")
    void sendsAuthorizationHeader() {
        HttpApiClient client = new HttpApiClient(baseUrl, "kSLuTF2GC2Q4q4ugm3");
        client.getLoginInfo();
        assertEquals("Bearer kSLuTF2GC2Q4q4ugm3", lastAuth.get("get_login_info"));
    }

    @Test
    @DisplayName("未配置 token 时不带鉴权头")
    void noAuthorizationHeaderWhenNoToken() {
        new HttpApiClient(baseUrl).getLoginInfo();
        assertEquals(null, lastAuth.get("get_login_info"));
    }

    @Test
    @DisplayName("发送消息时 message 参数是数组格式")
    void sendGroupMessageSerializesMessageAsArray() {
        HttpApiClient client = new HttpApiClient(baseUrl);
        long messageId = client.sendGroupMsg(123456L,
                Message.of(MessageSegment.at(10001000L), MessageSegment.text(" 你好")));
        assertEquals(9001L, messageId);

        JsonObject sent = Json.parseObject(lastRequest.get("send_group_msg"));
        assertEquals(123456L, sent.get("group_id").getAsLong());
        assertTrue(sent.get("message").isJsonArray(), sent.toString());
        assertEquals(2, sent.getAsJsonArray("message").size());
        assertEquals("at", sent.getAsJsonArray("message").get(0)
                .getAsJsonObject().get("type").getAsString());
    }

    @Test
    @DisplayName("需要参数的接口会正确传递参数")
    void passesParameters() {
        HttpApiClient client = new HttpApiClient(baseUrl);
        GroupInfo info = client.getGroupInfo(555L, true);
        assertEquals(Long.valueOf(555L), info.getGroupId());

        JsonObject sent = Json.parseObject(lastRequest.get("get_group_info"));
        assertEquals(555L, sent.get("group_id").getAsLong());
        assertTrue(sent.get("no_cache").getAsBoolean());
    }

    @Test
    @DisplayName("没有参数的接口发送空对象")
    void emptyParamsForNoArgAction() {
        new HttpApiClient(baseUrl).getFriendList();
        assertEquals("{}", lastRequest.get("get_friend_list"));
    }

    @Test
    @DisplayName("status=failed 抛出 ApiException 并带 retcode")
    void failedResponseThrowsApiException() {
        HttpApiClient client = new HttpApiClient(baseUrl);
        ApiException exception = assertThrows(ApiException.class, () -> client.getGroupInfo(999L, false));
        assertEquals(1404, exception.getRetcode());
        assertEquals("get_group_info", exception.getAction());
    }

    @Test
    @DisplayName("HTTP 500 抛出 TransportException")
    void httpErrorThrowsTransportException() {
        HttpApiClient client = new HttpApiClient(baseUrl);
        assertThrows(TransportException.class, () -> client.getGroupInfo(500L, false));
    }

    @Test
    @DisplayName("连接不上的地址抛出 TransportException")
    void unreachableThrowsTransportException() {
        HttpApiClient client = new HttpApiClient("http://127.0.0.1:1", null, 500L);
        assertThrows(TransportException.class, client::getLoginInfo);
    }

    @Test
    @DisplayName("baseUrl 结尾多余的斜杠会被规范化")
    void normalizesTrailingSlash() {
        HttpApiClient client = new HttpApiClient(baseUrl + "///");
        assertEquals(baseUrl, client.getBaseUrl());
        assertTrue(client.ping());
    }

    @Test
    @DisplayName("自定义 action 也能透传")
    void customAction() {
        HttpApiClient client = new HttpApiClient(baseUrl);
        OneBotResponse response = client.call("my_custom_action",
                Json.parseObject("{\"a\":1}"), cn.mcdcs.onebot.core.CallOptions.DEFAULT);
        assertTrue(response.isOk());
    }

    private final class Handler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            String action = path.startsWith("/") ? path.substring(1) : path;
            lastRequest.put(action, readFully(exchange.getRequestBody()));
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (auth != null) {
                lastAuth.put(action, auth);
            }
            byte[] body;
            int statusCode = 200;

            if ("get_login_info".equals(action)) {
                body = utf8("{\"status\":\"ok\",\"retcode\":0,\"data\":"
                        + "{\"user_id\":10001000,\"nickname\":\"小不点\"}}");
            } else if ("send_group_msg".equals(action)
                    || "send_private_msg".equals(action)
                    || "send_msg".equals(action)) {
                body = utf8("{\"status\":\"ok\",\"retcode\":0,\"data\":{\"message_id\":9001}}");
            } else if ("get_friend_list".equals(action)) {
                body = utf8("{\"status\":\"ok\",\"retcode\":0,\"data\":[]}");
            } else if ("get_group_info".equals(action)) {
                if (lastRequest.get(action).contains("999")) {
                    body = utf8("{\"status\":\"failed\",\"retcode\":1404,\"data\":null}");
                } else if (lastRequest.get(action).contains("500")) {
                    statusCode = 500;
                    body = utf8("{\"error\":\"boom\"}");
                } else {
                    body = utf8("{\"status\":\"ok\",\"retcode\":0,\"data\":"
                            + "{\"group_id\":555,\"group_name\":\"测试群\","
                            + "\"member_count\":3,\"max_member_count\":200}}");
                }
            } else {
                body = utf8("{\"status\":\"ok\",\"retcode\":0,\"data\":null}");
            }

            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(statusCode, body.length);
            OutputStream output = exchange.getResponseBody();
            output.write(body);
            output.close();
            exchange.close();
        }
    }

    private static byte[] utf8(String text) {
        return text.getBytes(UTF_8);
    }

    private static String readFully(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        while ((read = input.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        input.close();
        return new String(buffer.toByteArray(), UTF_8);
    }
}
