package cn.mcdcs.onebot.message;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import java.lang.reflect.Type;

/**
 * 消息与消息段的 JSON 编解码，注册进 Gson 后即可全方位互换。
 *
 * <p>反序列化支持协议允许的三种 {@code message} 形态：字符串（CQ 码）、
 * 消息段数组、单个消息段对象。序列化恒输出数组格式。</p>
 */
public final class MessageJson {

    private MessageJson() {
    }

    // ------------------------------------------------------------------
    // 转换
    // ------------------------------------------------------------------

    public static JsonObject toJson(MessageSegment segment) {
        return segment.toJson();
    }

    public static JsonArray toJsonArray(Message message) {
        JsonArray array = new JsonArray();
        if (message != null) {
            for (MessageSegment segment : message) {
                array.add(segment.toJson());
            }
        }
        return array;
    }

    public static MessageSegment fromJson(JsonObject object) {
        if (object == null || object.isJsonNull()) {
            return MessageSegment.text("");
        }
        JsonElement typeElement = object.get("type");
        String type = typeElement == null || typeElement.isJsonNull() ? "" : typeElement.getAsString();
        if (type.isEmpty()) {
            return MessageSegment.text("");
        }
        JsonObject data = new JsonObject();
        JsonElement dataElement = object.get("data");
        if (dataElement != null && dataElement.isJsonObject()) {
            data = dataElement.getAsJsonObject();
        }
        return new MessageSegment(type, data);
    }

    public static Message fromJsonArray(JsonArray array) {
        Message message = new Message();
        if (array != null) {
            for (JsonElement element : array) {
                if (element != null && element.isJsonObject()) {
                    message.add(fromJson(element.getAsJsonObject()));
                } else if (element != null && element.isJsonPrimitive()) {
                    message.add(MessageSegment.text(element.getAsString()));
                }
            }
        }
        return message;
    }

    /**
     * 三态解析：字符串 / 数组 / 单对象。
     */
    public static Message fromJson(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return Message.empty();
        }
        if (element.isJsonPrimitive()) {
            return CQCode.parse(element.getAsString());
        }
        if (element.isJsonArray()) {
            return fromJsonArray(element.getAsJsonArray());
        }
        if (element.isJsonObject()) {
            return Message.of(fromJson(element.getAsJsonObject()));
        }
        return Message.empty();
    }

    // ------------------------------------------------------------------
    // Gson 适配器
    // ------------------------------------------------------------------

    /** {@link Message} 的适配器：写数组，读三态。 */
    public static final class MessageAdapter implements JsonSerializer<Message>, JsonDeserializer<Message> {

        @Override
        public JsonElement serialize(Message src, Type typeOfSrc, JsonSerializationContext context) {
            return toJsonArray(src);
        }

        @Override
        public Message deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
                throws JsonParseException {
            return fromJson(json);
        }
    }

    /** {@link MessageSegment} 的适配器。 */
    public static final class SegmentAdapter
            implements JsonSerializer<MessageSegment>, JsonDeserializer<MessageSegment> {

        @Override
        public JsonElement serialize(MessageSegment src, Type typeOfSrc, JsonSerializationContext context) {
            return toJson(src);
        }

        @Override
        public MessageSegment deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
                throws JsonParseException {
            if (json != null && json.isJsonObject()) {
                return fromJson(json.getAsJsonObject());
            }
            throw new JsonParseException("无法解析消息段: " + json);
        }
    }
}
