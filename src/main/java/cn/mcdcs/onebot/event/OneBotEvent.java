package cn.mcdcs.onebot.event;

import com.google.gson.JsonObject;

import cn.mcdcs.onebot.OneBotException;
import cn.mcdcs.onebot.api.OneBotApi;

/**
 * 所有事件的基类，对应协议 {@code event/README.md} 的公共字段
 * {@code time}、{@code self_id}、{@code post_type}。
 *
 * <p>事件在分发前会被注入当前的 {@link OneBotApi}，因此处理器里可以直接
 * 调用 {@code event.reply(...)} 之类的便捷方法。原始 JSON 通过
 * {@link #getRaw()} 保留，用于读取实现私有字段或做兼容处理。</p>
 */
public abstract class OneBotEvent {

    private long time;
    private long selfId;
    private String postType;
    private transient JsonObject raw;
    private transient OneBotApi api;

    /** 事件发生的时间戳。 */
    public long getTime() {
        return time;
    }

    public void setTime(long time) {
        this.time = time;
    }

    /** 收到事件的机器人 QQ 号。 */
    public long getSelfId() {
        return selfId;
    }

    public void setSelfId(long selfId) {
        this.selfId = selfId;
    }

    public String getPostType() {
        return postType;
    }

    public void setPostType(String postType) {
        this.postType = postType;
    }

    /** 原始事件 JSON。 */
    public JsonObject getRaw() {
        return raw;
    }

    public void setRaw(JsonObject raw) {
        this.raw = raw;
    }

    /** 当前可用于主动调用接口的 api，可能为 {@code null}（例如 HTTP POST 模式且未配置 API 通道）。 */
    public OneBotApi getApi() {
        return api;
    }

    public void setApi(OneBotApi api) {
        this.api = api;
    }

    protected OneBotApi requireApi() {
        if (api == null) {
            throw new OneBotException("该事件没有关联可用的 OneBotApi，无法主动调用接口"
                    + "（HTTP POST 模式下请同时配置 HTTP 或 WebSocket 的 API 通道）");
        }
        return api;
    }

    /** 事件类型的简要标识，便于日志排查。 */
    public abstract String getEventType();

    @Override
    public String toString() {
        return getEventType() + "{time=" + time + ", selfId=" + selfId + '}';
    }
}
