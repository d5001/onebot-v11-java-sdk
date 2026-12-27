package cn.mcdcs.onebot.message;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 消息段与消息的构造、查询。
 */
class MessageTest {

    @Test
    @DisplayName("消息段 JSON 结构符合数组格式定义")
    void segmentJsonShape() {
        MessageSegment segment = MessageSegment.image("123.jpg");
        JsonObject json = segment.toJson();
        assertEquals("image", json.get("type").getAsString());
        assertEquals("123.jpg", json.getAsJsonObject("data").get("file").getAsString());
    }

    @Test
    @DisplayName("所有工厂方法都生成正确的 type")
    void factoryTypes() {
        assertEquals("text", MessageSegment.text("a").getType());
        assertEquals("face", MessageSegment.face(1).getType());
        assertEquals("image", MessageSegment.image("f").getType());
        assertEquals("record", MessageSegment.record("f").getType());
        assertEquals("video", MessageSegment.video("f").getType());
        assertEquals("at", MessageSegment.at(1L).getType());
        assertEquals("at", MessageSegment.atAll().getType());
        assertEquals("rps", MessageSegment.rps().getType());
        assertEquals("dice", MessageSegment.dice().getType());
        assertEquals("shake", MessageSegment.shake().getType());
        assertEquals("poke", MessageSegment.poke("126", "2003").getType());
        assertEquals("anonymous", MessageSegment.anonymous().getType());
        assertEquals("share", MessageSegment.share("u", "t", null, null).getType());
        assertEquals("contact", MessageSegment.contactFriend(1L).getType());
        assertEquals("location", MessageSegment.location("1", "2", null, null).getType());
        assertEquals("music", MessageSegment.music("163", 1L).getType());
        assertEquals("reply", MessageSegment.reply(1L).getType());
        assertEquals("forward", MessageSegment.forward("id").getType());
        assertEquals("node", MessageSegment.node(1L, "n", Message.text("c")).getType());
        assertEquals("xml", MessageSegment.xml("<a/>").getType());
        assertEquals("json", MessageSegment.json("{}").getType());
    }

    @Test
    @DisplayName("@全体成员使用 qq=all")
    void atAllUsesAllLiteral() {
        assertEquals("all", MessageSegment.atAll().getString("qq"));
    }

    @Test
    @DisplayName("闪照带上 type=flash")
    void flashImage() {
        assertEquals("flash", MessageSegment.imageFlash("1.jpg").getString("type"));
    }

    @Test
    @DisplayName("链式构建消息")
    void buildMessageFluently() {
        Message message = new Message()
                .addReply(99L)
                .addAt(10001000L)
                .addText(" 你好")
                .addImage("http://example.com/1.png");

        assertEquals(4, message.size());
        assertEquals(" 你好", message.getPlainText());
        assertEquals(Long.valueOf(99L), message.getReplyMessageId());
        assertTrue(message.hasType(SegmentType.IMAGE));
    }

    @Test
    @DisplayName("Msg 构建器与 Message 等价")
    void msgBuilder() {
        Message built = Msg.create().at(1L).text(" hi").build();
        assertEquals(2, built.size());
        assertEquals(" hi", built.getPlainText());
    }

    @Test
    @DisplayName("空白判定")
    void blankDetection() {
        assertTrue(Message.empty().isBlank());
        assertTrue(Message.text("   ").isBlank());
        assertFalse(Message.text("x").isBlank());
        assertFalse(Message.of(MessageSegment.image("1.jpg")).isBlank());
    }

    @Test
    @DisplayName("getSegments 是不可变视图")
    void segmentsViewIsUnmodifiable() {
        Message message = Message.text("a");
        try {
            message.getSegments().clear();
            org.junit.jupiter.api.Assertions.fail("应当抛出 UnsupportedOperationException");
        } catch (UnsupportedOperationException expected) {
            // ok
        }
    }

    @Test
    @DisplayName("消息段的 1/0 布尔写法")
    void booleanStyleFlags() {
        assertEquals("1", MessageSegment.anonymous(true).getString("ignore"));
        assertEquals("0", MessageSegment.anonymous(false).getString("ignore"));
    }

    @Test
    @DisplayName("imageByUrl 附加缓存与代理参数")
    void imageByUrlOptions() {
        MessageSegment segment = MessageSegment.imageByUrl("http://a/1.png", false, true, 30);
        assertEquals("0", segment.getString("cache"));
        assertEquals("1", segment.getString("proxy"));
        assertEquals("30", segment.getString("timeout"));
    }

    @Test
    @DisplayName("自定义消息段可任意追加参数")
    void customSegment() {
        MessageSegment segment = MessageSegment.of("markdown").put("content", "# hi");
        assertEquals("markdown", segment.getType());
        assertEquals("# hi", segment.getString("content"));
        assertNotNull(segment.getData());
    }

    @Test
    @DisplayName("copy 是浅拷贝，互不影响")
    void copyIsIndependent() {
        Message original = Message.text("a");
        Message copy = original.copy();
        copy.addText("b");
        assertEquals(1, original.size());
        assertEquals(2, copy.size());
    }
}
