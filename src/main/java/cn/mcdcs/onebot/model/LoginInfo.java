package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * {@code get_login_info} 的响应数据。
 */
public final class LoginInfo {

    @SerializedName("user_id")
    private Long userId;

    @SerializedName("nickname")
    private String nickname;

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    @Override
    public String toString() {
        return "LoginInfo{userId=" + userId + ", nickname=" + nickname + '}';
    }
}
