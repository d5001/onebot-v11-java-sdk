package cn.mcdcs.onebot.event;

import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.model.MessageSender;

/**
 * 消息事件基类，对应协议 {@code event/message.md}。
 */
public abstract class MessageEvent extends OneBotEvent {

    private long messageId;
    private long userId;
    private String messageType;
    private String subType;
    private Message message;
    private String rawMessage;
    private int font;
    private MessageSender sender;

    /** 把消息真正发送出去，由私聊/群聊子类实现。 */
    public abstract long send(Message message);

    /** 回复一条纯文本。 */
    public long reply(String text) {
        return send(Message.text(text));
    }

    /** 回复一条富文本。 */
    public long reply(Message message) {
        return send(message);
    }

    /** 撤回本条消息。 */
    public void recall() {
        requireApi().deleteMsg(messageId);
    }

    public long getMessageId() {
        return messageId;
    }

    public void setMessageId(long messageId) {
        this.messageId = messageId;
    }

    /** 发送者 QQ 号。 */
    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    /** {@code private} 或 {@code group}。 */
    public String getMessageType() {
        return messageType;
    }

    public void setMessageType(String messageType) {
        this.messageType = messageType;
    }

    public String getSubType() {
        return subType;
    }

    public void setSubType(String subType) {
        this.subType = subType;
    }

    public Message getMessage() {
        return message;
    }

    public void setMessage(Message message) {
        this.message = message;
    }

    public String getRawMessage() {
        return rawMessage;
    }

    public void setRawMessage(String rawMessage) {
        this.rawMessage = rawMessage;
    }

    public int getFont() {
        return font;
    }

    public void setFont(int font) {
        this.font = font;
    }

    public MessageSender getSender() {
        return sender;
    }

    public void setSender(MessageSender sender) {
        this.sender = sender;
    }

    /** 消息中的纯文本部分。 */
    public String getPlainText() {
        return message == null ? "" : message.getPlainText();
    }

    public boolean isGroupMessage() {
        return "group".equals(messageType);
    }

    public boolean isPrivateMessage() {
        return "private".equals(messageType);
    }

    @Override
    public String getEventType() {
        return "message." + messageType + (subType == null ? "" : "." + subType);
    }
}
