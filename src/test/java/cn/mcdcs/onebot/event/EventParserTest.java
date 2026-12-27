package cn.mcdcs.onebot.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 逐个事件类型的解析用例，JSON 均按协议文档的字段构造。
 */
class EventParserTest {

    @Test
    @DisplayName("私聊消息事件")
    void privateMessage() {
        OneBotEvent event = EventParser.parse("{\"time\":1515204254,\"self_id\":10001000,"
                + "\"post_type\":\"message\",\"message_type\":\"private\",\"sub_type\":\"friend\","
                + "\"message_id\":12,\"user_id\":12345678,\"message\":\"你好～\","
                + "\"raw_message\":\"你好～\",\"font\":456,"
                + "\"sender\":{\"user_id\":12345678,\"nickname\":\"小不点\",\"sex\":\"male\",\"age\":18}}");

        PrivateMessageEvent message = assertInstanceOf(PrivateMessageEvent.class, event);
        assertEquals(1515204254L, message.getTime());
        assertEquals(10001000L, message.getSelfId());
        assertEquals(12L, message.getMessageId());
        assertEquals(12345678L, message.getUserId());
        assertEquals("你好～", message.getPlainText());
        assertEquals("你好～", message.getRawMessage());
        assertEquals(456, message.getFont());
        assertEquals("friend", message.getSubType());
        assertNotNull(message.getSender());
        assertEquals("小不点", message.getSender().getNickname());
        assertEquals("male", message.getSender().getSex());
        assertEquals(Integer.valueOf(18), message.getSender().getAge());
    }

    @Test
    @DisplayName("群消息事件含匿名信息")
    void groupMessage() {
        OneBotEvent event = EventParser.parse("{\"time\":1,\"self_id\":2,\"post_type\":\"message\","
                + "\"message_type\":\"group\",\"sub_type\":\"anonymous\",\"message_id\":3,"
                + "\"group_id\":111,\"user_id\":222,\"message\":[{\"type\":\"text\",\"data\":{\"text\":\"hi\"}}],"
                + "\"anonymous\":{\"id\":333,\"name\":\"匿名\",\"flag\":\"abc\"},"
                + "\"sender\":{\"user_id\":222,\"nickname\":\"n\",\"card\":\"c\",\"role\":\"member\"}}");

        GroupMessageEvent message = assertInstanceOf(GroupMessageEvent.class, event);
        assertEquals(111L, message.getGroupId());
        assertEquals(222L, message.getUserId());
        assertEquals("hi", message.getPlainText());
        assertTrue(message.isAnonymous());
        assertEquals("abc", message.getAnonymous().getFlag());
        assertEquals("c", message.getSender().getCard());
        assertEquals("c", message.getSender().getDisplayName());
        assertEquals("member", message.getSender().getRole());
    }

    @Test
    @DisplayName("非匿名群消息的 anonymous 为 null")
    void groupMessageWithoutAnonymous() {
        GroupMessageEvent event = (GroupMessageEvent) EventParser.parse(
                "{\"post_type\":\"message\",\"message_type\":\"group\",\"group_id\":1,"
                        + "\"user_id\":2,\"message\":\"x\",\"anonymous\":null}");
        assertFalse(event.isAnonymous());
        assertNull(event.getAnonymous());
    }

