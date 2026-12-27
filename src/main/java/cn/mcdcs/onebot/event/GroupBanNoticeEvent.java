package cn.mcdcs.onebot.event;

/**
 * 群禁言，{@code notice_type = group_ban}，
 * {@code sub_type} 为 {@code ban} 或 {@code lift_ban}。
 */
public final class GroupBanNoticeEvent extends NoticeEvent {

    private String subType;
    private long groupId;
    private long operatorId;
    private long userId;
    private long duration;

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

    public long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(long operatorId) {
        this.operatorId = operatorId;
    }

    /** 被禁言 QQ 号。 */
    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    /** 禁言时长，单位秒。 */
    public long getDuration() {
        return duration;
    }

    public void setDuration(long duration) {
        this.duration = duration;
    }

    public boolean isBan() {
        return "ban".equals(subType);
    }

    public boolean isLiftBan() {
        return "lift_ban".equals(subType);
    }

    @Override
    public String getEventType() {
        return "notice.group_ban" + (subType == null ? "" : "." + subType);
    }
}
