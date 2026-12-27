package cn.mcdcs.onebot.event;

/**
 * 群消息撤回，{@code notice_type = group_recall}。
 */
public final class GroupRecallNoticeEvent extends NoticeEvent {

    private long groupId;
    private long userId;
    private long operatorId;
    private long messageId;

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    /** 消息发送者 QQ 号。 */
    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    /** 操作者 QQ 号。 */
    public long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(long operatorId) {
        this.operatorId = operatorId;
    }

    /** 被撤回的消息 ID。 */
    public long getMessageId() {
        return messageId;
    }

    public void setMessageId(long messageId) {
        this.messageId = messageId;
    }
}
