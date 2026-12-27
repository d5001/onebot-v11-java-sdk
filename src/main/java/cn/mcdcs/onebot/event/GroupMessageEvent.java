package cn.mcdcs.onebot.event;

import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageSegment;
import cn.mcdcs.onebot.model.Anonymous;

/**
 * 群消息事件，对应协议 {@code message/group}。
 */
public final class GroupMessageEvent extends MessageEvent {

    private long groupId;
    private Anonymous anonymous;

    @Override
    public long send(Message message) {
        return requireApi().sendGroupMsg(groupId, message);
    }

    /** 回复并 @ 发送者。发送者是匿名用户时退化为普通回复。 */
    public long replyAt(Message message) {
        if (anonymous != null || message == null) {
            return send(message);
        }
        Message composed = new Message();
        composed.add(MessageSegment.at(getUserId()));
        composed.addText(" ");
        composed.addAll(message);
        return send(composed);
    }

    public long replyAt(String text) {
        return replyAt(Message.text(text));
    }

    /** 禁言发送者。 */
    public void mute(long seconds) {
        requireApi().setGroupBan(groupId, getUserId(), seconds);
    }

    /** 解除发送者的禁言。 */
    public void unmute() {
        requireApi().setGroupBan(groupId, getUserId(), 0L);
    }

    /** 把发送者踢出群。 */
    public void kick() {
        requireApi().setGroupKick(groupId, getUserId(), false);
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    /** 匿名信息，非匿名消息时为 {@code null}。 */
    public Anonymous getAnonymous() {
        return anonymous;
    }

    public void setAnonymous(Anonymous anonymous) {
        this.anonymous = anonymous;
    }

    public boolean isAnonymous() {
        return anonymous != null;
    }

    @Override
    public String getEventType() {
        return "message.group" + (getSubType() == null ? "" : "." + getSubType());
    }
}
