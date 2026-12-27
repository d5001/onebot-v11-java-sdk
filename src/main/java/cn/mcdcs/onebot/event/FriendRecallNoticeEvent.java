package cn.mcdcs.onebot.event;

/**
 * 好友消息撤回，{@code notice_type = friend_recall}。
 */
public final class FriendRecallNoticeEvent extends NoticeEvent {

    private long userId;
    private long messageId;

    /** 好友 QQ 号。 */
    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    /** 被撤回的消息 ID。 */
    public long getMessageId() {
        return messageId;
    }

    public void setMessageId(long messageId) {
        this.messageId = messageId;
    }
}
