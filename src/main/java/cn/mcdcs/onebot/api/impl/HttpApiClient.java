package cn.mcdcs.onebot.api.impl;

import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;

import cn.mcdcs.onebot.TransportException;
import cn.mcdcs.onebot.api.OneBotApi;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.core.OneBotResponse;

/**
 * 正向 HTTP 传输：OneBot 作为 HTTP 服务端，本库作为客户端。
 *
 * <p>对应协议 {@code communication/http.md}：{@code POST /{action}}，
 * 正文为 JSON 参数，响应为 {@code {status, retcode, data}}。
 * 鉴权使用 {@code Authorization: Bearer <access_token>}。</p>
 */
public final class HttpApiClient implements OneBotApi {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final long DEFAULT_TIMEOUT_MILLIS = 15000L;

    private final String baseUrl;
    private final String accessToken;
    private final long timeoutMillis;

    public HttpApiClient(String baseUrl) {
        this(baseUrl, null, DEFAULT_TIMEOUT_MILLIS);
    }

    public HttpApiClient(String baseUrl, String accessToken) {
        this(baseUrl, accessToken, DEFAULT_TIMEOUT_MILLIS);
    }

    /**
     * @param baseUrl       形如 {@code http://127.0.0.1:5700}
     * @param accessToken   access token，可为 {@code null}
     * @param timeoutMillis 单次请求超时，{@code <= 0} 时使用默认值
     */
    public HttpApiClient(String baseUrl, String accessToken, long timeoutMillis) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("baseUrl 不能为空");
        }
        String normalized = baseUrl.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        this.baseUrl = normalized;
        this.accessToken = accessToken == null || accessToken.isEmpty() ? null : accessToken;
        this.timeoutMillis = timeoutMillis > 0 ? timeoutMillis : DEFAULT_TIMEOUT_MILLIS;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    @Override
    public OneBotResponse call(String action, JsonObject params, CallOptions options) {
        if (action == null || action.trim().isEmpty()) {
            throw new IllegalArgumentException("action 不能为空");
        }
        long timeout = options != null && options.getTimeoutMillis() > 0
                ? options.getTimeoutMillis()
                : timeoutMillis;

        String url = baseUrl + "/" + action;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(toIntTimeout(timeout));
            connection.setReadTimeout(toIntTimeout(timeout));
            if (accessToken != null) {
                connection.setRequestProperty("Authorization", "Bearer " + accessToken);
            }

            byte[] body = (params == null ? "{}" : params.toString()).getBytes(UTF_8);
            connection.setFixedLengthStreamingMode(body.length);
            OutputStream output = connection.getOutputStream();
            try {
                output.write(body);
                output.flush();
            } finally {
                output.close();
            }

            int statusCode = connection.getResponseCode();
            InputStream input = statusCode >= 400
                    ? connection.getErrorStream()
                    : connection.getInputStream();
            String text = readFully(input);

            if (statusCode != HttpURLConnection.HTTP_OK) {
                throw new TransportException("HTTP " + statusCode + " 调用 " + action + " 失败: "
                        + abbreviate(text));
            }
            return OneBotResponse.parse(text);
        } catch (IOException e) {
            throw new TransportException("调用 " + action + " 时网络异常: " + e.getMessage(), e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** 探活：调用 {@code get_login_info} 看通道是否可用。 */
    public boolean ping() {
        try {
            getLoginInfo();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static int toIntTimeout(long timeout) {
        if (timeout <= 0) {
            return (int) DEFAULT_TIMEOUT_MILLIS;
        }
        return timeout > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) timeout;
    }

    private static String readFully(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        try {
            while ((read = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
        } finally {
            input.close();
        }
        return new String(buffer.toByteArray(), UTF_8);
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() <= 300 ? trimmed : trimmed.substring(0, 300) + "...";
    }

    @Override
    public String toString() {
        return "HttpApiClient{" + baseUrl + '}';
    }
}
