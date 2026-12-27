package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * {@code get_credentials} 的响应数据（cookies 与 csrf token 的合并）。
 */
public final class Credentials {

    @SerializedName("cookies")
    private String cookies;

    @SerializedName("csrf_token")
    private Integer csrfToken;

    public String getCookies() {
        return cookies;
    }

    public Integer getCsrfToken() {
        return csrfToken;
    }

    @Override
    public String toString() {
        return "Credentials{csrfToken=" + csrfToken + '}';
    }
}
