package cn.mcdcs.onebot.core;

/**
 * API 响应中的 {@code status} 字段。
 */
public enum Status {

    /** 操作成功，此时 retcode 为 0。 */
    OK("ok"),

    /** 请求已提交异步处理，此时 retcode 为 1，无法获知最终结果。 */
    ASYNC("async"),

    /** 操作失败。 */
    FAILED("failed"),

    /** 无法识别的状态值。 */
    UNKNOWN("unknown");

    private final String value;

    Status(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    /**
     * 容错解析：未知或缺失的值返回 {@link #UNKNOWN}。
     */
    public static Status from(String value) {
        if (value == null) {
            return UNKNOWN;
        }
        String normalized = value.trim();
        for (Status status : values()) {
            if (status.value.equalsIgnoreCase(normalized)) {
                return status;
            }
        }
        return UNKNOWN;
    }

    @Override
    public String toString() {
        return value;
    }
}
