package cn.mcdcs.onebot.event;

/**
 * 群内戳一戳，{@code notice_type = notify}、{@code sub_type = poke}。
 */
public final class PokeNoticeEvent extends NotifyNoticeEvent {

    /** 被戳者 QQ 号。 */
    public long getTargetId() {
        return getTargetIdValue();
    }
}
