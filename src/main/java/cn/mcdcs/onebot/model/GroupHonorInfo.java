package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * {@code get_group_honor_info} 的响应数据。
 *
 * <p>注意：不同 OneBot 实现返回的荣誉列表字段可能不全，缺失时对应 getter 返回空列表。</p>
 */
public final class GroupHonorInfo {

    @SerializedName("group_id")
    private Long groupId;

    @SerializedName("current_talkative")
    private Honor currentTalkative;

    @SerializedName("talkative_list")
    private List<Honor> talkativeList;

    @SerializedName("performer_list")
    private List<Honor> performerList;

    @SerializedName("legend_list")
    private List<Honor> legendList;

    @SerializedName("strong_newbie_list")
    private List<Honor> strongNewbieList;

    @SerializedName("emotion_list")
    private List<Honor> emotionList;

    public Long getGroupId() {
        return groupId;
    }

    /** 当前龙王，可能为 {@code null}。 */
    public Honor getCurrentTalkative() {
        return currentTalkative;
    }

    public List<Honor> getTalkativeList() {
        return orEmpty(talkativeList);
    }

    public List<Honor> getPerformerList() {
        return orEmpty(performerList);
    }

    public List<Honor> getLegendList() {
        return orEmpty(legendList);
    }

    public List<Honor> getStrongNewbieList() {
        return orEmpty(strongNewbieList);
    }

    public List<Honor> getEmotionList() {
        return orEmpty(emotionList);
    }

    private static List<Honor> orEmpty(List<Honor> list) {
        return list == null ? Collections.<Honor>emptyList() : list;
    }

    /** 单条荣誉记录。 */
    public static final class Honor {

        @SerializedName("user_id")
        private Long userId;

        @SerializedName("nickname")
        private String nickname;

        @SerializedName("avatar")
        private String avatar;

        @SerializedName("description")
        private String description;

        @SerializedName("day_count")
        private Integer dayCount;

        public Long getUserId() {
            return userId;
        }

        public String getNickname() {
            return nickname;
        }

        public String getAvatar() {
            return avatar;
        }

        public String getDescription() {
            return description;
        }

        public Integer getDayCount() {
            return dayCount;
        }

        @Override
        public String toString() {
            return "Honor{userId=" + userId + ", nickname=" + nickname + '}';
        }
    }

    @Override
    public String toString() {
        return "GroupHonorInfo{groupId=" + groupId + '}';
    }
}
