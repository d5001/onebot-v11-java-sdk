package cn.mcdcs.onebot.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;

import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.internal.Json;

/**
 * API 响应，对应协议 {@code api/README.md} 的
 * {@code {"status": "ok", "retcode": 0, "data": {...}}}。
 *
 * <p>解析时对缺失字段做了容错：{@code status} 缺失时按 {@code retcode} 推断，
 * {@code data} 缺失时视为 {@code null}。</p>
 */
public final class OneBotResponse {

    private final Status status;
    private final int retcode;
    private final JsonElement data;
    private final JsonElement echo;
    private final String raw;

    public OneBotResponse(Status status, int retcode, JsonElement data, JsonElement echo, String raw) {
        this.status = status == null ? Status.UNKNOWN : status;
        this.retcode = retcode;
        this.data = data == null ? JsonNull.INSTANCE : data;
        this.echo = echo == null ? JsonNull.INSTANCE : echo;
        this.raw = raw;
    }

    // ------------------------------------------------------------------
    // 解析
    // ------------------------------------------------------------------

    public static OneBotResponse parse(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new TransportException("收到空响应");
        }
        JsonObject object;
        try {
            object = Json.parseObject(json);
        } catch (RuntimeException e) {
            String preview = json.length() > 200 ? json.substring(0, 200) + "..." : json;
            throw new TransportException("响应不是合法 JSON: " + preview, e);
        }
        return parse(object);
    }

    public static OneBotResponse parse(JsonObject object) {
        if (object == null) {
            throw new TransportException("响应为 null");
        }
        JsonElement statusElement = object.get("status");
        String statusText = statusElement != null && statusElement.isJsonPrimitive()
                ? statusElement.getAsString() : null;

        int retcode = -1;
        JsonElement retcodeElement = object.get("retcode");
        if (retcodeElement != null && retcodeElement.isJsonPrimitive()) {
            try {
                retcode = retcodeElement.getAsInt();
            } catch (RuntimeException ignored) {
                retcode = -1;
            }
        }

        Status status;
        if (statusText != null) {
            status = Status.from(statusText);
        } else if (retcode == RetCode.SUCCESS) {
            status = Status.OK;
        } else if (retcode == RetCode.ASYNC) {
            status = Status.ASYNC;
        } else {
            status = Status.UNKNOWN;
        }

        JsonElement data = object.has("data") ? object.get("data") : JsonNull.INSTANCE;
        JsonElement echo = object.has("echo") ? object.get("echo") : JsonNull.INSTANCE;
        return new OneBotResponse(status, retcode, data, echo, object.toString());
    }

    // ------------------------------------------------------------------
    // 状态
    // ------------------------------------------------------------------

    public Status getStatus() {
        return status;
    }

    public int getRetcode() {
        return retcode;
    }

    public JsonElement getData() {
        return data;
    }

    public JsonElement getEcho() {
        return echo;
    }

    /** 原始响应文本，排查问题时有用。 */
    public String getRaw() {
        return raw;
    }

    /**
     * 是否成功。
     *
     * <p>以 {@code status} 为准；同时容忍未返回 {@code retcode} 的实现
     * （缺失时解析为 {@code -1}），避免把成功的响应误判为失败。</p>
     */
    public boolean isOk() {
        return status == Status.OK && (retcode == RetCode.SUCCESS || retcode < 0);
    }

    public boolean isAsync() {
        return status == Status.ASYNC;
    }

    public boolean isFailed() {
        return status == Status.FAILED || (!isOk() && !isAsync());
    }

    public boolean isSuccess() {
        return isOk() || isAsync();
    }

    public String describeRetcode() {
        return RetCode.describe(retcode);
    }

    // ------------------------------------------------------------------
    // 数据读取
    // ------------------------------------------------------------------

    public boolean hasData() {
        return data != null && !data.isJsonNull();
    }

    public JsonObject getDataAsObject() {
        return hasData() && data.isJsonObject() ? data.getAsJsonObject() : null;
    }

    public JsonArray getDataAsArray() {
        return hasData() && data.isJsonArray() ? data.getAsJsonArray() : null;
    }

    public String getDataAsString() {
        return hasData() && data.isJsonPrimitive() ? data.getAsString() : null;
    }

    public long getDataAsLong(long defaultValue) {
        if (!hasData() || !data.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            return data.getAsLong();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    public int getDataAsInt(int defaultValue) {
        if (!hasData() || !data.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            return data.getAsInt();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    public boolean getDataAsBoolean(boolean defaultValue) {
        if (!hasData() || !data.isJsonPrimitive()) {
            return defaultValue;
        }
        JsonPrimitive primitive = data.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        try {
            return primitive.getAsInt() != 0;
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    /**
     * 把 {@code data} 反序列化成指定类型；{@code data} 为 null 时返回 {@code null}。
     */
    public <T> T getData(Class<T> type) {
        if (!hasData()) {
            return null;
        }
        return Json.fromJson(data, type);
    }

    public <T> T getData(TypeToken<T> type) {
        if (!hasData()) {
            return null;
        }
        return Json.fromJson(data, type);
    }

    /**
     * 读取 {@code data} 里的某个字段，例如 {@code message_id}。
     */
    public JsonElement getDataField(String name) {
        JsonObject object = getDataAsObject();
        return object == null ? null : object.get(name);
    }

    public long getDataFieldAsLong(String name, long defaultValue) {
        JsonElement element = getDataField(name);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return defaultValue;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean() ? 1L : 0L;
        }
        try {
            return element.getAsLong();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    /**
     * 读取布尔字段，兼容 {@code true}/{@code false}、{@code 1}/{@code 0}、
     * {@code "yes"}/{@code "no"} 三种写法。
     */
    public boolean getDataFieldAsBoolean(String name, boolean defaultValue) {
        JsonElement element = getDataField(name);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return defaultValue;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        String text = primitive.getAsString();
        if ("yes".equalsIgnoreCase(text) || "true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("no".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
            return false;
        }
        try {
            return primitive.getAsInt() != 0;
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    @Override
    public String toString() {
        return raw != null ? raw : "OneBotResponse{status=" + status + ", retcode=" + retcode + '}';
    }
}
