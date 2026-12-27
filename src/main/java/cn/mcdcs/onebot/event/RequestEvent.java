package cn.mcdcs.onebot.event;

/**
 * 请求事件基类，对应协议 {@code event/request.md}。
 */
public abstract class RequestEvent extends OneBotEvent {

    private String requestType;
    private long userId;
    private String comment;
    private String flag;

    public String getRequestType() {
        return requestType;
    }

    public void setRequestType(String requestType) {
        this.requestType = requestType;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    /** 验证信息。 */
    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    /** 处理请求时需要原样回传的 flag。 */
    public String getFlag() {
        return flag;
    }

    public void setFlag(String flag) {
        this.flag = flag;
    }

    @Override
    public String getEventType() {
        return "request." + requestType;
    }
}
