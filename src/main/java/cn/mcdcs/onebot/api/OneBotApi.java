package cn.mcdcs.onebot.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.util.List;

import cn.mcdcs.onebot.core.Action;
import cn.mcdcs.onebot.core.CallOptions;
import cn.mcdcs.onebot.core.OneBotResponse;
import cn.mcdcs.onebot.core.Params;
import cn.mcdcs.onebot.event.OneBotEvent;
import cn.mcdcs.onebot.message.Message;
import cn.mcdcs.onebot.message.MessageJson;
import cn.mcdcs.onebot.message.MessageSegment;
import cn.mcdcs.onebot.model.Anonymous;
import cn.mcdcs.onebot.model.Credentials;
import cn.mcdcs.onebot.model.FriendInfo;
import cn.mcdcs.onebot.model.GroupHonorInfo;
import cn.mcdcs.onebot.model.GroupInfo;
import cn.mcdcs.onebot.model.GroupMemberInfo;
import cn.mcdcs.onebot.model.LoginInfo;
import cn.mcdcs.onebot.model.MessageDetail;
import cn.mcdcs.onebot.model.StatusInfo;
import cn.mcdcs.onebot.model.StrangerInfo;
import cn.mcdcs.onebot.model.VersionInfo;
import cn.mcdcs.onebot.server.QuickOperation;

/**
 * OneBot v11 的强类型 API 门面。
 *
 * <p><b>只需要实现 {@link #call(String, JsonObject, CallOptions)} 一个方法</b>，
 * 其余 45 个方法都是 default 实现。因此自定义传输层极其轻量：
 * <pre>{@code
 * public class MyTransport implements OneBotApi {
 *     @Override
 *     public OneBotResponse call(String action, JsonObject params, CallOptions options) {
 *         // 把 action + params 发出去，把响应解析成 OneBotResponse 返回
 *     }
 * }
 * }</pre>
 *
 * <p>所有方法在 {@code status = failed} 时抛出 {@link cn.mcdcs.onebot.ApiException}，
 * 传输故障抛出 {@link cn.mcdcs.onebot.TransportException}。</p>
 */
public interface OneBotApi {

    /**
     * 唯一的抽象方法。
     *
     * @param action  动作名，已包含可能的后缀（{@code _async} / {@code _rate_limited}）
     * @param params  参数，无参数时为 {@code null}
     * @param options 调用选项，不为 {@code null}
     * @return 解析后的响应
     */
    OneBotResponse call(String action, JsonObject params, CallOptions options);

    default OneBotResponse call(String action, JsonObject params) {
        return call(action, params, CallOptions.DEFAULT);
    }

    default OneBotResponse call(String action) {
        return call(action, null, CallOptions.DEFAULT);
    }

    /** 异步调用，{@code status} 会是 {@code async}。 */
    default OneBotResponse callAsync(String action, JsonObject params) {
        return call(action, params, CallOptions.async());
    }

    /** 限速调用，由 OneBot 实现排队执行。 */
    default OneBotResponse callRateLimited(String action, JsonObject params) {
        return call(action, params, CallOptions.rateLimited());
    }

    // ==================================================================
    // 消息
    // ==================================================================

    default long sendPrivateMsg(long userId, Message message, boolean autoEscape) {
        return ApiSupport.messageId(ApiSupport.execute(this, Action.SEND_PRIVATE_MSG,
                Params.create()
                        .put("user_id", userId)
                        .put("message", message)
                        .put("auto_escape", autoEscape)));
    }

    default long sendPrivateMsg(long userId, Message message) {
        return sendPrivateMsg(userId, message, false);
    }

    /** 发私聊纯文本（按 CQ 码解析，通常纯文本无需转义）。 */
    default long sendPrivateMsg(long userId, String text) {
        return sendPrivateMsg(userId, Message.text(text));
    }

    /**
     * 发私聊字符串消息。
     *
     * @param autoEscape {@code true} 时把 {@code text} 当作纯文本，不解析其中的 CQ 码
     */
    default long sendPrivateMsg(long userId, String text, boolean autoEscape) {
        return sendPrivateMsg(userId, Message.text(text), autoEscape);
    }

