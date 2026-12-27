package cn.mcdcs.onebot.message;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Objects;

/**
 * 一个消息段，对应协议 {@code message/array.md} 中的 {@code {"type": ..., "data": {...}}}。
 *
 * <p>{@code data} 永不为 {@code null}（无参数时为空对象），这样 CQ 码与数组格式
 * 可以无损互转。绝大多数参数值是字符串，节点（{@code node}）的 {@code content}
 * 例外，允许是消息段数组。</p>
 */
public final class MessageSegment {

    private final String type;
    private final JsonObject data;

    public MessageSegment(String type) {
        this(type, new JsonObject());
    }

    public MessageSegment(String type, JsonObject data) {
        if (type == null || type.trim().isEmpty()) {
            throw new IllegalArgumentException("消息段 type 不能为空");
        }
        this.type = type.trim();
        this.data = data == null ? new JsonObject() : data;
    }

    // ------------------------------------------------------------------
    // 工厂方法
    // ------------------------------------------------------------------

    public static MessageSegment text(String text) {
        return new MessageSegment(SegmentType.TEXT).put("text", text == null ? "" : text);
    }

    public static MessageSegment face(int id) {
        return new MessageSegment(SegmentType.FACE).put("id", String.valueOf(id));
    }

    /**
     * 图片。{@code file} 支持收到的图片文件名、绝对路径 {@code file:///...}、
     * 网络 URL、以及 {@code base64://...}。
     */
    public static MessageSegment image(String file) {
        return new MessageSegment(SegmentType.IMAGE).put("file", requireArg(file, "file"));
    }

    /** 闪照。 */
    public static MessageSegment imageFlash(String file) {
        return image(file).put("type", "flash");
    }

    /**
     * 通过网络 URL 发送图片时的额外控制项。
     */
    public static MessageSegment imageByUrl(String url, boolean cache, boolean proxy, Integer timeoutSeconds) {
        MessageSegment segment = image(url);
        segment.put("cache", cache ? "1" : "0");
        segment.put("proxy", proxy ? "1" : "0");
        if (timeoutSeconds != null) {
            segment.put("timeout", String.valueOf(timeoutSeconds));
        }
        return segment;
    }

    public static MessageSegment record(String file) {
        return new MessageSegment(SegmentType.RECORD).put("file", requireArg(file, "file"));
    }

    public static MessageSegment video(String file) {
        return new MessageSegment(SegmentType.VIDEO).put("file", requireArg(file, "file"));
    }

    public static MessageSegment at(long userId) {
        return new MessageSegment(SegmentType.AT).put("qq", String.valueOf(userId));
    }

    public static MessageSegment atAll() {
        return new MessageSegment(SegmentType.AT).put("qq", "all");
    }

    public static MessageSegment rps() {
        return new MessageSegment(SegmentType.RPS);
    }

    public static MessageSegment dice() {
        return new MessageSegment(SegmentType.DICE);
    }

    public static MessageSegment shake() {
        return new MessageSegment(SegmentType.SHAKE);
    }

    public static MessageSegment poke(String pokeType, String id) {
        return new MessageSegment(SegmentType.POKE)
                .put("type", pokeType)
                .put("id", id);
    }

    public static MessageSegment anonymous() {
        return new MessageSegment(SegmentType.ANONYMOUS);
    }

    /**
     * @param ignore 无法匿名时是否继续发送
     */
    public static MessageSegment anonymous(boolean ignore) {
        return anonymous().put("ignore", ignore ? "1" : "0");
    }

    public static MessageSegment share(String url, String title, String content, String image) {
        MessageSegment segment = new MessageSegment(SegmentType.SHARE);
        segment.put("url", url);
        segment.put("title", title);
        if (content != null) {
            segment.put("content", content);
        }
        if (image != null) {
            segment.put("image", image);
        }
        return segment;
    }

    public static MessageSegment contactFriend(long userId) {
        return new MessageSegment(SegmentType.CONTACT)
                .put("type", "qq")
                .put("id", String.valueOf(userId));
    }

    public static MessageSegment contactGroup(long groupId) {
        return new MessageSegment(SegmentType.CONTACT)
                .put("type", "group")
                .put("id", String.valueOf(groupId));
    }

    public static MessageSegment location(String lat, String lon, String title, String content) {
        MessageSegment segment = new MessageSegment(SegmentType.LOCATION);
        segment.put("lat", lat);
        segment.put("lon", lon);
        if (title != null) {
            segment.put("title", title);
        }
        if (content != null) {
            segment.put("content", content);
        }
        return segment;
    }

