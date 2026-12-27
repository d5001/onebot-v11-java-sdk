package cn.mcdcs.onebot.core;

/**
 * 单次 API 调用选项。
 *
 * <p>对应协议 {@code api/README.md} 中的「异步调用」与「限速调用」：
 * 给 action 追加 {@code _async} / {@code _rate_limited} 后缀即可。</p>
 */
public final class CallOptions {

    /** 同步调用、不追加任何后缀、使用后端默认超时。 */
    public static final CallOptions DEFAULT = new CallOptions(false, false, 0L);

    private final boolean async;
    private final boolean rateLimited;
    private final long timeoutMillis;

    public CallOptions(boolean async, boolean rateLimited, long timeoutMillis) {
        this.async = async;
        this.rateLimited = rateLimited;
        this.timeoutMillis = timeoutMillis;
    }

    public static CallOptions defaults() {
        return DEFAULT;
    }

    public static CallOptions async() {
        return new CallOptions(true, false, 0L);
    }

    public static CallOptions rateLimited() {
        return new CallOptions(false, true, 0L);
    }

    public static CallOptions timeout(long timeoutMillis) {
        return new CallOptions(false, false, timeoutMillis);
    }

    public boolean isAsync() {
        return async;
    }

    public boolean isRateLimited() {
        return rateLimited;
    }

    /**
     * @return 期望的超时毫秒数，{@code 0} 表示使用后端默认值。
     */
    public long getTimeoutMillis() {
        return timeoutMillis;
    }

    public CallOptions withAsync(boolean value) {
        return new CallOptions(value, this.rateLimited, this.timeoutMillis);
    }

    public CallOptions withRateLimited(boolean value) {
        return new CallOptions(this.async, value, this.timeoutMillis);
    }

    public CallOptions withTimeout(long value) {
        return new CallOptions(this.async, this.rateLimited, value);
    }

    /**
     * 按协议规则给 action 追加后缀。
     */
    public String resolveAction(String action) {
        String result = action == null ? "" : action;
        if (rateLimited) {
            result = result + "_rate_limited";
        }
        if (async) {
            result = result + "_async";
        }
        return result;
    }

    @Override
    public String toString() {
        return "CallOptions{async=" + async + ", rateLimited=" + rateLimited
                + ", timeoutMillis=" + timeoutMillis + '}';
    }
}
