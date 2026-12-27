package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * {@code get_group_info} / {@code get_group_list} 的响应数据。
 */
public final class GroupInfo {

    @SerializedName("group_id")
    private Long groupId;

    @SerializedName("group_name")
    private String groupName;

    @SerializedName("member_count")
    private Integer memberCount;

    @SerializedName("max_member_count")
    private Integer maxMemberCount;

    public Long getGroupId() {
        return groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    /** 当前成员数。 */
    public Integer getMemberCount() {
        return memberCount;
    }

    /** 群容量。 */
    public Integer getMaxMemberCount() {
        return maxMemberCount;
    }

    @Override
    public String toString() {
        return "GroupInfo{groupId=" + groupId + ", groupName=" + groupName
                + ", memberCount=" + memberCount + '}';
    }
}
