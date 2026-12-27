package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * {@code get_friend_list} 的列表元素。
 */
public final class FriendInfo {

    @SerializedName("user_id")
    private Long userId;

    @SerializedName("nickname")
    private String nickname;

    @SerializedName("remark")
    private String remark;

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    public String getRemark() {
        return remark;
    }

    @Override
    public String toString() {
        return "FriendInfo{userId=" + userId + ", nickname=" + nickname + ", remark=" + remark + '}';
    }
}
