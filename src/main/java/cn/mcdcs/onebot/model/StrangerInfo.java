package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * {@code get_stranger_info} 的响应数据。
 */
public final class StrangerInfo {

    @SerializedName("user_id")
    private Long userId;

    @SerializedName("nickname")
    private String nickname;

    @SerializedName("sex")
    private String sex;

    @SerializedName("age")
    private Integer age;

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    public String getSex() {
        return sex;
    }

    public Integer getAge() {
        return age;
    }

    @Override
    public String toString() {
        return "StrangerInfo{userId=" + userId + ", nickname=" + nickname + '}';
    }
}
