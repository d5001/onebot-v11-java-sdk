package cn.mcdcs.onebot.event;

/**
 * 群管理员变动，{@code notice_type = group_admin}，
 * {@code sub_type} 为 {@code set} 或 {@code unset}。
 */
public final class GroupAdminNoticeEvent extends NoticeEvent {

    private String subType;
    private long groupId;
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

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public boolean isSet() {
        return "set".equals(subType);
    }

    public boolean isUnset() {
        return "unset".equals(subType);
    }

    @Override
    public String getEventType() {
        return "notice.group_admin" + (subType == null ? "" : "." + subType);
    }
}
