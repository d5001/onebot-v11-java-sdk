package cn.mcdcs.onebot.message;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 字符串格式（CQ 码）的转义与解析，全部用例对应协议 {@code message/string.md}。
 */
class CQCodeTest {

    @Test
    @DisplayName("纯文本转义规则与协议示例一致")
    void escapeMatchesSpec() {
        String raw = "- [x] 使用 `&data` 获取地址";
        String escaped = CQCode.escape(raw);
        assertEquals("- &#91;x&#93; 使用 `&amp;data` 获取地址", escaped);
        assertEquals(raw, CQCode.unescape(escaped));
    }

    @Test
    @DisplayName("&amp;#91; 不会被二次解码成 [")
    void unescapeIsNotRecursive() {
        assertEquals("&#91;", CQCode.unescape("&amp;#91;"));
    }

    @Test
    @DisplayName("CQ 参数额外转义半角逗号")
    void escapeParamAlsoEscapesComma() {
        assertEquals("震惊&#44;小伙", CQCode.escapeParam("震惊,小伙"));
        assertEquals("震惊,小伙", CQCode.unescapeParam("震惊&#44;小伙"));
    }

    @Test
    @DisplayName("解析纯文本消息")
    void parsePlainText() {
        Message message = CQCode.parse("你好～");
        assertEquals(1, message.size());
        assertTrue(message.get(0).isText());
        assertEquals("你好～", message.getPlainText());
    }

    @Test
    @DisplayName("解析协议给出的混合示例")
    void parseMixedExample() {
        Message message = CQCode.parse("[CQ:face,id=178]看看我刚拍的照片[CQ:image,file=123.jpg]");
        assertEquals(3, message.size());
        assertEquals(SegmentType.FACE, message.get(0).getType());
        assertEquals("178", message.get(0).getString("id"));
        assertEquals(SegmentType.TEXT, message.get(1).getType());
        assertEquals("看看我刚拍的照片", message.get(1).getString("text"));
        assertEquals(SegmentType.IMAGE, message.get(2).getType());
        assertEquals("123.jpg", message.get(2).getString("file"));
    }

    @Test
    @DisplayName("参数值中的等号只按第一个 = 切分")
    void parseValueWithEqualsSign() {
        Message message = CQCode.parse("[CQ:share,title=标题中有=等号,url=http://baidu.com]");
        assertEquals("share", message.get(0).getType());
        assertEquals("标题中有=等号", message.get(0).getString("title"));
        assertEquals("http://baidu.com", message.get(0).getString("url"));
    }

    @Test
    @DisplayName("路径里带 & 的 URL 能正确还原")
    void parseUrlWithAmpersand() {
        Message message = CQCode.parse("[CQ:share,url=http://baidu.com/?a=1&amp;b=2]");
        assertEquals("http://baidu.com/?a=1&b=2", message.get(0).getString("url"));
    }

    @Test
    @DisplayName("未闭合的 [CQ: 整体当纯文本")
    void parseUnclosedCqCodeAsText() {
        Message message = CQCode.parse("前缀[CQ:face,id=1");
        assertEquals(1, message.size());
        assertTrue(message.get(0).isText());
        assertEquals("前缀[CQ:face,id=1", message.get(0).getString("text"));
    }

    @Test
    @DisplayName("未转义的逗号容错并回上一个参数值")
    void parseToleratesUnescapedComma() {
        Message message = CQCode.parse("[CQ:json,data={\"app\":\"a,b\"}]");
        assertEquals("json", message.get(0).getType());
        assertEquals("{\"app\":\"a,b\"}", message.get(0).getString("data"));
    }

    @Test
    @DisplayName("文本与消息段互转可往返")
    void roundTrip() {
        String cq = "[CQ:at,qq=10001000] 你好 [CQ:face,id=178]";
        assertEquals(cq, CQCode.parse(cq).toCQCode());
    }

    @Test
    @DisplayName("合并转发自定义节点的 content 按协议示例转义")
    void nodeContentEscaping() {
        Message content = Message.of(MessageSegment.face(123), MessageSegment.text("哈喽～"));
        MessageSegment node = MessageSegment.node(10001000L, "某人", content);
        String cq = node.toCQCode();
        assertTrue(cq.startsWith("[CQ:node,"));
        assertTrue(cq.contains("content=&#91;CQ:face&#44;id=123&#93;哈喽～"), cq);
    }

    @Test
    @DisplayName("空消息与 null 安全")
    void nullSafety() {
        assertTrue(CQCode.parse(null).isEmpty());
        assertTrue(CQCode.parse("").isEmpty());
        assertEquals("", CQCode.toCQCode((Message) null));
        assertEquals("", CQCode.toCQCode((MessageSegment) null));
        assertNull(CQCode.escape(null));
    }

    @Test
    @DisplayName("解析后能取回回复引用的消息 ID")
    void replySegment() {
        Message message = CQCode.parse("[CQ:reply,id=123456]收到");
        assertEquals(Long.valueOf(123456L), message.getReplyMessageId());
    }

    @Test
    @DisplayName("没有 reply 段时返回 null")
    void noReplySegment() {
        assertNull(CQCode.parse("收到").getReplyMessageId());
        assertFalse(CQCode.parse("收到").hasType(SegmentType.IMAGE));
    }
}
