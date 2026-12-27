package cn.mcdcs.onebot.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageSegment;

/**
 * API 参数构建器，保证 {@code message} 类型参数按数组格式序列化。
 */
public final class Params {

    private final JsonObject json = new JsonObject();

    private Params() {
    }

    public static Params create() {
        return new Params();
    }

    public JsonObject toJson() {
        return json;
    }

    public boolean isEmpty() {
        return json.size() == 0;
    }

    public Params put(String key, String value) {
        if (key != null && value != null) {
            json.addProperty(key, value);
        }
        return this;
    }

    public Params put(String key, Number value) {
        if (key != null && value != null) {
            json.addProperty(key, value);
        }
        return this;
    }

    public Params put(String key, Boolean value) {
        if (key != null && value != null) {
            json.addProperty(key, value);
        }
        return this;
    }

    public Params put(String key, JsonElement value) {
        if (key != null && value != null) {
            json.add(key, value);
        }
        return this;
    }

    public Params put(String key, Message value) {
        if (key != null && value != null) {
            json.add(key, Json.toJsonTree(value));
        }
        return this;
    }

    public Params put(String key, MessageSegment value) {
        if (key != null && value != null) {
            json.add(key, value.toJson());
        }
        return this;
    }

    /**
     * 兜底重载：任意对象交给 Gson 序列化。
     */
    public Params put(String key, Object value) {
        if (key != null && value != null) {
            json.add(key, Json.toJsonTree(value));
        }
        return this;
    }

    public Params remove(String key) {
        json.remove(key);
        return this;
    }

    public Params putIfPresent(String key, String value) {
        return value == null ? this : put(key, value);
    }

    public Params putIfPresent(String key, Number value) {
        return value == null ? this : put(key, value);
    }

    public Params putIfPresent(String key, Message value) {
        return value == null ? this : put(key, value);
    }

    @Override
    public String toString() {
        return json.toString();
    }
}