    default long sendGroupMsg(long groupId, Message message, boolean autoEscape) {
        return ApiSupport.messageId(ApiSupport.execute(this, Action.SEND_GROUP_MSG,
                Params.create()
                        .put("group_id", groupId)
                        .put("message", message)
                        .put("auto_escape", autoEscape)));
    }

    default long sendGroupMsg(long groupId, Message message) {
        return sendGroupMsg(groupId, message, false);
    }

    default long sendGroupMsg(long groupId, String text) {
        return sendGroupMsg(groupId, Message.text(text));
    }

    /**
     * 发群字符串消息。
     *
     * @param autoEscape {@code true} 时把 {@code text} 当作纯文本，不解析其中的 CQ 码
     */
    default long sendGroupMsg(long groupId, String text, boolean autoEscape) {
        return sendGroupMsg(groupId, Message.text(text), autoEscape);
    }

    default long sendGroupMsg(long groupId, MessageSegment segment) {
        return sendGroupMsg(groupId, Message.of(segment));
    }

    /**
     * 通用发送接口。
     *
     * @param messageType {@code private} 或 {@code group}，传 {@code null} 则由 id 推断
     */
    default long sendMsg(String messageType, Long userId, Long groupId, Message message, boolean autoEscape) {
        return ApiSupport.messageId(ApiSupport.execute(this, Action.SEND_MSG,
                Params.create()
                        .put("message_type", messageType)
                        .put("user_id", userId)
                        .put("group_id", groupId)
                        .put("message", message)
                        .put("auto_escape", autoEscape)));
    }

    default void deleteMsg(long messageId) {
        ApiSupport.execute(this, Action.DELETE_MSG, Params.create().put("message_id", messageId));
    }

