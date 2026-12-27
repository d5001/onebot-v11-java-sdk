package cn.mcdcs.onebot.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.model.LoginInfo;

/**
 * 响应解析与参数拼装。
 */
class ResponseTest {

    @Test
    @DisplayName("成功响应")
    void parseOkResponse() {
        OneBotResponse response = OneBotResponse.parse(
                "{\"status\":\"ok\",\"retcode\":0,\"data\":{\"user_id\":10001000,\"nickname\":\"小不点\"}}");
        assertTrue(response.isOk());
        assertTrue(response.isSuccess());
        assertFalse(response.isFailed());

        LoginInfo info = response.getData(LoginInfo.class);
        assertNotNull(info);
        assertEquals(Long.valueOf(10001000L), info.getUserId());
        assertEquals("小不点", info.getNickname());
    }

    @Test
    @DisplayName("异步响应")
    void parseAsyncResponse() {
        OneBotResponse response = OneBotResponse.parse(
                "{\"status\":\"async\",\"retcode\":1,\"data\":null}");
        assertTrue(response.isAsync());
        assertTrue(response.isSuccess());
        assertFalse(response.isOk());
    }

    @Test
    @DisplayName("失败响应保留 retcode 与 data")
    void parseFailedResponse() {
        OneBotResponse response = OneBotResponse.parse(
                "{\"status\":\"failed\",\"retcode\":1404,\"data\":null}");
        assertTrue(response.isFailed());
        assertEquals(1404, response.getRetcode());
        assertEquals("接口不存在（对应 HTTP 404）", response.describeRetcode());
    }

    @Test
    @DisplayName("status 缺失时按 retcode 推断")
    void inferStatusFromRetcode() {
        assertEquals(Status.OK, OneBotResponse.parse("{\"retcode\":0}").getStatus());
        assertEquals(Status.ASYNC, OneBotResponse.parse("{\"retcode\":1}").getStatus());
        assertEquals(Status.UNKNOWN, OneBotResponse.parse("{\"retcode\":500}").getStatus());
    }

    @Test
    @DisplayName("data 缺失时返回 null 而不是抛异常")
    void missingData() {
        OneBotResponse response = OneBotResponse.parse("{\"status\":\"ok\",\"retcode\":0}");
        assertFalse(response.hasData());
        assertNull(response.getData(LoginInfo.class));
        assertNull(response.getDataAsObject());
        assertEquals(-1L, response.getDataAsLong(-1L));
    }

    @Test
    @DisplayName("从 data 里读取 message_id")
    void readMessageId() {
        OneBotResponse response = OneBotResponse.parse(
                "{\"status\":\"ok\",\"retcode\":0,\"data\":{\"message_id\":123456}}");
        assertEquals(123456L, response.getDataFieldAsLong("message_id", -1L));
    }

    @Test
    @DisplayName("布尔字段兼容 true 与 1")
    void booleanDataField() {
        assertEquals(1L, OneBotResponse.parse("{\"data\":{\"yes\":true}}")
                .getDataFieldAsLong("yes", 0L));
        assertEquals(1L, OneBotResponse.parse("{\"data\":{\"yes\":1}}")
                .getDataFieldAsLong("yes", 0L));
    }

    @Test
    @DisplayName("echo 原样返回")
    void echoRoundTrip() {
        OneBotResponse response = OneBotResponse.parse(
                "{\"status\":\"ok\",\"retcode\":0,\"data\":null,\"echo\":\"42\"}");
        assertEquals("42", response.getEcho().getAsString());
    }

    @Test
    @DisplayName("非法 JSON 抛出传输异常")
    void invalidJson() {
        try {
            OneBotResponse.parse("not json");
            org.junit.jupiter.api.Assertions.fail("应当抛出异常");
        } catch (cn.mcdcs.onebot.TransportException expected) {
            assertTrue(expected.getMessage().contains("不是合法 JSON"));
        }
    }

    @Test
    @DisplayName("Params 把 Message 序列化为数组")
    void paramsSerializeMessageAsArray() {
        Params params = Params.create()
                .put("group_id", 123L)
                .put("message", cn.mcdcs.onebot.message.Message.text("hi"))
                .put("auto_escape", false);

        com.google.gson.JsonObject json = params.toJson();
        assertEquals(123L, json.get("group_id").getAsLong());
        assertTrue(json.get("message").isJsonArray());
        assertFalse(json.get("auto_escape").getAsBoolean());
    }

    @Test
    @DisplayName("Params 忽略 null 值，保持报文干净")
    void paramsSkipNull() {
        Params params = Params.create()
                .put("a", (String) null)
                .putIfPresent("b", (String) null)
                .put("c", "v");
        assertEquals(1, params.toJson().size());
        assertEquals("v", params.toJson().get("c").getAsString());
    }

    @Test
    @DisplayName("CallOptions 按协议追加后缀")
    void callOptionsSuffix() {
        assertEquals("send_msg", CallOptions.DEFAULT.resolveAction("send_msg"));
        assertEquals("send_msg_async", CallOptions.async().resolveAction("send_msg"));
        assertEquals("send_msg_rate_limited", CallOptions.rateLimited().resolveAction("send_msg"));
        assertEquals("send_msg_rate_limited_async",
                CallOptions.async().withRateLimited(true).resolveAction("send_msg"));
    }

    @Test
    @DisplayName("OneBotRequest 结构符合 WebSocket RPC 定义")
    void requestShape() {
        OneBotRequest request = new OneBotRequest("send_group_msg",
                Params.create().put("group_id", 1L).toJson(),
                new com.google.gson.JsonPrimitive("1"));
        com.google.gson.JsonObject json = request.toJsonObject();
        assertEquals("send_group_msg", json.get("action").getAsString());
        assertEquals(1L, json.getAsJsonObject("params").get("group_id").getAsLong());
        assertEquals("1", json.get("echo").getAsString());
    }

    @Test
    @DisplayName("无参数时请求体不含 params")
    void requestWithoutParams() {
        com.google.gson.JsonObject json = OneBotRequest.of("get_login_info", null).toJsonObject();
        assertFalse(json.has("params"));
    }
}
