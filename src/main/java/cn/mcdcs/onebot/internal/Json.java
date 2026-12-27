package cn.mcdcs.onebot.internal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;

import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageJson;
import cn.mcdcs.onebot.message.MessageSegment;

/**
 * 全库统一的 Gson 实例。
 *
 * <p>关键配置：</p>
 * <ul>
 *   <li>{@code disableHtmlEscaping()}：避免把 {@code = & < >} 写成 {@code \u003d} 之类的
 *       转义序列，保持 CQ 码 / URL 在报文里可读</li>
 *   <li>注册 {@link Message} 与 {@link MessageSegment} 适配器，使消息既能作为参数被序列化，
 *       也能从响应/事件的三态 {@code message} 字段反序列化</li>
 * </ul>
 */
public final class Json {

    private static final Gson GSON = new GsonBuilder()
            .disableHtmlEscaping()
            .registerTypeAdapter(Message.class, new MessageJson.MessageAdapter())
            .registerTypeAdapter(MessageSegment.class, new MessageJson.SegmentAdapter())
            .create();

    private Json() {
    }

    public static Gson gson() {
        return GSON;
    }

    public static JsonElement parse(String json) {
        return JsonParser.parseString(json);
    }

    public static JsonObject parseObject(String json) {
        JsonElement element = JsonParser.parseString(json);
        if (element == null || !element.isJsonObject()) {
            throw new JsonSyntaxException("期望 JSON 对象，实际为: " + abbreviate(json));
        }
        return element.getAsJsonObject();
    }

    public static String toJson(Object value) {
        return GSON.toJson(value);
    }

    public static JsonElement toJsonTree(Object value) {
        return GSON.toJsonTree(value);
    }

    public static JsonObject toJsonObject(Object value) {
        JsonElement element = GSON.toJsonTree(value);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }

    public static <T> T fromJson(String json, Class<T> type) {
        return GSON.fromJson(json, type);
    }

    public static <T> T fromJson(JsonElement json, Class<T> type) {
        return GSON.fromJson(json, type);
    }

    public static <T> T fromJson(JsonElement json, TypeToken<T> type) {
        return GSON.fromJson(json, type.getType());
    }

    public static <T> T fromJson(JsonElement json, Type type) {
        return GSON.fromJson(json, type);
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "null";
        }
        String trimmed = text.trim();
        return trimmed.length() <= 200 ? trimmed : trimmed.substring(0, 200) + "...";
    }
}
