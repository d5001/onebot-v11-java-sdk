package cn.mcdcs.onebot.event;

/**
 * 群成员荣誉变更，{@code notice_type = notify}、{@code sub_type = honor}。
 */
public final class HonorNoticeEvent extends NotifyNoticeEvent {

    private String honorType;

    /** {@code talkative}（龙王）/ {@code performer}（群聊之火）/ {@code emotion}（快乐源泉）。 */
    public String getHonorType() {
        return honorType;
    }

    public void setHonorType(String honorType) {
        this.honorType = honorType;
    }
}
