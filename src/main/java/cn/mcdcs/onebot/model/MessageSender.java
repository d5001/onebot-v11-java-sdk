package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * 消息发送者信息。
 *
 * <p>协议明确说明：这些字段是「尽最大努力提供」的，不保证存在，也不保证缓存未过期。
 * 因此全部使用包装类型，缺失时为 {@code null}。</p>
 */
public final class MessageSender {

    @SerializedName("user_id")
    private Long userId;

    @SerializedName("nickname")
    private String nickname;

    @SerializedName("card")
    private String card;

    @SerializedName("sex")
    private String sex;

    @SerializedName("age")
    private Integer age;

    @SerializedName("area")
    private String area;

    @SerializedName("level")
    private String level;

    @SerializedName("role")
    private String role;

    @SerializedName("title")
    private String title;

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    public String getCard() {
        return card;
    }

    /** 优先返回群名片，没有名片时返回昵称。 */
    public String getDisplayName() {
        return card != null && !card.isEmpty() ? card : nickname;
    }

    public String getSex() {
        return sex;
    }

    public Integer getAge() {
        return age;
    }

    public String getArea() {
        return area;
    }

    public String getLevel() {
        return level;
    }

    /** {@code owner} / {@code admin} / {@code member}。 */
    public String getRole() {
        return role;
    }

    public String getTitle() {
        return title;
    }

    public boolean isOwner() {
        return "owner".equals(role);
    }

    public boolean isAdmin() {
        return "admin".equals(role) || isOwner();
    }

    @Override
    public String toString() {
        return "MessageSender{userId=" + userId + ", nickname=" + nickname + ", role=" + role + '}';
    }
}
