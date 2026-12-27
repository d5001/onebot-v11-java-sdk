package cn.mcdcs.onebot.event;

/**
 * 常用过滤器的静态工厂。
 */
public final class Filters {

    private static final Filter ALL = new Filter() {
        @Override
        public boolean test(OneBotEvent event) {
            return true;
        }
    };

    private Filters() {
    }

    public static Filter all() {
        return ALL;
    }

    /** 只接受群消息，且来自指定群。 */
    public static Filter group(final long groupId) {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                return event instanceof GroupMessageEvent
                        && ((GroupMessageEvent) event).getGroupId() == groupId;
            }
        };
    }

    /** 只接受所有群消息。 */
    public static Filter groupMessage() {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                return event instanceof GroupMessageEvent;
            }
        };
    }

    /** 只接受所有私聊消息。 */
    public static Filter privateMessage() {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                return event instanceof PrivateMessageEvent;
            }
        };
    }

    /** 按发送者 QQ 号过滤（对消息事件、通知事件、请求事件都有效）。 */
    public static Filter sender(final long userId) {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                if (event instanceof MessageEvent) {
                    return ((MessageEvent) event).getUserId() == userId;
                }
                if (event instanceof RequestEvent) {
                    return ((RequestEvent) event).getUserId() == userId;
                }
                if (event instanceof FriendAddNoticeEvent) {
                    return ((FriendAddNoticeEvent) event).getUserId() == userId;
                }
                if (event instanceof NotifyNoticeEvent) {
                    return ((NotifyNoticeEvent) event).getUserId() == userId;
                }
                return false;
            }
        };
    }

    /** 纯文本以指定前缀开头（大小写敏感）。 */
    public static Filter textStartsWith(final String prefix) {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                if (!(event instanceof MessageEvent)) {
                    return false;
                }
                String text = ((MessageEvent) event).getPlainText();
                return text != null && text.startsWith(prefix);
            }
        };
    }

    /** 纯文本等于给定值。 */
    public static Filter textEquals(final String text) {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                if (!(event instanceof MessageEvent)) {
                    return false;
                }
                return text != null && text.equals(((MessageEvent) event).getPlainText());
            }
        };
    }

    /** 纯文本包含关键字。 */
    public static Filter textContains(final String keyword) {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                if (!(event instanceof MessageEvent)) {
                    return false;
                }
                String text = ((MessageEvent) event).getPlainText();
                return text != null && keyword != null && text.contains(keyword);
            }
        };
    }

    /** 消息里 @ 了指定 QQ 号，或 @ 了全体成员。 */
    public static Filter mentions(final long userId) {
        return new Filter() {
            @Override
            public boolean test(OneBotEvent event) {
                if (!(event instanceof MessageEvent)) {
                    return false;
                }
                cn.mcdcs.onebot.message.Message message = ((MessageEvent) event).getMessage();
                if (message == null) {
                    return false;
                }
                for (cn.mcdcs.onebot.message.MessageSegment segment : message) {
                    if (!segment.is(cn.mcdcs.onebot.message.SegmentType.AT)) {
                        continue;
                    }
                    String qq = segment.getString("qq");
                    if (String.valueOf(userId).equals(qq) || "all".equals(qq)) {
                        return true;
                    }
                }
                return false;
            }
        };
    }

    /** 只接受某个群里的某个人的消息。 */
    public static Filter groupSender(final long groupId, final long userId) {
        return group(groupId).and(sender(userId));
    }
}