    @Test
    @DisplayName("群文件上传")
    void groupUpload() {
        GroupUploadNoticeEvent event = assertInstanceOf(GroupUploadNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"group_upload\","
                        + "\"group_id\":1,\"user_id\":2,"
                        + "\"file\":{\"id\":\"f1\",\"name\":\"a.txt\",\"size\":1024,\"busid\":5}}"));
        assertEquals(1L, event.getGroupId());
        assertEquals("a.txt", event.getFile().getName());
        assertEquals(Long.valueOf(1024L), event.getFile().getSize());
        assertEquals(Long.valueOf(5L), event.getFile().getBusid());
    }

    @Test
    @DisplayName("群管理员变动")
    void groupAdmin() {
        GroupAdminNoticeEvent event = assertInstanceOf(GroupAdminNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"group_admin\","
                        + "\"sub_type\":\"set\",\"group_id\":1,\"user_id\":2}"));
        assertTrue(event.isSet());
        assertFalse(event.isUnset());
    }

    @Test
    @DisplayName("群成员减少")
    void groupDecrease() {
        GroupDecreaseNoticeEvent event = assertInstanceOf(GroupDecreaseNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"group_decrease\","
                        + "\"sub_type\":\"kick\",\"group_id\":1,\"operator_id\":3,\"user_id\":2}"));
        assertEquals(3L, event.getOperatorId());
        assertEquals(2L, event.getUserId());
        assertTrue(event.isKick());
    }

    @Test
    @DisplayName("群成员增加")
    void groupIncrease() {
        GroupIncreaseNoticeEvent event = assertInstanceOf(GroupIncreaseNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"group_increase\","
                        + "\"sub_type\":\"approve\",\"group_id\":1,\"operator_id\":3,\"user_id\":2}"));
        assertTrue(event.isApprove());
        assertFalse(event.isInvite());
    }

    @Test
    @DisplayName("群禁言")
    void groupBan() {
        GroupBanNoticeEvent event = assertInstanceOf(GroupBanNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"group_ban\","
                        + "\"sub_type\":\"ban\",\"group_id\":1,\"operator_id\":3,\"user_id\":2,"
                        + "\"duration\":600}"));
        assertEquals(600L, event.getDuration());
        assertTrue(event.isBan());
    }

    @Test
    @DisplayName("好友添加")
    void friendAdd() {
        FriendAddNoticeEvent event = assertInstanceOf(FriendAddNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"friend_add\","
                        + "\"user_id\":2}"));
        assertEquals(2L, event.getUserId());
    }

    @Test
    @DisplayName("群消息撤回")
    void groupRecall() {
        GroupRecallNoticeEvent event = assertInstanceOf(GroupRecallNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"group_recall\","
                        + "\"group_id\":1,\"user_id\":2,\"operator_id\":3,\"message_id\":4}"));
        assertEquals(4L, event.getMessageId());
        assertEquals(3L, event.getOperatorId());
    }

    @Test
    @DisplayName("好友消息撤回")
    void friendRecall() {
        FriendRecallNoticeEvent event = assertInstanceOf(FriendRecallNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"friend_recall\","
                        + "\"user_id\":2,\"message_id\":4}"));
        assertEquals(4L, event.getMessageId());
    }

    @Test
    @DisplayName("群内戳一戳")
    void poke() {
        PokeNoticeEvent event = assertInstanceOf(PokeNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"notify\","
                        + "\"sub_type\":\"poke\",\"group_id\":1,\"user_id\":2,\"target_id\":3}"));
        assertEquals(3L, event.getTargetId());
        assertEquals("poke", event.getSubType());
    }

    @Test
    @DisplayName("群红包运气王")
    void luckyKing() {
        LuckyKingNoticeEvent event = assertInstanceOf(LuckyKingNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"notify\","
                        + "\"sub_type\":\"lucky_king\",\"group_id\":1,\"user_id\":2,\"target_id\":3}"));
        assertEquals(3L, event.getLuckyKingId());
    }

    @Test
    @DisplayName("群成员荣誉变更")
    void honor() {
        HonorNoticeEvent event = assertInstanceOf(HonorNoticeEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"notify\","
                        + "\"sub_type\":\"honor\",\"group_id\":1,\"user_id\":2,"
                        + "\"honor_type\":\"talkative\"}"));
        assertEquals("talkative", event.getHonorType());
    }

    @Test
    @DisplayName("加好友请求")
    void friendRequest() {
        FriendRequestEvent event = assertInstanceOf(FriendRequestEvent.class,
                EventParser.parse("{\"post_type\":\"request\",\"request_type\":\"friend\","
                        + "\"user_id\":2,\"comment\":\"我是谁\",\"flag\":\"f1\"}"));
        assertEquals("我是谁", event.getComment());
        assertEquals("f1", event.getFlag());
    }

    @Test
    @DisplayName("加群请求与邀请")
    void groupRequest() {
        GroupRequestEvent add = assertInstanceOf(GroupRequestEvent.class,
                EventParser.parse("{\"post_type\":\"request\",\"request_type\":\"group\","
                        + "\"sub_type\":\"add\",\"group_id\":1,\"user_id\":2,\"comment\":\"c\","
                        + "\"flag\":\"f\"}"));
        assertEquals(1L, add.getGroupId());
        assertFalse(add.isInvite());

        GroupRequestEvent invite = assertInstanceOf(GroupRequestEvent.class,
                EventParser.parse("{\"post_type\":\"request\",\"request_type\":\"group\","
                        + "\"sub_type\":\"invite\",\"group_id\":1,\"user_id\":2,\"flag\":\"f\"}"));
        assertTrue(invite.isInvite());
    }

    @Test
    @DisplayName("生命周期元事件")
    void lifecycle() {
        LifecycleMetaEvent event = assertInstanceOf(LifecycleMetaEvent.class,
                EventParser.parse("{\"post_type\":\"meta_event\",\"meta_event_type\":\"lifecycle\","
                        + "\"sub_type\":\"connect\",\"time\":1,\"self_id\":2}"));
        assertTrue(event.isConnect());
    }

    @Test
    @DisplayName("心跳元事件带状态")
    void heartbeat() {
        HeartbeatMetaEvent event = assertInstanceOf(HeartbeatMetaEvent.class,
                EventParser.parse("{\"post_type\":\"meta_event\",\"meta_event_type\":\"heartbeat\","
                        + "\"status\":{\"online\":true,\"good\":true},\"interval\":15000}"));
        assertEquals(15000L, event.getInterval());
        assertNotNull(event.getStatus());
        assertTrue(event.getStatus().isOnline());
        assertTrue(event.getStatus().isGood());
        assertNotNull(event.getStatus().getRaw());
    }

    @Test
    @DisplayName("未知事件退化为 UnknownEvent 而不丢失")
    void unknownEvent() {
        OneBotEvent event = EventParser.parse("{\"post_type\":\"something_new\","
                + "\"time\":1,\"self_id\":2}");
        assertInstanceOf(UnknownEvent.class, event);
        assertEquals("something_new", event.getPostType());
        assertNotNull(event.getRaw());
    }

    @Test
    @DisplayName("未知的通知子类型退化为 UnknownEvent")
    void unknownNotice() {
        assertInstanceOf(UnknownEvent.class,
                EventParser.parse("{\"post_type\":\"notice\",\"notice_type\":\"weird\",\"time\":1}"));
    }

    @Test
    @DisplayName("缺失 post_type 也不抛异常")
    void missingPostType() {
        assertInstanceOf(UnknownEvent.class, EventParser.parse("{\"time\":1}"));
    }

    @Test
    @DisplayName("事件保留原始 JSON 用于兜底")
    void keepsRawJson() {
        OneBotEvent event = EventParser.parse("{\"post_type\":\"notice\","
                + "\"notice_type\":\"group_upload\",\"group_id\":1,\"user_id\":2,"
                + "\"file\":{\"id\":\"x\"},\"extra_field\":\"value\"}");
        assertEquals("value", event.getRaw().get("extra_field").getAsString());
    }

    @Test
    @DisplayName("缺失可选字段时使用安全默认值")
    void missingOptionalFields() {
        GroupMessageEvent event = (GroupMessageEvent) EventParser.parse(
                "{\"post_type\":\"message\",\"message_type\":\"group\"}");
        assertEquals(0L, event.getGroupId());
        assertEquals(-1L, event.getMessageId());
        assertEquals("", event.getPlainText());
        assertNull(event.getSender());
        assertNull(event.getMessage().getReplyMessageId());
    }
}