    /**
     * @param musicType {@code qq} / {@code 163} / {@code xm}
     */
    public static MessageSegment music(String musicType, long id) {
        return new MessageSegment(SegmentType.MUSIC)
                .put("type", musicType)
                .put("id", String.valueOf(id));
    }

    public static MessageSegment customMusic(String url, String audio, String title) {
        MessageSegment segment = new MessageSegment(SegmentType.MUSIC);
        segment.put("type", "custom");
        segment.put("url", url);
        segment.put("audio", audio);
        segment.put("title", title);
        return segment;
    }

    public static MessageSegment reply(long messageId) {
        return new MessageSegment(SegmentType.REPLY).put("id", String.valueOf(messageId));
    }

    /** 合并转发（接收侧出现，需要 {@code get_forward_msg} 取内容）。 */
    public static MessageSegment forward(String id) {
        return new MessageSegment(SegmentType.FORWARD).put("id", requireArg(id, "id"));
    }

    /** 合并转发节点，按消息 ID 发送。 */
    public static MessageSegment nodeById(String messageId) {
        return new MessageSegment(SegmentType.NODE).put("id", requireArg(messageId, "id"));
    }

    /** 合并转发自定义节点。 */
    public static MessageSegment node(long userId, String nickname, Message content) {
        MessageSegment segment = new MessageSegment(SegmentType.NODE);
        segment.put("user_id", String.valueOf(userId));
        segment.put("nickname", nickname == null ? "" : nickname);
        segment.data.add("content", MessageJson.toJsonArray(content));
        return segment;
    }

    /** 合并转发自定义节点，内容以字符串（CQ 码）给出。 */
    public static MessageSegment nodeCq(long userId, String nickname, String contentCqCode) {
        MessageSegment segment = new MessageSegment(SegmentType.NODE);
        segment.put("user_id", String.valueOf(userId));
        segment.put("nickname", nickname == null ? "" : nickname);
        segment.data.addProperty("content", contentCqCode == null ? "" : contentCqCode);
        return segment;
    }

    public static MessageSegment xml(String data) {
        return new MessageSegment(SegmentType.XML).put("data", requireArg(data, "data"));
    }

    public static MessageSegment json(String data) {
        return new MessageSegment(SegmentType.JSON).put("data", requireArg(data, "data"));
    }

    /** 自定义消息段，用于协议扩展或实现私有类型。 */
    public static MessageSegment of(String type) {
        return new MessageSegment(type);
    }

    // ------------------------------------------------------------------
    // 读写
    // ------------------------------------------------------------------

    public String getType() {
        return type;
    }

    /** 直接返回内部可变对象，谨慎修改。 */
    public JsonObject getData() {
        return data;
    }

    public boolean is(String segmentType) {
        return type.equals(segmentType);
    }

    public boolean isText() {
        return SegmentType.TEXT.equals(type);
    }

    public String getString(String key) {
        JsonElement element = data.get(key);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        return element.isJsonPrimitive() ? element.getAsString() : element.toString();
    }

    public long getLong(String key, long defaultValue) {
        JsonElement element = data.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            return element.getAsLong();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    public int getInt(String key, int defaultValue) {
        JsonElement element = data.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            return element.getAsInt();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    public boolean has(String key) {
        JsonElement element = data.get(key);
        return element != null && !element.isJsonNull();
    }

    public MessageSegment put(String key, String value) {
        if (key != null && value != null) {
            data.addProperty(key, value);
        }
        return this;
    }

    public MessageSegment put(String key, Number value) {
        if (key != null && value != null) {
            data.addProperty(key, value);
        }
        return this;
    }

    public MessageSegment put(String key, boolean value) {
        data.addProperty(key, value ? "1" : "0");
        return this;
    }

    public MessageSegment put(String key, JsonElement value) {
        if (key != null && value != null) {
            data.add(key, value);
        }
        return this;
    }

    public JsonObject toJson() {
        JsonObject object = new JsonObject();
        object.addProperty("type", type);
        object.add("data", data);
        return object;
    }

    /** 转成 CQ 码字符串表示。 */
    public String toCQCode() {
        return CQCode.toCQCode(this);
    }

    @Override
    public String toString() {
        return toCQCode();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MessageSegment)) {
            return false;
        }
        MessageSegment that = (MessageSegment) other;
        return type.equals(that.type) && data.equals(that.data);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, data);
    }

    private static String requireArg(String value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("消息段参数 " + name + " 不能为空");
        }
        return value;
    }
}
