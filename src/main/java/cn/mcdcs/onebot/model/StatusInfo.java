package cn.mcdcs.onebot.model;

import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;

/**
 * {@code get_status} 的响应数据。
 *
 * <p>协议原文：建议只用 {@code online} 和 {@code good} 判断运行状态，
 * 因为其它字段随 OneBot 实现不同可能完全不同。原始 JSON 通过
 * {@link #getRaw()} 保留，需要的实现私有字段可自行读取。</p>
 */
public final class StatusInfo {

    @SerializedName("online")
    private Boolean online;

    @SerializedName("good")
    private Boolean good;

    private transient JsonObject raw;

    /** {@code null} 表示无法查询到在线状态。 */
    public Boolean getOnline() {
        return online;
    }

    /** 状态是否符合预期（各模块正常、功能正常、QQ 在线）。 */
    public Boolean getGood() {
        return good;
    }

    public boolean isOnline() {
        return Boolean.TRUE.equals(online);
    }

    public boolean isGood() {
        return Boolean.TRUE.equals(good);
    }

    public JsonObject getRaw() {
        return raw;
    }

    public void setRaw(JsonObject raw) {
        this.raw = raw;
    }

    @Override
    public String toString() {
        return "StatusInfo{online=" + online + ", good=" + good + '}';
    }
}
