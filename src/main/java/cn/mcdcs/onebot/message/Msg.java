package cn.mcdcs.onebot.message;

/**
 * 链式消息构建器，纯语法糖。
 *
 * <pre>{@code
 * Message message = Msg.create()
 *         .reply(messageId)
 *         .at(userId).text(" 你好")
 *         .image("http://example.com/1.png")
 *         .build();
 * }</pre>
 */
public final class Msg {

    private final Message message = new Message();

    private Msg() {
    }

    public static Msg create() {
        return new Msg();
    }

    public Msg text(String text) {
        message.addText(text);
        return this;
    }

    public Msg face(int id) {
        message.addFace(id);
        return this;
    }

    public Msg image(String file) {
        message.addImage(file);
        return this;
    }

    public Msg record(String file) {
        message.addRecord(file);
        return this;
    }

    public Msg at(long userId) {
        message.addAt(userId);
        return this;
    }

    public Msg atAll() {
        message.addAtAll();
        return this;
    }

    public Msg reply(long messageId) {
        message.addReply(messageId);
        return this;
    }

    public Msg segment(MessageSegment segment) {
        message.addSegment(segment);
        return this;
    }

    public Message build() {
        return message;
    }

    @Override
    public String toString() {
        return message.toCQCode();
    }
}
