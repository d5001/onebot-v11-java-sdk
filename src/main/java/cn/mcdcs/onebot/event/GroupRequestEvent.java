package cn.mcdcs.onebot.event;

/**
 * 加群请求／邀请，{@code request_type = group}，
 * {@code sub_type} 为 {@code add}（加群请求）或 {@code invite}（邀请登录号入群）。
 */
public final class GroupRequestEvent extends RequestEvent {

    private String subType;
    private long groupId;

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

    public boolean isInvite() {
        return "invite".equals(subType);
    }

    /** 同意请求／邀请。 */
    public void approve() {
        requireApi().setGroupAddRequest(getFlag(), subType, true, null);
    }

    /** 拒绝请求／邀请。 */
    public void reject(String reason) {
        requireApi().setGroupAddRequest(getFlag(), subType, false, reason);
    }

    @Override
    public String getEventType() {
        return "request.group" + (subType == null ? "" : "." + subType);
    }
}
