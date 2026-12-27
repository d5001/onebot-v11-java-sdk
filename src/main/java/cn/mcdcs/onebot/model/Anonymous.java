package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * 群消息的匿名信息。
 */
public final class Anonymous {

    @SerializedName("id")
    private Long id;

    @SerializedName("name")
    private String name;

    @SerializedName("flag")
    private String flag;

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /** 调用匿名禁言 API 时需要传入。 */
    public String getFlag() {
        return flag;
    }

    @Override
    public String toString() {
        return "Anonymous{id=" + id + ", name=" + name + '}';
    }
}
