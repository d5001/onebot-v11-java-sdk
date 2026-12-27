package cn.mcdcs.onebot.message;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 字符串格式（CQ 码）与消息段数组的双向转换。
 *
 * <p>转义规则严格按协议 {@code message/string.md}：</p>
 * <ul>
 *   <li>纯文本：{@code &} → {@code &amp;}、{@code [} → {@code &#91;}、{@code ]} → {@code &#93;}</li>
 *   <li>CQ 参数值：在上面基础上再加 {@code ,} → {@code &#44;}</li>
 * </ul>
 *
 * <p>解析时对常见的不规范实现做了容错：参数值里出现未转义的逗号时，
 * 会把它拼回上一个参数，而不是产生一个无主键的碎片。</p>
 */
public final class CQCode {

    private static final String PREFIX = "[CQ:";
    private static final char SUFFIX = ']';

    private CQCode() {
    }

    // ------------------------------------------------------------------
    // 转义
    // ------------------------------------------------------------------

    public static String escape(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.replace("&", "&amp;")
                .replace("[", "&#91;")
                .replace("]", "&#93;");
    }

    public static String unescape(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        // 顺序很关键：先解 &#44; / &#91; / &#93;，最后才解 &amp;，
        // 否则 "&amp;#91;" 会被错误地还原成 "["。
        return text.replace("&#44;", ",")
                .replace("&#91;", "[")
                .replace("&#93;", "]")
                .replace("&amp;", "&");
    }

    public static String escapeParam(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return escape(value).replace(",", "&#44;");
    }

    public static String unescapeParam(String value) {
        return unescape(value);
    }

    // ------------------------------------------------------------------
    // 解析
    // ------------------------------------------------------------------

    /**
     * 解析字符串格式消息为消息段数组。
     */
    public static Message parse(String input) {
        Message message = new Message();
        if (input == null || input.isEmpty()) {
            return message;
        }

        int index = 0;
        int length = input.length();
        StringBuilder text = new StringBuilder();

        while (index < length) {
            int start = input.indexOf(PREFIX, index);
            if (start < 0) {
                text.append(input, index, length);
                break;
            }
            int end = input.indexOf(SUFFIX, start + PREFIX.length());
            if (end < 0) {
                // 未闭合，整体当纯文本
                text.append(input, index, length);
                break;
            }

            String body = input.substring(start + PREFIX.length(), end);
            if (body.trim().isEmpty()) {
                // "[CQ:]" 这种空功能名，当纯文本
                text.append(input, index, end + 1);
                index = end + 1;
                continue;
            }

            if (start > index) {
                text.append(input, index, start);
            }
            if (text.length() > 0) {
                message.add(MessageSegment.text(unescape(text.toString())));
                text.setLength(0);
            }

            message.add(parseSegment(body));
            index = end + 1;
        }

        if (text.length() > 0) {
            message.add(MessageSegment.text(unescape(text.toString())));
        }
        return message;
    }

    private static MessageSegment parseSegment(String body) {
        int comma = body.indexOf(',');
        String type;
        String params;
        if (comma < 0) {
            type = body.trim();
            params = "";
        } else {
            type = body.substring(0, comma).trim();
            params = body.substring(comma + 1);
        }

        if (type.isEmpty()) {
            return MessageSegment.text(unescape(PREFIX + body + SUFFIX));
        }

        JsonObject data = new JsonObject();
        if (!params.isEmpty()) {
            Map<String, StringBuilder> values = new LinkedHashMap<String, StringBuilder>();
            String currentKey = null;
            for (String part : params.split(",", -1)) {
                int eq = part.indexOf('=');
                if (eq < 0) {
                    if (currentKey != null) {
                        // 容错：未转义的逗号，并回上一个参数值
                        values.get(currentKey).append(',').append(part);
                    }
                    continue;
                }
                currentKey = part.substring(0, eq).trim();
                if (currentKey.isEmpty()) {
                    currentKey = null;
                    continue;
                }
                values.put(currentKey, new StringBuilder(part.substring(eq + 1)));
            }
            for (Map.Entry<String, StringBuilder> entry : values.entrySet()) {
                data.addProperty(entry.getKey(), unescapeParam(entry.getValue().toString()));
            }
        }

        return new MessageSegment(type, data);
    }

    // ------------------------------------------------------------------
    // 序列化
    // ------------------------------------------------------------------

    public static String toCQCode(Message message) {
        if (message == null || message.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (MessageSegment segment : message) {
            builder.append(toCQCode(segment));
        }
        return builder.toString();
    }

    public static String toCQCode(MessageSegment segment) {
        if (segment == null) {
            return "";
        }
        if (segment.is(SegmentType.TEXT)) {
            String text = segment.getString("text");
            return escape(text == null ? "" : text);
        }
        return toCQCode(segment.getType(), segment.getData());
    }

    /**
     * 把任意 {@code type + data} 编码成 CQ 码，供自定义消息段复用。
     */
    public static String toCQCode(String type, JsonObject data) {
        StringBuilder builder = new StringBuilder(PREFIX).append(type);
        if (data != null) {
            for (Map.Entry<String, JsonElement> entry : data.entrySet()) {
                String value = stringify(entry.getValue());
                if (value == null) {
                    continue;
                }
                builder.append(',').append(entry.getKey()).append('=').append(escapeParam(value));
            }
        }
        builder.append(SUFFIX);
        return builder.toString();
    }

    private static String stringify(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonPrimitive()) {
            return element.getAsString();
        }
        if (element.isJsonArray()) {
            // 合并转发自定义节点的 content：先还原成 CQ 码，再整体转义
            Message inner = MessageJson.fromJsonArray(element.getAsJsonArray());
            return toCQCode(inner);
        }
        return element.toString();
    }
}
