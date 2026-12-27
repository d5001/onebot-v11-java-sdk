package cn.mcdcs.onebot.message;

/**
 * OneBot v11 全部消息段类型常量。
 *
 * <p>对应协议文档 {@code message/segment.md}。</p>
 */
public final class SegmentType {

    public static final String TEXT = "text";
    public static final String FACE = "face";
    public static final String IMAGE = "image";
    public static final String RECORD = "record";
    public static final String VIDEO = "video";
    public static final String AT = "at";
    public static final String RPS = "rps";
    public static final String DICE = "dice";
    public static final String SHAKE = "shake";
    public static final String POKE = "poke";
    public static final String ANONYMOUS = "anonymous";
    public static final String SHARE = "share";
    public static final String CONTACT = "contact";
    public static final String LOCATION = "location";
    public static final String MUSIC = "music";
    public static final String REPLY = "reply";
    public static final String FORWARD = "forward";
    public static final String NODE = "node";
    public static final String XML = "xml";
    public static final String JSON = "json";

    private SegmentType() {
    }
}
