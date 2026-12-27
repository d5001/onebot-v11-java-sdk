package cn.mcdcs.onebot.event;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import cn.mcdcs.onebot.internal.Json;
import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageJson;
import cn.mcdcs.onebot.model.Anonymous;
import cn.mcdcs.onebot.model.FileInfo;
import cn.mcdcs.onebot.model.MessageSender;
import cn.mcdcs.onebot.model.StatusInfo;

/**
 * 把上报的 JSON 解析成强类型事件对象。
 *
 * <p>解析按 {@code post_type} / {@code notice_type} / {@code request_type} /
 * {@code meta_event_type} 逐层派发；无法识别的组合退化为 {@link UnknownEvent}，
 * 保证协议扩展时不会丢事件。</p>
 */
public final class EventParser {

    private EventParser() {
    }

    public static OneBotEvent parse(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new JsonParseException("事件 JSON 为空");
        }
        return parse(Json.parseObject(json));
    }

    public static OneBotEvent parse(JsonObject json) {
        if (json == null) {
            throw new JsonParseException("事件 JSON 为 null");
        }
        OneBotEvent event = dispatch(json);
        event.setTime(optLong(json, "time", 0L));
        event.setSelfId(optLong(json, "self_id", 0L));
        event.setPostType(optString(json, "post_type"));
        event.setRaw(json);
        return event;
    }

    private static OneBotEvent dispatch(JsonObject json) {
        String postType = optString(json, "post_type");
        if (postType == null) {
            return new UnknownEvent();
        }
        switch (postType) {
            case PostType.MESSAGE:
                return parseMessage(json);
            case PostType.NOTICE:
                return parseNotice(json);
            case PostType.REQUEST:
                return parseRequest(json);
            case PostType.META_EVENT:
                return parseMeta(json);
            default:
                return new UnknownEvent();
        }
    }

    // ------------------------------------------------------------------
    // 消息事件
    // ------------------------------------------------------------------

    private static OneBotEvent parseMessage(JsonObject json) {
        String messageType = optString(json, "message_type");
        MessageEvent event;
        if ("group".equals(messageType)) {
            GroupMessageEvent groupEvent = new GroupMessageEvent();
            groupEvent.setGroupId(optLong(json, "group_id", 0L));
            groupEvent.setAnonymous(optObject(json, "anonymous", Anonymous.class));
            event = groupEvent;
        } else if ("private".equals(messageType)) {
            event = new PrivateMessageEvent();
        } else {
            return new UnknownEvent();
        }

        event.setMessageType(messageType);
        event.setSubType(optString(json, "sub_type"));
        event.setMessageId(optLong(json, "message_id", -1L));
        event.setUserId(optLong(json, "user_id", 0L));
        event.setFont(optInt(json, "font", 0));
        event.setRawMessage(optString(json, "raw_message"));
        event.setSender(optObject(json, "sender", MessageSender.class));

        JsonElement messageElement = json.get("message");
        Message message = MessageJson.fromJson(messageElement);
        event.setMessage(message);
        if (event.getRawMessage() == null) {
            event.setRawMessage(message.toCQCode());
        }
        return event;
    }

    // ------------------------------------------------------------------
    // 通知事件
    // ------------------------------------------------------------------

    private static OneBotEvent parseNotice(JsonObject json) {
        String noticeType = optString(json, "notice_type");
        if (noticeType == null) {
            return new UnknownEvent();
        }
        String subType = optString(json, "sub_type");
        switch (noticeType) {
            case "group_upload": {
                GroupUploadNoticeEvent event = new GroupUploadNoticeEvent();
                event.setNoticeType(noticeType);
                event.setGroupId(optLong(json, "group_id", 0L));
                event.setUserId(optLong(json, "user_id", 0L));
                event.setFile(optObject(json, "file", FileInfo.class));
                return event;
            }
            case "group_admin": {
                GroupAdminNoticeEvent event = new GroupAdminNoticeEvent();
                event.setNoticeType(noticeType);
                event.setSubType(subType);
                event.setGroupId(optLong(json, "group_id", 0L));
                event.setUserId(optLong(json, "user_id", 0L));
                return event;
            }
            case "group_decrease": {
                GroupDecreaseNoticeEvent event = new GroupDecreaseNoticeEvent();
                event.setNoticeType(noticeType);
                event.setSubType(subType);
                event.setGroupId(optLong(json, "group_id", 0L));
                event.setOperatorId(optLong(json, "operator_id", 0L));
                event.setUserId(optLong(json, "user_id", 0L));
                return event;
            }
            case "group_increase": {
                GroupIncreaseNoticeEvent event = new GroupIncreaseNoticeEvent();
                event.setNoticeType(noticeType);
                event.setSubType(subType);
                event.setGroupId(optLong(json, "group_id", 0L));
                event.setOperatorId(optLong(json, "operator_id", 0L));
                event.setUserId(optLong(json, "user_id", 0L));
                return event;
            }
            case "group_ban": {
                GroupBanNoticeEvent event = new GroupBanNoticeEvent();
                event.setNoticeType(noticeType);
                event.setSubType(subType);
                event.setGroupId(optLong(json, "group_id", 0L));
                event.setOperatorId(optLong(json, "operator_id", 0L));
                event.setUserId(optLong(json, "user_id", 0L));
                event.setDuration(optLong(json, "duration", 0L));
                return event;
            }
            case "friend_add": {
                FriendAddNoticeEvent event = new FriendAddNoticeEvent();
                event.setNoticeType(noticeType);
                event.setUserId(optLong(json, "user_id", 0L));
                return event;
            }
            case "group_recall": {
                GroupRecallNoticeEvent event = new GroupRecallNoticeEvent();
                event.setNoticeType(noticeType);
                event.setGroupId(optLong(json, "group_id", 0L));
                event.setUserId(optLong(json, "user_id", 0L));
                event.setOperatorId(optLong(json, "operator_id", 0L));
                event.setMessageId(optLong(json, "message_id", -1L));
                return event;
            }
            case "friend_recall": {
                FriendRecallNoticeEvent event = new FriendRecallNoticeEvent();
                event.setNoticeType(noticeType);
                event.setUserId(optLong(json, "user_id", 0L));
                event.setMessageId(optLong(json, "message_id", -1L));
                return event;
            }
            case "notify": {
                return parseNotify(json, noticeType, subType);
            }
            default:
                return new UnknownEvent();
        }
    }

    private static OneBotEvent parseNotify(JsonObject json, String noticeType, String subType) {
        NotifyNoticeEvent event;
        if ("honor".equals(subType)) {
            HonorNoticeEvent honorEvent = new HonorNoticeEvent();
            honorEvent.setHonorType(optString(json, "honor_type"));
            event = honorEvent;
        } else if ("poke".equals(subType)) {
            event = new PokeNoticeEvent();
        } else if ("lucky_king".equals(subType)) {
            event = new LuckyKingNoticeEvent();
        } else {
            return new UnknownEvent();
        }
        event.setNoticeType(noticeType);
        event.setSubType(subType);
        event.setGroupId(optLong(json, "group_id", 0L));
        event.setUserId(optLong(json, "user_id", 0L));
        event.setTargetId(optLong(json, "target_id", 0L));
        return event;
    }

    // ------------------------------------------------------------------
    // 请求事件
    // ------------------------------------------------------------------

    private static OneBotEvent parseRequest(JsonObject json) {
        String requestType = optString(json, "request_type");
        if (requestType == null) {
            return new UnknownEvent();
        }
        RequestEvent event;
        if ("friend".equals(requestType)) {
            event = new FriendRequestEvent();
        } else if ("group".equals(requestType)) {
            GroupRequestEvent groupEvent = new GroupRequestEvent();
            groupEvent.setSubType(optString(json, "sub_type"));
            groupEvent.setGroupId(optLong(json, "group_id", 0L));
            event = groupEvent;
        } else {
            return new UnknownEvent();
        }
        event.setRequestType(requestType);
        event.setUserId(optLong(json, "user_id", 0L));
        event.setComment(optString(json, "comment"));
        event.setFlag(optString(json, "flag"));
        return event;
    }

    // ------------------------------------------------------------------
    // 元事件
    // ------------------------------------------------------------------

    private static OneBotEvent parseMeta(JsonObject json) {
        String metaType = optString(json, "meta_event_type");
        if (metaType == null) {
            return new UnknownEvent();
        }
        if ("lifecycle".equals(metaType)) {
            LifecycleMetaEvent event = new LifecycleMetaEvent();
            event.setMetaEventType(metaType);
            event.setSubType(optString(json, "sub_type"));
            return event;
        }
        if ("heartbeat".equals(metaType)) {
            HeartbeatMetaEvent event = new HeartbeatMetaEvent();
            event.setMetaEventType(metaType);
            event.setInterval(optLong(json, "interval", 0L));
            StatusInfo status = optObject(json, "status", StatusInfo.class);
            if (status != null) {
                JsonElement statusJson = json.get("status");
                if (statusJson != null && statusJson.isJsonObject()) {
                    status.setRaw(statusJson.getAsJsonObject());
                }
            }
            event.setStatus(status);
            return event;
        }
        return new UnknownEvent();
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    private static String optString(JsonObject json, String name) {
        JsonElement element = json.get(name);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }
        return element.getAsString();
    }

    private static long optLong(JsonObject json, String name, long defaultValue) {
        JsonElement element = json.get(name);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            return element.getAsLong();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    private static int optInt(JsonObject json, String name, int defaultValue) {
        JsonElement element = json.get(name);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return defaultValue;
        }
        try {
            return element.getAsInt();
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    private static <T> T optObject(JsonObject json, String name, Class<T> type) {
        JsonElement element = json.get(name);
        if (element == null || element.isJsonNull() || !element.isJsonObject()) {
            return null;
        }
        try {
            return Json.fromJson(element, type);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
