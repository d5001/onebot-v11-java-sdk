package cn.mcdcs.onebot.event;

/**
 * 群成员减少，{@code notice_type = group_decrease}，
 * {@code sub_type} 为 {@code leave}（主动退群）、{@code kick}（被踢）、
 * {@code kick_me}（登录号被踢）。
 */
public final class GroupDecreaseNoticeEvent extends NoticeEvent {

    private String subType;
    private long groupId;
    private long operatorId;
    private long userId;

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

    /** 操作者 QQ 号；主动退群时与 {@code userId} 相同。 */
    public long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(long operatorId) {
        this.operatorId = operatorId;
    }

    /** 离开者 QQ 号。 */
    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public boolean isLeave() {
        return "leave".equals(subType);
    }

    public boolean isKick() {
        return "kick".equals(subType);
    }

    public boolean isKickMe() {
        return "kick_me".equals(subType);
    }

    @Override
    public String getEventType() {
        return "notice.group_decrease" + (subType == null ? "" : "." + subType);
    }
}
