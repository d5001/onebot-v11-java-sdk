package cn.mcdcs.onebot.event;

import com.google.gson.JsonObject;

/**
 * 无法识别的事件类型，保留原始 JSON 以保证向前兼容。
 *
 * <p>当 OneBot 实现新增了协议未定义的事件时，SDK 不会丢弃它，
 * 而是包装成这个类型继续分发。</p>
 */
public final class UnknownEvent extends OneBotEvent {

    @Override
    public String getEventType() {
        JsonObject raw = getRaw();
        String postType = getPostType();
        return "unknown." + (postType == null ? "null" : postType)
                + (raw != null && raw.has("notice_type")
                ? "(" + raw.get("notice_type").getAsString() + ")" : "");
    }
}
