package cn.mcdcs.onebot;

/**
 * 传输层故障：连接失败、WebSocket 断开、请求超时、HTTP 状态码异常等。
 */
public class TransportException extends OneBotException {

    private static final long serialVersionUID = 1L;

    public TransportException(String message) {
        super(message);
    }

    public TransportException(String message, Throwable cause) {
        super(message, cause);
    }
}