    default MessageDetail getMsg(long messageId) {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_MSG, Params.create().put("message_id", messageId)),
                new TypeToken<MessageDetail>() {
                });
    }

    default Message getForwardMsg(String id) {
        OneBotResponse response = ApiSupport.execute(this, Action.GET_FORWARD_MSG,
                Params.create().put("id", id));
        return MessageJson.fromJson(response.getDataField("message"));
    }

    // ==================================================================
    // 好友 / 陌生人
    // ==================================================================

    default void sendLike(long userId, int times) {
        ApiSupport.execute(this, Action.SEND_LIKE,
                Params.create().put("user_id", userId).put("times", times));
    }

    default void sendLike(long userId) {
        sendLike(userId, 1);
    }

    default StrangerInfo getStrangerInfo(long userId, boolean noCache) {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_STRANGER_INFO,
                        Params.create().put("user_id", userId).put("no_cache", noCache)),
                new TypeToken<StrangerInfo>() {
                });
    }

    default List<FriendInfo> getFriendList() {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_FRIEND_LIST, null),
                new TypeToken<List<FriendInfo>>() {
                });
    }

    // ==================================================================
    // 群
    // ==================================================================

    default void setGroupKick(long groupId, long userId, boolean rejectAddRequest) {
        ApiSupport.execute(this, Action.SET_GROUP_KICK,
                Params.create()
                        .put("group_id", groupId)
                        .put("user_id", userId)
                        .put("reject_add_request", rejectAddRequest));
    }

    default void setGroupKick(long groupId, long userId) {
        setGroupKick(groupId, userId, false);
    }

    /** @param duration 禁言时长，单位秒，{@code 0} 表示取消禁言 */
    default void setGroupBan(long groupId, long userId, long duration) {
        ApiSupport.execute(this, Action.SET_GROUP_BAN,
                Params.create()
                        .put("group_id", groupId)
                        .put("user_id", userId)
                        .put("duration", duration));
    }

    default void setGroupBan(long groupId, long userId) {
        setGroupBan(groupId, userId, 30 * 60L);
    }

    default void setGroupAnonymousBan(long groupId, Anonymous anonymous, long duration) {
        Params params = Params.create()
                .put("group_id", groupId)
                .put("duration", duration);
        if (anonymous != null) {
            params.put("anonymous", anonymous);
        }
        ApiSupport.execute(this, Action.SET_GROUP_ANONYMOUS_BAN, params);
    }

    default void setGroupAnonymousBan(long groupId, String anonymousFlag, long duration) {
        ApiSupport.execute(this, Action.SET_GROUP_ANONYMOUS_BAN,
                Params.create()
                        .put("group_id", groupId)
                        .put("anonymous_flag", anonymousFlag)
                        .put("duration", duration));
    }

    default void setGroupWholeBan(long groupId, boolean enable) {
        ApiSupport.execute(this, Action.SET_GROUP_WHOLE_BAN,
                Params.create().put("group_id", groupId).put("enable", enable));
    }

    default void setGroupAdmin(long groupId, long userId, boolean enable) {
        ApiSupport.execute(this, Action.SET_GROUP_ADMIN,
                Params.create()
                        .put("group_id", groupId)
                        .put("user_id", userId)
                        .put("enable", enable));
    }

    default void setGroupAnonymous(long groupId, boolean enable) {
        ApiSupport.execute(this, Action.SET_GROUP_ANONYMOUS,
                Params.create().put("group_id", groupId).put("enable", enable));
    }

    /** @param card 群名片，空字符串表示删除 */
    default void setGroupCard(long groupId, long userId, String card) {
        ApiSupport.execute(this, Action.SET_GROUP_CARD,
                Params.create()
                        .put("group_id", groupId)
                        .put("user_id", userId)
                        .put("card", card == null ? "" : card));
    }

    default void setGroupName(long groupId, String groupName) {
        ApiSupport.execute(this, Action.SET_GROUP_NAME,
                Params.create().put("group_id", groupId).put("group_name", groupName));
    }

    /** @param isDismiss 登录号是群主时，仅此项为 true 才能解散 */
    default void setGroupLeave(long groupId, boolean isDismiss) {
        ApiSupport.execute(this, Action.SET_GROUP_LEAVE,
                Params.create().put("group_id", groupId).put("is_dismiss", isDismiss));
    }

    default void setGroupLeave(long groupId) {
        setGroupLeave(groupId, false);
    }

    default void setGroupSpecialTitle(long groupId, long userId, String specialTitle, long duration) {
        ApiSupport.execute(this, Action.SET_GROUP_SPECIAL_TITLE,
                Params.create()
                        .put("group_id", groupId)
                        .put("user_id", userId)
                        .put("special_title", specialTitle == null ? "" : specialTitle)
                        .put("duration", duration));
    }

    default GroupInfo getGroupInfo(long groupId, boolean noCache) {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_GROUP_INFO,
                        Params.create().put("group_id", groupId).put("no_cache", noCache)),
                new TypeToken<GroupInfo>() {
                });
    }

    default GroupInfo getGroupInfo(long groupId) {
        return getGroupInfo(groupId, false);
    }

    default List<GroupInfo> getGroupList() {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_GROUP_LIST, null),
                new TypeToken<List<GroupInfo>>() {
                });
    }

    default GroupMemberInfo getGroupMemberInfo(long groupId, long userId, boolean noCache) {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_GROUP_MEMBER_INFO,
                        Params.create()
                                .put("group_id", groupId)
                                .put("user_id", userId)
                                .put("no_cache", noCache)),
                new TypeToken<GroupMemberInfo>() {
                });
    }

    default GroupMemberInfo getGroupMemberInfo(long groupId, long userId) {
        return getGroupMemberInfo(groupId, userId, false);
    }

    default List<GroupMemberInfo> getGroupMemberList(long groupId) {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_GROUP_MEMBER_LIST,
                        Params.create().put("group_id", groupId)),
                new TypeToken<List<GroupMemberInfo>>() {
                });
    }

    /**
     * @param type {@code all} / {@code active} / {@code performer} / {@code legend}
     *             / {@code strong_newbie} / {@code emotion}
     */
    default GroupHonorInfo getGroupHonorInfo(long groupId, String type) {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_GROUP_HONOR_INFO,
                        Params.create().put("group_id", groupId).put("type", type)),
                new TypeToken<GroupHonorInfo>() {
                });
    }

    default GroupHonorInfo getGroupHonorInfo(long groupId) {
        return getGroupHonorInfo(groupId, "all");
    }

    // ==================================================================
    // 请求处理
    // ==================================================================

    default void setFriendAddRequest(String flag, boolean approve, String remark) {
        ApiSupport.execute(this, Action.SET_FRIEND_ADD_REQUEST,
                Params.create()
                        .put("flag", flag)
                        .put("approve", approve)
                        .put("remark", remark));
    }

    default void setGroupAddRequest(String flag, String subType, boolean approve, String reason) {
        ApiSupport.execute(this, Action.SET_GROUP_ADD_REQUEST,
                Params.create()
                        .put("flag", flag)
                        .put("sub_type", subType)
                        .put("approve", approve)
                        .put("reason", reason));
    }

    // ==================================================================
    // 账号 / 系统
    // ==================================================================

    default LoginInfo getLoginInfo() {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_LOGIN_INFO, null),
                new TypeToken<LoginInfo>() {
                });
    }

    default String getCookies(String domain) {
        OneBotResponse response = ApiSupport.execute(this, Action.GET_COOKIES,
                Params.create().put("domain", domain == null ? "" : domain));
        return ApiSupport.stringField(response, "cookies");
    }

    default int getCsrfToken() {
        OneBotResponse response = ApiSupport.execute(this, Action.GET_CSRF_TOKEN, null);
        return ApiSupport.intField(response, "token", -1);
    }

    default Credentials getCredentials(String domain) {
        return ApiSupport.data(
                ApiSupport.execute(this, Action.GET_CREDENTIALS,
                        Params.create().put("domain", domain == null ? "" : domain)),
                new TypeToken<Credentials>() {
                });
    }

    /** @param outFormat {@code mp3} / {@code amr} / {@code wma} / {@code m4a} / {@code spx} / {@code ogg} / {@code wav} / {@code flac} */
    default String getRecord(String file, String outFormat) {
        OneBotResponse response = ApiSupport.execute(this, Action.GET_RECORD,
                Params.create().put("file", file).put("out_format", outFormat));
        return ApiSupport.stringField(response, "file");
    }

    default String getImage(String file) {
        OneBotResponse response = ApiSupport.execute(this, Action.GET_IMAGE,
                Params.create().put("file", file));
        return ApiSupport.stringField(response, "file");
    }

    default boolean canSendImage() {
        return ApiSupport.execute(this, Action.CAN_SEND_IMAGE, null)
                .getDataFieldAsBoolean("yes", true);
    }

    default boolean canSendRecord() {
        return ApiSupport.execute(this, Action.CAN_SEND_RECORD, null)
                .getDataFieldAsBoolean("yes", true);
    }

    default StatusInfo getStatus() {
        OneBotResponse response = ApiSupport.execute(this, Action.GET_STATUS, null);
        StatusInfo info = ApiSupport.data(response, new TypeToken<StatusInfo>() {
        });
        if (info != null) {
            info.setRaw(response.getDataAsObject());
        }
        return info;
    }

    default VersionInfo getVersionInfo() {
        OneBotResponse response = ApiSupport.execute(this, Action.GET_VERSION_INFO, null);
        VersionInfo info = ApiSupport.data(response, new TypeToken<VersionInfo>() {
        });
        if (info != null) {
            info.setRaw(response.getDataAsObject());
        }
        return info;
    }

    /** 重启 OneBot 实现，接口返回 {@code async}。 */
    default void setRestart(long delay) {
        ApiSupport.execute(this, Action.SET_RESTART,
                Params.create().put("delay", delay), CallOptions.async());
    }

    default void setRestart() {
        setRestart(0L);
    }

    default void cleanCache() {
        ApiSupport.execute(this, Action.CLEAN_CACHE, null);
    }

    // ==================================================================
    // 隐藏 API
    // ==================================================================

    /**
     * 对事件执行快速操作，等价于 HTTP POST 模式下在响应正文里返回快速操作。
     *
     * @param context   事件本身，传 {@code null} 时会话信息为空
     * @param operation 要执行的操作
     */
    default void handleQuickOperation(OneBotEvent context, QuickOperation operation) {
        JsonObject contextJson = context == null ? null : context.getRaw();
        JsonObject operationJson = operation == null ? null : operation.toJson();
        ApiSupport.execute(this, Action.HANDLE_QUICK_OPERATION,
                Params.create()
                        .put("context", contextJson == null ? new JsonObject() : contextJson)
                        .put("operation", operationJson == null ? new JsonObject() : operationJson));
    }
}
