package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * {@code get_group_member_info} / {@code get_group_member_list} 的响应数据。
 */
public final class GroupMemberInfo {

    @SerializedName("group_id")
    private Long groupId;

    @SerializedName("user_id")
    private Long userId;

    @SerializedName("nickname")
    private String nickname;

    @SerializedName("card")
    private String card;

    @SerializedName("sex")
    private String sex;

    @SerializedName("age")
    private Integer age;

    @SerializedName("area")
    private String area;

    @SerializedName("join_time")
    private Long joinTime;

    @SerializedName("last_sent_time")
    private Long lastSentTime;

    @SerializedName("level")
    private String level;

    @SerializedName("role")
    private String role;

    @SerializedName("unfriendly")
    private Boolean unfriendly;

    @SerializedName("title")
    private String title;

    @SerializedName("title_expire_time")
    private Long titleExpireTime;

    @SerializedName("card_changeable")
    private Boolean cardChangeable;

    @SerializedName("shut_up_timestamp")
    private Long shutUpTimestamp;

    public Long getGroupId() {
        return groupId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    public String getCard() {
        return card;
    }

    public String getDisplayName() {
        return card != null && !card.isEmpty() ? card : nickname;
    }

    public String getSex() {
        return sex;
    }

    public Integer getAge() {
        return age;
    }

    public String getArea() {
        return area;
    }

    public Long getJoinTime() {
        return joinTime;
    }

    public Long getLastSentTime() {
        return lastSentTime;
    }

    public String getLevel() {
        return level;
    }

    /** {@code owner} / {@code admin} / {@code member}。 */
    public String getRole() {
        return role;
    }

    public Boolean getUnfriendly() {
        return unfriendly;
    }

    public String getTitle() {
        return title;
    }

    public Long getTitleExpireTime() {
        return titleExpireTime;
    }

    public Boolean getCardChangeable() {
        return cardChangeable;
    }

    /** 禁言结束的时间戳，{@code 0} 或缺失表示未禁言。 */
    public Long getShutUpTimestamp() {
        return shutUpTimestamp;
    }

    public boolean isAdmin() {
        return "admin".equals(role) || "owner".equals(role);
    }

    @Override
    public String toString() {
        return "GroupMemberInfo{groupId=" + groupId + ", userId=" + userId
                + ", nickname=" + nickname + ", role=" + role + '}';
    }
}
