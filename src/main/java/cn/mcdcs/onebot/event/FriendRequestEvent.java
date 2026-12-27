package cn.mcdcs.onebot.event;

/**
 * 加好友请求，{@code request_type = friend}。
 */
public final class FriendRequestEvent extends RequestEvent {

    /** 同意加好友。 */
    public void approve() {
        approve(null);
    }

    /** 同意加好友并设置备注。 */
    public void approve(String remark) {
        requireApi().setFriendAddRequest(getFlag(), true, remark);
    }

    /** 拒绝加好友。 */
    public void reject() {
        requireApi().setFriendAddRequest(getFlag(), false, null);
    }
}
