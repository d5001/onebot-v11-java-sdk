package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

import cn.mcdcs.onebot.message.Message;

/**
 * {@code get_msg} 的响应数据。
 */
public final class MessageDetail {

    @SerializedName("time")
    private Long time;

    @SerializedName("message_type")
    private String messageType;

    @SerializedName("message_id")
    private Long messageId;

    @SerializedName("real_id")
    private Long realId;

    @SerializedName("sender")
    private MessageSender sender;

    @SerializedName("message")
    private Message message;

    public Long getTime() {
        return time;
    }

    public String getMessageType() {
        return messageType;
    }

    public Long getMessageId() {
        return messageId;
    }

    public Long getRealId() {
        return realId;
    }

    public MessageSender getSender() {
        return sender;
    }

    public Message getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "MessageDetail{messageId=" + messageId + ", messageType=" + messageType
                + ", message=" + message + '}';
    }
}
