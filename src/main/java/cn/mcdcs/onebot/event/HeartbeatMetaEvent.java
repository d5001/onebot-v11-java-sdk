package cn.mcdcs.onebot.event;

import cn.mcdcs.onebot.model.StatusInfo;

/**
 * 心跳元事件，{@code meta_event_type = heartbeat}。
 */
public final class HeartbeatMetaEvent extends MetaEvent {

    private StatusInfo status;
    private long interval;

    public StatusInfo getStatus() {
        return status;
    }

    public void setStatus(StatusInfo status) {
        this.status = status;
    }

    /** 到下次心跳的间隔，单位毫秒。 */
    public long getInterval() {
        return interval;
    }

    public void setInterval(long interval) {
        this.interval = interval;
    }
}
