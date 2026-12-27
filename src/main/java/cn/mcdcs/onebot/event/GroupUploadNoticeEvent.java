package cn.mcdcs.onebot.event;

import cn.mcdcs.onebot.model.FileInfo;

/**
 * 群文件上传，{@code notice_type = group_upload}。
 */
public final class GroupUploadNoticeEvent extends NoticeEvent {

    private long groupId;
    private long userId;
    private FileInfo file;

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public FileInfo getFile() {
        return file;
    }

    public void setFile(FileInfo file) {
        this.file = file;
    }
}
