package cn.mcdcs.onebot.event;

/**
 * 通知事件基类，对应协议 {@code event/notice.md}。
 */
public abstract class NoticeEvent extends OneBotEvent {

    private String noticeType;

    public String getNoticeType() {
        return noticeType;
    }

    public void setNoticeType(String noticeType) {
        this.noticeType = noticeType;
    }

    @Override
    public String getEventType() {
        return "notice." + noticeType;
    }
}
