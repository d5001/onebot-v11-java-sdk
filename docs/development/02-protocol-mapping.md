# 协议映射表

本文把 OneBot v11 协议文档的每一节，对应到本库的具体类 / 方法 / 常量。

## 通信方式 → 实现类

| 协议章节 | 实现类 | 说明 |
| --- | --- | --- |
| `communication/http.md` | `HttpApiClient` | OneBot 作服务端，本库 POST `/{action}` |
| `communication/http-post.md` | `HttpPostServer` | 本库作服务端收事件，返回快速操作 |
| `communication/ws.md` | `WsApiClient` | 本库连 `/api`、`/event` 或 `/` |
| `communication/ws-reverse.md` | `WsReverseServer` + `ReverseApiConnection` | 本库作服务端，OneBot 连进来 |
| `communication/authorization.md` | 各实现的 `accessToken` 参数 | `Authorization: Bearer <token>` |
| `communication/http-post.md#签名` | `SignatureVerifier` | `X-Signature: sha1=<hmac>` |

## API → 方法

### 消息

| action | 方法 | 返回 |
| --- | --- | --- |
| `send_private_msg` | `sendPrivateMsg(userId, message[, autoEscape])` | `long` messageId |
| `send_group_msg` | `sendGroupMsg(groupId, message[, autoEscape])` | `long` |
| `send_msg` | `sendMsg(messageType, userId, groupId, message, autoEscape)` | `long` |
| `delete_msg` | `deleteMsg(messageId)` | `void` |
| `get_msg` | `getMsg(messageId)` | `MessageDetail` |
| `get_forward_msg` | `getForwardMsg(id)` | `Message` |

### 好友

| action | 方法 | 返回 |
| --- | --- | --- |
| `send_like` | `sendLike(userId[, times])` | `void` |
| `get_stranger_info` | `getStrangerInfo(userId, noCache)` | `StrangerInfo` |
| `get_friend_list` | `getFriendList()` | `List<FriendInfo>` |

### 群

| action | 方法 | 返回 |
| --- | --- | --- |
| `set_group_kick` | `setGroupKick(groupId, userId[, rejectAddRequest])` | `void` |
| `set_group_ban` | `setGroupBan(groupId, userId[, duration])` | `void` |
| `set_group_anonymous_ban` | `setGroupAnonymousBan(groupId, Anonymous \| flag, duration)` | `void` |
| `set_group_whole_ban` | `setGroupWholeBan(groupId, enable)` | `void` |
| `set_group_admin` | `setGroupAdmin(groupId, userId, enable)` | `void` |
| `set_group_anonymous` | `setGroupAnonymous(groupId, enable)` | `void` |
| `set_group_card` | `setGroupCard(groupId, userId, card)` | `void` |
| `set_group_name` | `setGroupName(groupId, groupName)` | `void` |
| `set_group_leave` | `setGroupLeave(groupId[, isDismiss])` | `void` |
| `set_group_special_title` | `setGroupSpecialTitle(groupId, userId, title, duration)` | `void` |
| `get_group_info` | `getGroupInfo(groupId[, noCache])` | `GroupInfo` |
| `get_group_list` | `getGroupList()` | `List<GroupInfo>` |
| `get_group_member_info` | `getGroupMemberInfo(groupId, userId[, noCache])` | `GroupMemberInfo` |
| `get_group_member_list` | `getGroupMemberList(groupId)` | `List<GroupMemberInfo>` |
| `get_group_honor_info` | `getGroupHonorInfo(groupId[, type])` | `GroupHonorInfo` |

### 请求

| action | 方法 |
| --- | --- |
| `set_friend_add_request` | `setFriendAddRequest(flag, approve, remark)` |
| `set_group_add_request` | `setGroupAddRequest(flag, subType, approve, reason)` |

### 账号 / 系统

| action | 方法 | 返回 |
| --- | --- | --- |
| `get_login_info` | `getLoginInfo()` | `LoginInfo` |
| `get_cookies` | `getCookies(domain)` | `String` |
| `get_csrf_token` | `getCsrfToken()` | `int` |
| `get_credentials` | `getCredentials(domain)` | `Credentials` |
| `get_record` | `getRecord(file, outFormat)` | `String` 路径 |
| `get_image` | `getImage(file)` | `String` 路径 |
| `can_send_image` | `canSendImage()` | `boolean` |
| `can_send_record` | `canSendRecord()` | `boolean` |
| `get_status` | `getStatus()` | `StatusInfo` |
| `get_version_info` | `getVersionInfo()` | `VersionInfo` |
| `set_restart` | `setRestart([delay])` | `void`（异步） |
| `clean_cache` | `cleanCache()` | `void` |

