package cn.mcdcs.onebot.model;

import com.google.gson.annotations.SerializedName;

/**
 * 群文件信息。
 */
public final class FileInfo {

    @SerializedName("id")
    private String id;

    @SerializedName("name")
    private String name;

    @SerializedName("size")
    private Long size;

    @SerializedName("busid")
    private Long busid;

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Long getSize() {
        return size;
    }

    public Long getBusid() {
        return busid;
    }

    @Override
    public String toString() {
        return "FileInfo{id=" + id + ", name=" + name + ", size=" + size + '}';
    }
}
