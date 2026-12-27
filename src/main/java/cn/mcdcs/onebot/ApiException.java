package cn.mcdcs.onebot;

import com.google.gson.JsonElement;

/**
 * OneBot 明确返回了失败（{@code status = failed}）时抛出。
 *
 * <p>{@code retcode} 的含义由具体 OneBot 实现决定，协议只规定了
 * {@code 0}（成功）与 {@code 1}（异步已提交）。</p>
 */
public class ApiException extends OneBotException {

    private static final long serialVersionUID = 1L;

    private final String action;
    private final String status;
    private final int retcode;
    private final transient JsonElement data;

    public ApiException(String action, String status, int retcode, JsonElement data) {
        super("调用 " + action + " 失败: status=" + status + ", retcode=" + retcode
                + (data == null || data.isJsonNull() ? "" : ", data=" + data));
        this.action = action;
        this.status = status;
        this.retcode = retcode;
        this.data = data;
    }

    public String getAction() {
        return action;
    }

    public String getStatus() {
        return status;
    }

    public int getRetcode() {
        return retcode;
    }

    public JsonElement getData() {
        return data;
    }
}
