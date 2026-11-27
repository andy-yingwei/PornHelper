package com.example.pornhelper.playSource;

import android.os.Parcel;
import android.os.Parcelable;

import java.util.Objects;

/**
 * 描述：PlaySource 播放信息
 */
public class PlaySource implements Parcelable {

    /** 播放源类型 */
    public enum Type {
        /** 清晰度（480P / 720P / 1080P / 4K） */
        RESOLUTION,
        /** 剧集（第一集 / 第二集 / 第三集） */
        EPISODE
    }

    /** 播放源ID */
    private String playSourceId;

    /** 播放源类型 */
    private Type type;

    /** 视频清晰度或集数（如：480P / 720P / 1080P / 4K 或 第一集 / 第二集） */
    private String label;

    /** 视频时长（单位：秒） */
    private String duration;

    /** 线路是否被选中 */
    private boolean selected;

    /** 线路地址 */
    private String url;

    // ==================== 构造方法 ====================

    /** 无参构造 */
    public PlaySource() {}

    /** 有参构造（字段顺序与声明顺序一致） */
    public PlaySource(String playSourceId, Type type, String label, String duration, boolean selected, String url) {
        this.playSourceId = playSourceId;
        this.type = type;
        this.label = label;
        this.duration = duration;
        this.selected = selected;
        this.url = url;
    }

    // ==================== Parcelable 实现 ====================

    /** 从 Parcel 中读取数据（顺序必须与字段声明一致） */
    protected PlaySource(Parcel in) {
        playSourceId = in.readString();
        String typeName = in.readString();
        type = typeName != null ? Type.valueOf(typeName) : null;
        label = in.readString();
        duration = in.readString();
        selected = in.readByte() != 0; // boolean -> byte
        url = in.readString();
    }

    /** CREATOR：用于从 Parcel 创建对象 */
    public static final Creator<PlaySource> CREATOR = new Creator<PlaySource>() {
        @Override
        public PlaySource createFromParcel(Parcel in) {
            return new PlaySource(in);
        }

        @Override
        public PlaySource[] newArray(int size) {
            return new PlaySource[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    /** 将对象写入 Parcel（顺序必须与字段声明一致） */
    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(playSourceId);
        dest.writeString(type != null ? type.name() : null);
        dest.writeString(label);
        dest.writeString(duration);
        dest.writeByte((byte) (selected ? 1 : 0)); // boolean -> byte
        dest.writeString(url);
    }

    // ==================== Getter / Setter ====================

    public String getPlaySourceId() {
        return playSourceId;
    }

    public void setPlaySourceId(String playSourceId) {
        this.playSourceId = playSourceId;
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    // ==================== 日志 / 对比方法 ====================

    public String toLogString() {
        return "PlaySource{playSourceId='" + playSourceId
                + "', type=" + type
                + ", label='" + label
                + "', duration='" + duration
                + "', selected=" + selected
                + ", url='" + url + "'}";
    }

    /**
     * 判断内容是否相同
     */
    public boolean isContentSame(PlaySource other) {
        if (other == null) return false;
        return Objects.equals(playSourceId, other.playSourceId)
                && type == other.type
                && Objects.equals(label, other.label)
                && Objects.equals(duration, other.duration)
                && selected == other.selected
                && Objects.equals(url, other.url);
    }

    // ==================== equals / hashCode / toString ====================

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PlaySource that = (PlaySource) o;
        return selected == that.selected
                && Objects.equals(playSourceId, that.playSourceId)
                && type == that.type
                && Objects.equals(label, that.label)
                && Objects.equals(duration, that.duration)
                && Objects.equals(url, that.url);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playSourceId, type, label, duration, selected, url);
    }

}
