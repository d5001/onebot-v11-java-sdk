package cn.mcdcs.onebot.event;

/**
 * 生命周期元事件，{@code meta_event_type = lifecycle}。
 *
 * <p>{@code sub_type} 为 {@code enable}、{@code disable}、{@code connect}。
 * 其中只有 HTTP POST 模式能收到 {@code enable}/{@code disable}，
 * 只有 WebSocket 模式能收到 {@code connect}。</p>
 */
public final class LifecycleMetaEvent extends MetaEvent {

    public boolean isEnable() {
        return "enable".equals(getSubType());
    }

    public boolean isDisable() {
        return "disable".equals(getSubType());
    }

    public boolean isConnect() {
        return "connect".equals(getSubType());
    }
}
