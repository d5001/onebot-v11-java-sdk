package cn.mcdcs.onebot.event;

/**
 * 好友添加，{@code notice_type = friend_add}。
 */
public final class FriendAddNoticeEvent extends NoticeEvent {

    private long userId;

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }
}
