package cn.mcdcs.onebot.model;

import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;

/**
 * {@code get_version_info} 的响应数据。
 */
public final class VersionInfo {

    @SerializedName("app_name")
    private String appName;

    @SerializedName("app_version")
    private String appVersion;

    @SerializedName("protocol_version")
    private String protocolVersion;

    private transient JsonObject raw;

    /** 应用标识，如 {@code mirai-native}。 */
    public String getAppName() {
        return appName;
    }

    public String getAppVersion() {
        return appVersion;
    }

    /** OneBot 标准版本，如 {@code v11}。 */
    public String getProtocolVersion() {
        return protocolVersion;
    }

    public JsonObject getRaw() {
        return raw;
    }

    public void setRaw(JsonObject raw) {
        this.raw = raw;
    }

    @Override
    public String toString() {
        return "VersionInfo{appName=" + appName + ", appVersion=" + appVersion
                + ", protocolVersion=" + protocolVersion + '}';
    }
}
