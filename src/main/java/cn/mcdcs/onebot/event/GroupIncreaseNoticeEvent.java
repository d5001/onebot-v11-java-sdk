package cn.mcdcs.onebot.event;

/**
 * 群成员增加，{@code notice_type = group_increase}，
 * {@code sub_type} 为 {@code approve}（管理员同意）或 {@code invite}（邀请入群）。
 */
public final class GroupIncreaseNoticeEvent extends NoticeEvent {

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

    public long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(long operatorId) {
        this.operatorId = operatorId;
    }

    /** 加入者 QQ 号。 */
    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public boolean isApprove() {
        return "approve".equals(subType);
    }

    public boolean isInvite() {
        return "invite".equals(subType);
    }

    /** 发一条入群欢迎。 */
    public long welcome(String text) {
        return requireApi().sendGroupMsg(groupId, cn.mcdcs.onebot.message.Message.text(text));
    }

    @Override
    public String getEventType() {
        return "notice.group_increase" + (subType == null ? "" : "." + subType);
    }
}
