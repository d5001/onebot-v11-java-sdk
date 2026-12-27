package cn.mcdcs.onebot.core;

/**
 * OneBot v11 全部 action 名称常量（公开 API 与隐藏 API）。
 *
 * <p>全部取自协议文档 {@code api/public.md} 与 {@code api/hidden.md} 的标题。</p>
 */
public final class Action {

    // ---- 消息 ----
    public static final String SEND_PRIVATE_MSG = "send_private_msg";
    public static final String SEND_GROUP_MSG = "send_group_msg";
    public static final String SEND_MSG = "send_msg";
    public static final String DELETE_MSG = "delete_msg";
    public static final String GET_MSG = "get_msg";
    public static final String GET_FORWARD_MSG = "get_forward_msg";

    // ---- 好友 ----
    public static final String SEND_LIKE = "send_like";
    public static final String GET_STRANGER_INFO = "get_stranger_info";
    public static final String GET_FRIEND_LIST = "get_friend_list";

    // ---- 群 ----
    public static final String SET_GROUP_KICK = "set_group_kick";
    public static final String SET_GROUP_BAN = "set_group_ban";
    public static final String SET_GROUP_ANONYMOUS_BAN = "set_group_anonymous_ban";
    public static final String SET_GROUP_WHOLE_BAN = "set_group_whole_ban";
    public static final String SET_GROUP_ADMIN = "set_group_admin";
    public static final String SET_GROUP_ANONYMOUS = "set_group_anonymous";
    public static final String SET_GROUP_CARD = "set_group_card";
    public static final String SET_GROUP_NAME = "set_group_name";
    public static final String SET_GROUP_LEAVE = "set_group_leave";
    public static final String SET_GROUP_SPECIAL_TITLE = "set_group_special_title";
    public static final String GET_GROUP_INFO = "get_group_info";
    public static final String GET_GROUP_LIST = "get_group_list";
    public static final String GET_GROUP_MEMBER_INFO = "get_group_member_info";
    public static final String GET_GROUP_MEMBER_LIST = "get_group_member_list";
    public static final String GET_GROUP_HONOR_INFO = "get_group_honor_info";

    // ---- 请求 ----
    public static final String SET_FRIEND_ADD_REQUEST = "set_friend_add_request";
    public static final String SET_GROUP_ADD_REQUEST = "set_group_add_request";

    // ---- 账号 / 系统 ----
    public static final String GET_LOGIN_INFO = "get_login_info";
    public static final String GET_COOKIES = "get_cookies";
    public static final String GET_CSRF_TOKEN = "get_csrf_token";
    public static final String GET_CREDENTIALS = "get_credentials";
    public static final String GET_RECORD = "get_record";
    public static final String GET_IMAGE = "get_image";
    public static final String CAN_SEND_IMAGE = "can_send_image";
    public static final String CAN_SEND_RECORD = "can_send_record";
    public static final String GET_STATUS = "get_status";
    public static final String GET_VERSION_INFO = "get_version_info";
    public static final String SET_RESTART = "set_restart";
    public static final String CLEAN_CACHE = "clean_cache";

    // ---- 隐藏 API ----
    public static final String HANDLE_QUICK_OPERATION = ".handle_quick_operation";

    private Action() {
    }
}
