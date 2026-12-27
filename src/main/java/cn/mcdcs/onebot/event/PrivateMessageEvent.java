package cn.mcdcs.onebot.event;

import cn.mcdcs.onebot.message.Message;

/**
 * 私聊消息事件，对应协议 {@code message/private}。
 */
public final class PrivateMessageEvent extends MessageEvent {

    @Override
    public long send(Message message) {
        return requireApi().sendPrivateMsg(getUserId(), message);
    }

    /** 私聊的回复目标就是发送者本人。 */
    public long getTargetId() {
        return getUserId();
    }

    @Override
    public String getEventType() {
        return "message.private" + (getSubType() == null ? "" : "." + getSubType());
    }
}
