package cn.mcdcs.onebot;

/**
 * 本库所有异常的根类型。
 */
public class OneBotException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public OneBotException(String message) {
        super(message);
    }

    public OneBotException(String message, Throwable cause) {
        super(message, cause);
    }
}
