package cn.mcdcs.onebot.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.message.Message;

/**
 * HTTP POST 模式下的「快速操作」。
 *
 * <p>协议 {@code communication/http-post.md}：事件上报的后端可以在响应正文里
 * 直接指定简单操作，例如 {@code {"reply": "嗨～"}}、{@code {"ban": true}}。
 * 每个字段都是可选的，只有显式设置过的字段才会出现在响应 JSON 里。</p>
 *
 * <p>不同事件支持的操作不同，详见 {@code event/message.md}、
 * {@code event/request.md} 的「快速操作」小节。</p>
 */
public final class QuickOperation {

    private JsonElement reply;
    private Boolean autoEscape;
    private Boolean atSender;
    private Boolean delete;
    private Boolean kick;
    private Boolean ban;
    private Long banDuration;
    private Boolean approve;
    private String remark;
    private String reason;

    public static QuickOperation create() {
        return new QuickOperation();
    }

    /** 不执行任何操作。 */
    public static QuickOperation none() {
        return new QuickOperation();
    }

    public QuickOperation reply(String text) {
        this.reply = new com.google.gson.JsonPrimitive(text == null ? "" : text);
        return this;
    }

    public QuickOperation reply(Message message) {
        this.reply = message == null ? null : Json.toJsonTree(message);
        return this;
    }

    public QuickOperation autoEscape(boolean value) {
        this.autoEscape = value;
        return this;
    }

    /** 群消息专用：在回复开头 @ 发送者。 */
    public QuickOperation atSender(boolean value) {
        this.atSender = value;
        return this;
    }

    /** 群消息专用：撤回该条消息。 */
    public QuickOperation delete(boolean value) {
        this.delete = value;
        return this;
    }

    /** 群消息专用：把发送者踢出群。 */
    public QuickOperation kick(boolean value) {
        this.kick = value;
        return this;
    }

    /** 群消息专用：禁言发送者。 */
    public QuickOperation ban(boolean value) {
        this.ban = value;
        return this;
    }

    /** 群消息专用：禁言时长，单位秒，默认 30 分钟。 */
    public QuickOperation banDuration(long seconds) {
        this.banDuration = seconds;
        return this;
    }

    /** 请求事件专用：是否同意。 */
    public QuickOperation approve(boolean value) {
        this.approve = value;
        return this;
    }

    /** 加好友请求专用：同意后的备注。 */
    public QuickOperation remark(String value) {
        this.remark = value;
        return this;
    }

    /** 加群请求专用：拒绝理由。 */
    public QuickOperation reason(String value) {
        this.reason = value;
        return this;
    }

    public boolean isEmpty() {
        return reply == null && autoEscape == null && atSender == null && delete == null
                && kick == null && ban == null && banDuration == null && approve == null
                && remark == null && reason == null;
    }

    /**
     * 序列化成响应正文，只包含已设置的字段。
     */
    public JsonObject toJson() {
        JsonObject object = new JsonObject();
        if (reply != null) {
            object.add("reply", reply);
        }
        if (autoEscape != null) {
            object.addProperty("auto_escape", autoEscape);
        }
        if (atSender != null) {
            object.addProperty("at_sender", atSender);
        }
        if (delete != null) {
            object.addProperty("delete", delete);
        }
        if (kick != null) {
            object.addProperty("kick", kick);
        }
        if (ban != null) {
            object.addProperty("ban", ban);
        }
        if (banDuration != null) {
            object.addProperty("ban_duration", banDuration);
        }
        if (approve != null) {
            object.addProperty("approve", approve);
        }
        if (remark != null) {
            object.addProperty("remark", remark);
        }
        if (reason != null) {
            object.addProperty("reason", reason);
        }
        return object;
    }

    @Override
    public String toString() {
        return toJson().toString();
    }
}
