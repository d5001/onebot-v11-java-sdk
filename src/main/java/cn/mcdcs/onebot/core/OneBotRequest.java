package cn.mcdcs.onebot.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * 一次 RPC 调用的请求体，对应协议 {@code communication/ws.md} 中的
 * {@code {"action": ..., "params": {...}, "echo": ...}}。
 */
public final class OneBotRequest {

    private final String action;
    private final JsonObject params;
    private final JsonElement echo;

    public OneBotRequest(String action, JsonObject params, JsonElement echo) {
        if (action == null || action.trim().isEmpty()) {
            throw new IllegalArgumentException("action 不能为空");
        }
        this.action = action;
        this.params = params;
        this.echo = echo;
    }

    public static OneBotRequest of(String action, JsonObject params) {
        return new OneBotRequest(action, params, null);
    }

    public String getAction() {
        return action;
    }

    public JsonObject getParams() {
        return params;
    }

    public JsonElement getEcho() {
        return echo;
    }

    public JsonObject toJsonObject() {
        JsonObject object = new JsonObject();
        object.addProperty("action", action);
        if (params != null && params.size() > 0) {
            object.add("params", params);
        }
        if (echo != null && !echo.isJsonNull()) {
            object.add("echo", echo);
        }
        return object;
    }

    public String toJson() {
        return toJsonObject().toString();
    }

    @Override
    public String toString() {
        return toJson();
    }
}
