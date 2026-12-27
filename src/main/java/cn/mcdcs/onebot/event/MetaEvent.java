package cn.mcdcs.onebot.event;

/**
 * 元事件基类，对应协议 {@code event/meta.md}。
 */
public abstract class MetaEvent extends OneBotEvent {

    private String metaEventType;
    private String subType;

    public String getMetaEventType() {
        return metaEventType;
    }

    public void setMetaEventType(String metaEventType) {
        this.metaEventType = metaEventType;
    }

    public String getSubType() {
        return subType;
    }

    public void setSubType(String subType) {
        this.subType = subType;
    }

    @Override
    public String getEventType() {
        return "meta_event." + metaEventType + (subType == null ? "" : "." + subType);
    }
}
