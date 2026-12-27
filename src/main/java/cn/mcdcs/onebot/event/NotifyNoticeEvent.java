package cn.mcdcs.onebot.event;

import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageSegment;

/**
 * 群内 {@code notify} 类通知的公共部分。
 *
 * <p>协议中 {@code notify} 有三种子类型：{@code poke}、{@code lucky_king}、{@code honor}，
 * 它们共用 {@code group_id}、{@code user_id}、{@code target_id} 这几个字段。</p>
 */
public abstract class NotifyNoticeEvent extends NoticeEvent {

    private String subType;
    private long groupId;
    private long userId;
    private long targetId;

    public String getSubType() {
        return subType;
    }

    public void setSubType(String subType) {
        this.subType = subType;
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public long getTargetIdValue() {
        return targetId;
    }

    public void setTargetId(long targetId) {
        this.targetId = targetId;
    }

    /** 在群里发一条消息。 */
    public long sendGroupMessage(Message message) {
        return requireApi().sendGroupMsg(groupId, message);
    }

    public long sendGroupMessage(String text) {
        return sendGroupMessage(Message.text(text));
    }

    /** 戳回去。 */
    public void pokeBack() {
        requireApi().sendGroupMsg(groupId,
                Message.of(MessageSegment.poke("126", String.valueOf(userId))));
    }

    @Override
    public String getEventType() {
        return "notice.notify" + (subType == null ? "" : "." + subType);
    }
}