### 隐藏 API

| action | 方法 |
| --- | --- |
| `.handle_quick_operation` | `handleQuickOperation(event, operation)` |

### 通用调用

未封装的自定义 action 一律走底层方法：

```java
api.call("my_action", params, CallOptions.DEFAULT);            // 带 options
api.call("my_action", params);                                  // 默认 options
api.callAsync("my_action", params);                             // 追加 _async
api.callRateLimited("my_action", params);                       // 追加 _rate_limited
```

## 消息段 → 工厂方法

| `type` | 工厂方法 | 关键参数 |
| --- | --- | --- |
| `text` | `MessageSegment.text(String)` | `text` |
| `face` | `face(int)` | `id` |
| `image` | `image(String)` / `imageFlash` / `imageByUrl` | `file` `type` `cache` `proxy` `timeout` |
| `record` | `record(String)` | `file` `magic` |
| `video` | `video(String)` | `file` |
| `at` | `at(long)` / `atAll()` | `qq`（`all` 表示全体） |
| `rps` | `rps()` | 无 |
| `dice` | `dice()` | 无 |
| `shake` | `shake()` | 无 |
| `poke` | `poke(String, String)` | `type` `id` |
| `anonymous` | `anonymous()` / `anonymous(boolean)` | `ignore` |
| `share` | `share(url, title, content, image)` | `url` `title` `content` `image` |
| `contact` | `contactFriend(long)` / `contactGroup(long)` | `type` `id` |
| `location` | `location(lat, lon, title, content)` | `lat` `lon` `title` `content` |
| `music` | `music(type, id)` / `customMusic(url, audio, title)` | `type` `id` `url` `audio` |
| `reply` | `reply(long)` | `id` |
| `forward` | `forward(String)` | `id` |
| `node` | `node(userId, nickname, Message)` / `nodeCq(...)` / `nodeById(...)` | `user_id` `nickname` `content` |
| `xml` | `xml(String)` | `data` |
| `json` | `json(String)` | `data` |

类型常量集中在 `SegmentType`，避免手写字符串。

## 事件 → 类

| `post_type` | 二级类型 | 类 |
| --- | --- | --- |
| `message` | `private` | `PrivateMessageEvent` |
| `message` | `group` | `GroupMessageEvent` |
| `notice` | `group_upload` | `GroupUploadNoticeEvent` |
| `notice` | `group_admin` | `GroupAdminNoticeEvent` |
| `notice` | `group_decrease` | `GroupDecreaseNoticeEvent` |
| `notice` | `group_increase` | `GroupIncreaseNoticeEvent` |
| `notice` | `group_ban` | `GroupBanNoticeEvent` |
| `notice` | `friend_add` | `FriendAddNoticeEvent` |
| `notice` | `group_recall` | `GroupRecallNoticeEvent` |
| `notice` | `friend_recall` | `FriendRecallNoticeEvent` |
| `notice` | `notify` + `poke` | `PokeNoticeEvent` |
| `notice` | `notify` + `lucky_king` | `LuckyKingNoticeEvent` |
| `notice` | `notify` + `honor` | `HonorNoticeEvent` |
| `request` | `friend` | `FriendRequestEvent` |
| `request` | `group` | `GroupRequestEvent` |
| `meta_event` | `lifecycle` | `LifecycleMetaEvent` |
| `meta_event` | `heartbeat` | `HeartbeatMetaEvent` |
| 其它 | — | `UnknownEvent` |

## 事件字段 → getter

### 公共（`OneBotEvent`）

| 字段 | getter |
| --- | --- |
| `time` | `getTime()` |
| `self_id` | `getSelfId()` |
| `post_type` | `getPostType()` |
| 原始 JSON | `getRaw()` |
| — | `getApi()` / `setApi(...)` |
| — | `getEventType()` |

### 消息事件（`MessageEvent`）

| 字段 | getter |
| --- | --- |
| `message_type` | `getMessageType()` |
| `sub_type` | `getSubType()` |
| `message_id` | `getMessageId()` |
| `user_id` | `getUserId()` |
| `message` | `getMessage()`（统一为 `Message`） |
| `raw_message` | `getRawMessage()` |
| `font` | `getFont()` |
| `sender` | `getSender()` |
| — | `getPlainText()` / `reply(...)` / `recall()` |

