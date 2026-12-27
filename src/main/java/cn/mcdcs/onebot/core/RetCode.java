package cn.mcdcs.onebot.core;

/**
 * OneBot v11 明确规定的返回码。
 *
 * <p>协议只固化了两个语义值：{@code 0} 成功、{@code 1} 异步已提交。
 * {@code 1400/1401/1403/1404} 是 WebSocket 侧对 HTTP 400/401/403/404 的映射，
 * 在协议文档 {@code communication/ws.md} 中给出。</p>
 *
 * <p>其余返回码由各 OneBot 实现自行定义，协议原文写明「具体错误信息应参考
 * OneBot 实现的日志」。因此本类不对它们做臆测，{@link #describe(int)}
 * 只负责把已知值翻译成中文，未知值原样透出数值。</p>
 */
public final class RetCode {

    /** 成功。 */
    public static final int SUCCESS = 0;

    /** 已提交异步处理。 */
    public static final int ASYNC = 1;

    /** 对应 HTTP 400，通常是参数格式错误。 */
    public static final int BAD_REQUEST = 1400;

    /** 对应 HTTP 401，通常出现在鉴权失败时。 */
    public static final int UNAUTHORIZED = 1401;

    /** 对应 HTTP 403，通常是 access token 不匹配。 */
    public static final int FORBIDDEN = 1403;

    /** 对应 HTTP 404，通常是 action 不存在。 */
    public static final int NOT_FOUND = 1404;

    private RetCode() {
    }

    /**
     * @return 已知返回码的中文说明；未知返回码返回「实现自定义返回码」。
     */
    public static String describe(int retcode) {
        switch (retcode) {
            case SUCCESS:
                return "成功";
            case ASYNC:
                return "已提交异步处理";
            case BAD_REQUEST:
                return "请求参数不合法（对应 HTTP 400）";
            case UNAUTHORIZED:
                return "未授权（对应 HTTP 401）";
            case FORBIDDEN:
                return "被拒绝（对应 HTTP 403）";
            case NOT_FOUND:
                return "接口不存在（对应 HTTP 404）";
            default:
                return "实现自定义返回码";
        }
    }

    public static boolean isSuccess(int retcode) {
        return retcode == SUCCESS;
    }
}
