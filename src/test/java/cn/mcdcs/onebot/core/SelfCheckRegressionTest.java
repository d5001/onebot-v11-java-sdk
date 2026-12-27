package cn.mcdcs.onebot.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.message.Message;

/**
 * 针对自检发现的两处行为补的回归测试：
 * 1. {@code retcode} 缺失时不应把成功响应判成失败
 * 2. 字符串消息的 {@code auto_escape} 重载确实把该参数传给服务端
 */
class SelfCheckRegressionTest {

    @Test
    @DisplayName("status=ok 但 retcode 缺失时仍算成功")
    void okWithoutRetcode() {
        OneBotResponse response = OneBotResponse.parse("{\"status\":\"ok\",\"data\":{\"user_id\":1}}");
        assertTrue(response.isOk(), "缺失 retcode 不应判为失败");
        assertTrue(response.isSuccess());
        assertFalse(response.isFailed());
        assertEquals(1L, response.getDataFieldAsLong("user_id", -1L));
    }

    @Test
    @DisplayName("status=ok 且 retcode=0 仍是成功")
    void okWithZeroRetcode() {
        assertTrue(OneBotResponse.parse("{\"status\":\"ok\",\"retcode\":0}").isOk());
    }

    @Test
    @DisplayName("status=failed 时无论 retcode 都算失败")
    void failedAlwaysFails() {
        OneBotResponse response = OneBotResponse.parse("{\"status\":\"failed\",\"retcode\":-1}");
        assertFalse(response.isOk());
        assertTrue(response.isFailed());
    }

    @Test
    @DisplayName("sendGroupMsg 的三参重载把 auto_escape 传给服务端")
    void sendGroupMsgWithAutoEscape() {
        RecordingApi api = new RecordingApi();
        api.sendGroupMsg(123L, "数组 [1,2,3]", true);

        JsonObject sent = api.lastParams;
        assertEquals(123L, sent.get("group_id").getAsLong());
        assertTrue(sent.get("auto_escape").getAsBoolean(), "auto_escape 应为 true");
        assertTrue(sent.get("message").isJsonArray(), "message 仍应是数组格式");
    }

    @Test
    @DisplayName("sendPrivateMsg 的三参重载同样生效")
    void sendPrivateMsgWithAutoEscape() {
        RecordingApi api = new RecordingApi();
        api.sendPrivateMsg(9L, "原样 [CQ:face,id=1]", false);

        JsonObject sent = api.lastParams;
        assertEquals(9L, sent.get("user_id").getAsLong());
        assertFalse(sent.get("auto_escape").getAsBoolean());
    }

    /** 只记录最后一次调用的假后端。 */
    private static final class RecordingApi implements OneBotApi {

        private final List<String> actions = new ArrayList<String>();
        private JsonObject lastParams;

        @Override
        public OneBotResponse call(String action, JsonObject params, CallOptions options) {
            actions.add(action);
            lastParams = params;
            return OneBotResponse.parse("{\"status\":\"ok\",\"retcode\":0,"
                    + "\"data\":{\"message_id\":1}}");
        }
    }

    @Test
    @DisplayName("Message 作为参数时不会被改成字符串格式")
    void messageStaysArray() {
        RecordingApi api = new RecordingApi();
        api.sendGroupMsg(1L, Message.text("hi"));
        assertTrue(api.lastParams.get("message").isJsonArray());
        assertEquals("hi", api.lastParams.getAsJsonArray("message").get(0)
                .getAsJsonObject().getAsJsonObject("data").get("text").getAsString());
    }
}
