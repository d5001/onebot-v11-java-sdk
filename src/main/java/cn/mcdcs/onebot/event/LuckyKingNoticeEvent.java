package cn.mcdcs.onebot.event;

/**
 * 群红包运气王，{@code notice_type = notify}、{@code sub_type = lucky_king}。
 */
public final class LuckyKingNoticeEvent extends NotifyNoticeEvent {

    /** 运气王 QQ 号。 */
    public long getLuckyKingId() {
        return getTargetIdValue();
    }
}