### 群消息事件（`GroupMessageEvent`）

| 字段 | getter |
| --- | --- |
| `group_id` | `getGroupId()` |
| `anonymous` | `getAnonymous()` / `isAnonymous()` |
| — | `replyAt(...)` / `mute(long)` / `unmute()` / `kick()` |

### 通知事件

| 事件 | getter |
| --- | --- |
| `GroupUploadNoticeEvent` | `getGroupId()` `getUserId()` `getFile()` |
| `GroupAdminNoticeEvent` | `getSubType()` `isSet()` `isUnset()` `getUserId()` |
| `GroupDecreaseNoticeEvent` | `getSubType()` `isLeave()` `isKick()` `isKickMe()` `getOperatorId()` |
| `GroupIncreaseNoticeEvent` | `getSubType()` `isApprove()` `isInvite()` `welcome(String)` |
| `GroupBanNoticeEvent` | `isBan()` `isLiftBan()` `getDuration()` |
| `FriendAddNoticeEvent` | `getUserId()` |
| `GroupRecallNoticeEvent` | `getOperatorId()` `getMessageId()` |
| `FriendRecallNoticeEvent` | `getUserId()` `getMessageId()` |
| `PokeNoticeEvent` | `getTargetId()` `pokeBack()` |
| `LuckyKingNoticeEvent` | `getLuckyKingId()` |
| `HonorNoticeEvent` | `getHonorType()` |

### 请求事件

| 事件 | getter / 动作 |
| --- | --- |
| `FriendRequestEvent` | `getUserId()` `getComment()` `getFlag()` `approve([remark])` `reject()` |
| `GroupRequestEvent` | `getSubType()` `isInvite()` `getGroupId()` `approve()` `reject(reason)` |

### 元事件

| 事件 | getter |
| --- | --- |
| `LifecycleMetaEvent` | `getSubType()` `isEnable()` `isDisable()` `isConnect()` |
| `HeartbeatMetaEvent` | `getStatus()` `getInterval()` |

## 响应字段 → 模型

| API | 类 | 字段 |
| --- | --- | --- |
| `get_login_info` | `LoginInfo` | `userId` `nickname` |
| `get_stranger_info` | `StrangerInfo` | `userId` `nickname` `sex` `age` |
| `get_friend_list` | `FriendInfo` | `userId` `nickname` `remark` |
| `get_group_info` / `get_group_list` | `GroupInfo` | `groupId` `groupName` `memberCount` `maxMemberCount` |
| `get_group_member_info` / `_list` | `GroupMemberInfo` | 14 个字段，见类注释 |
| `get_group_honor_info` | `GroupHonorInfo` | `currentTalkative` + 5 个荣誉列表 |
| `get_credentials` | `Credentials` | `cookies` `csrfToken` |
| `get_status` | `StatusInfo` | `online` `good` `raw` |
| `get_version_info` | `VersionInfo` | `appName` `appVersion` `protocolVersion` `raw` |
| `get_msg` | `MessageDetail` | `time` `messageType` `messageId` `realId` `sender` `message` |
| 事件 `sender` | `MessageSender` | `userId` `nickname` `card` `sex` `age` `area` `level` `role` `title` |
| 事件 `anonymous` | `Anonymous` | `id` `name` `flag` |
| 事件 `file` | `FileInfo` | `id` `name` `size` `busid` |

## 返回码

| 常量 | 值 | 含义 |
| --- | --- | --- |
| `RetCode.SUCCESS` | 0 | 成功 |
| `RetCode.ASYNC` | 1 | 异步已提交 |
| `RetCode.BAD_REQUEST` | 1400 | 对应 HTTP 400 |
| `RetCode.UNAUTHORIZED` | 1401 | 对应 HTTP 401 |
| `RetCode.FORBIDDEN` | 1403 | 对应 HTTP 403 |
| `RetCode.NOT_FOUND` | 1404 | 对应 HTTP 404 |

其余返回码由实现自定义，`RetCode.describe(int)` 会返回「实现自定义返回码」并保留原值，不做臆测。

## 状态值

| 字段 | 取值 |
| --- | --- |
| `status` | `Status.OK` / `ASYNC` / `FAILED` / `UNKNOWN` |
| `post_type` | `PostType.MESSAGE` / `NOTICE` / `REQUEST` / `META_EVENT` |
| `role`（群成员） | `owner` / `admin` / `member` |
| `sex` | `male` / `female` / `unknown` |
