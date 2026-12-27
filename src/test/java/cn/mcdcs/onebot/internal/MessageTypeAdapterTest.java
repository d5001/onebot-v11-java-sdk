package cn.mcdcs.onebot.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageJson;
import cn.mcdcs.onebot.message.SegmentType;

/**
 * {@code message} 字段的三种形态都要能解析，序列化则恒为数组格式。
 */
class MessageTypeAdapterTest {

    @Test
    @DisplayName("字符串格式（CQ 码）")
    void parseFromString() {
        JsonElement element = Json.parse("\"[CQ:face,id=178]你好\"");
        Message message = MessageJson.fromJson(element);
        assertEquals(2, message.size());
        assertEquals(SegmentType.FACE, message.get(0).getType());
        assertEquals("你好", message.getPlainText());
    }

    @Test
    @DisplayName("消息段数组格式")
    void parseFromArray() {
        JsonElement element = Json.parse("[{\"type\":\"text\",\"data\":{\"text\":\"hi\"}},"
                + "{\"type\":\"image\",\"data\":{\"file\":\"1.jpg\"}}]");
        Message message = MessageJson.fromJson(element);
        assertEquals(2, message.size());
        assertEquals("1.jpg", message.get(1).getString("file"));
    }

    @Test
    @DisplayName("单个消息段对象")
    void parseFromObject() {
        JsonElement element = Json.parse("{\"type\":\"at\",\"data\":{\"qq\":\"100\"}}");
        Message message = MessageJson.fromJson(element);
        assertEquals(1, message.size());
        assertEquals("at", message.get(0).getType());
    }

    @Test
    @DisplayName("data 缺失时按空对象处理")
    void missingData() {
        JsonElement element = Json.parse("{\"type\":\"shake\"}");
        Message message = MessageJson.fromJson(element);
        assertNotNull(message.get(0).getData());
        assertEquals(0, message.get(0).getData().size());
    }

    @Test
    @DisplayName("null 与缺失字段都返回空消息")
    void nullSafe() {
        assertTrue(MessageJson.fromJson((JsonElement) null).isEmpty());
        assertTrue(MessageJson.fromJson(Json.parse("null")).isEmpty());
    }

    @Test
    @DisplayName("序列化恒为数组格式")
    void serializeAsArray() {
        Message message = Message.text("hi");
        JsonElement element = Json.toJsonTree(message);
        assertTrue(element.isJsonArray());
        assertEquals(1, element.getAsJsonArray().size());
    }

    @Test
    @DisplayName("作为 POJO 字段时可正确反序列化")
    void deserializeAsField() {
        String json = "{\"message\":\"纯文本\",\"font\":0}";
        Holder holder = Json.fromJson(Json.parse(json), Holder.class);
        assertNotNull(holder.getValue());
        assertEquals("纯文本", holder.getValue().getPlainText());
    }

    @Test
    @DisplayName("POJO 序列化时 message 输出为数组")
    void serializeAsField() {
        Holder holder = new Holder();
        holder.setValue(Message.text("纯文本"));
        JsonObject json = Json.toJsonTree(holder).getAsJsonObject();
        assertTrue(json.get("message").isJsonArray());
    }

    private static final class Holder {

        @com.google.gson.annotations.SerializedName("message")
        private Message value;

        Message getValue() {
            return value;
        }

        void setValue(Message value) {
            this.value = value;
        }
    }
}
