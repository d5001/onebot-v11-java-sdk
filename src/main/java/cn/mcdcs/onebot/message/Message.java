package cn.mcdcs.onebot.message;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.RandomAccess;

/**
 * 一条消息 = 一串消息段，对应协议 {@code message/array.md} 的「消息段数组」。
 *
 * <p>继承 {@link AbstractList} 是为了让使用者能用熟悉的 {@code List} 接口拼装消息：
 * <pre>{@code
 * Message message = new Message()
 *         .addAt(10001000)
 *         .addText(" 你好")
 *         .addImage("http://example.com/1.png");
 * }</pre>
 *
 * <p>作为 API 参数时始终序列化为数组格式，避免 CQ 码的转义坑；
 * 需要字符串格式时显式调用 {@link #toCQCode()}。</p>
 */
public final class Message extends AbstractList<MessageSegment> implements RandomAccess {

    private final List<MessageSegment> segments;

    public Message() {
        this.segments = new ArrayList<MessageSegment>();
    }

    public Message(Collection<MessageSegment> segments) {
        this.segments = new ArrayList<MessageSegment>();
        if (segments != null) {
            this.segments.addAll(segments);
        }
    }

    // ------------------------------------------------------------------
    // 工厂方法
    // ------------------------------------------------------------------

    public static Message empty() {
        return new Message();
    }

    public static Message of(MessageSegment... segments) {
        Message message = new Message();
        if (segments != null) {
            message.segments.addAll(Arrays.asList(segments));
        }
        return message;
    }

    public static Message of(Collection<MessageSegment> segments) {
        return new Message(segments);
    }

    public static Message text(String text) {
        return of(MessageSegment.text(text));
    }

    /**
     * 解析字符串格式（CQ 码）消息。
     */
    public static Message parse(String cqCode) {
        return CQCode.parse(cqCode);
    }

    // ------------------------------------------------------------------
    // List 实现
    // ------------------------------------------------------------------

    @Override
    public MessageSegment get(int index) {
        return segments.get(index);
    }

    @Override
    public int size() {
        return segments.size();
    }

    @Override
    public void add(int index, MessageSegment element) {
        if (element == null) {
            throw new IllegalArgumentException("消息段不能为 null");
        }
        segments.add(index, element);
    }

    @Override
    public MessageSegment set(int index, MessageSegment element) {
        if (element == null) {
            throw new IllegalArgumentException("消息段不能为 null");
        }
        return segments.set(index, element);
    }

    @Override
    public MessageSegment remove(int index) {
        return segments.remove(index);
    }

    @Override
    public void clear() {
        segments.clear();
    }

    // ------------------------------------------------------------------
    // 链式构建
    // ------------------------------------------------------------------

    public Message addSegment(MessageSegment segment) {
        add(segment);
        return this;
    }

    public Message addSegments(MessageSegment... values) {
        if (values != null) {
            for (MessageSegment value : values) {
                add(value);
            }
        }
        return this;
    }

    public Message addText(String text) {
        return addSegment(MessageSegment.text(text));
    }

    public Message addFace(int id) {
        return addSegment(MessageSegment.face(id));
    }

    public Message addImage(String file) {
        return addSegment(MessageSegment.image(file));
    }

    public Message addRecord(String file) {
        return addSegment(MessageSegment.record(file));
    }

    public Message addAt(long userId) {
        return addSegment(MessageSegment.at(userId));
    }

    public Message addAtAll() {
        return addSegment(MessageSegment.atAll());
    }

    public Message addReply(long messageId) {
        return addSegment(MessageSegment.reply(messageId));
    }

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    /** 不可变视图。 */
    public List<MessageSegment> getSegments() {
        return Collections.unmodifiableList(segments);
    }

    /** 只取纯文本段拼接，忽略所有多媒体段。 */
    public String getPlainText() {
        StringBuilder builder = new StringBuilder();
        for (MessageSegment segment : segments) {
            if (segment.isText()) {
                String text = segment.getString("text");
                if (text != null) {
                    builder.append(text);
                }
            }
        }
        return builder.toString();
    }

    /** 第一条 {@code reply} 段引用的消息 ID，没有则返回 {@code null}。 */
    public Long getReplyMessageId() {
        for (MessageSegment segment : segments) {
            if (segment.is(SegmentType.REPLY)) {
                long id = segment.getLong("id", -1L);
                return id >= 0 ? Long.valueOf(id) : null;
            }
        }
        return null;
    }

    public boolean hasType(String type) {
        for (MessageSegment segment : segments) {
            if (segment.is(type)) {
                return true;
            }
        }
        return false;
    }

    /** 不包含任何消息段，或仅包含空白文本。 */
    public boolean isBlank() {
        if (segments.isEmpty()) {
            return true;
        }
        for (MessageSegment segment : segments) {
            if (!segment.isText()) {
                return false;
            }
            String text = segment.getString("text");
            if (text != null && !text.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public Message copy() {
        return new Message(segments);
    }

    // ------------------------------------------------------------------
    // 序列化
    // ------------------------------------------------------------------

    /** 转换为字符串格式（CQ 码）。 */
    public String toCQCode() {
        return CQCode.toCQCode(this);
    }

    @Override
    public String toString() {
        return toCQCode();
    }
}
