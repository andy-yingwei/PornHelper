package com.example.pornhelper.portrait;

import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * 描述：写真信息-精简版（列表项）
 */
public class PortraitLite implements Parcelable {

    // ==================== 字段定义 ====================

    /** 写真ID */
    private String portraitId;

    /** 写真标题 */
    private String title;

    /** 写真封面 */
    private String cover;

    /** 写真机构 */
    private String studio;

    /** 拍摄日期 */
    private String date;

    /** 拍摄数量 */
    private String number;

    /** 评分 */
    private String rating;

    /** 观看量 */
    private String views;

    /** 收藏状态 */
    private boolean favorite;

    /** 详情页地址 */
    private String url;

    // ==================== 构造方法 ====================

    /** 无参构造 */
    public PortraitLite() {
    }

    /** 全参构造（字段顺序与声明顺序一致） */
    public PortraitLite(String portraitId, String title, String cover, String studio,
                        String date, String number, String rating, String views,
                        boolean favorite, String url) {
        this.portraitId = portraitId;
        this.title = title;
        this.cover = cover;
        this.studio = studio;
        this.date = date;
        this.number = number;
        this.rating = rating;
        this.views = views;
        this.favorite = favorite;
        this.url = url;
    }

    // ==================== Parcelable 实现 ====================

    /** 从 Parcel 中读取数据（顺序必须与字段声明一致） */
    protected PortraitLite(Parcel in) {
        portraitId = in.readString();
        title = in.readString();
        cover = in.readString();
        studio = in.readString();
        date = in.readString();
        number = in.readString();
        rating = in.readString();
        views = in.readString();
        favorite = in.readByte() != 0;
        url = in.readString();
    }

    /** CREATOR：用于从 Parcel 创建对象 */
    public static final Creator<PortraitLite> CREATOR = new Creator<PortraitLite>() {
        @Override
        public PortraitLite createFromParcel(Parcel in) {
            return new PortraitLite(in);
        }

        @Override
        public PortraitLite[] newArray(int size) {
            return new PortraitLite[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    /** 将对象写入 Parcel（顺序必须与字段声明一致） */
    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(portraitId);
        dest.writeString(title);
        dest.writeString(cover);
        dest.writeString(studio);
        dest.writeString(date);
        dest.writeString(number);
        dest.writeString(rating);
        dest.writeString(views);
        dest.writeByte((byte) (favorite ? 1 : 0));
        dest.writeString(url);
    }

    // ==================== Getter / Setter ====================

    public String getPortraitId() {
        return portraitId;
    }

    public void setPortraitId(String portraitId) {
        this.portraitId = portraitId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCover() {
        return cover;
    }

    public void setCover(String cover) {
        this.cover = cover;
    }

    public String getStudio() {
        return studio;
    }

    public void setStudio(String studio) {
        this.studio = studio;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public String getRating() {
        return rating;
    }

    public void setRating(String rating) {
        this.rating = rating;
    }

    public String getViews() {
        return views;
    }

    public void setViews(String views) {
        this.views = views;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    // ==================== 日志 / 调试方法 ====================

    /**
     * 返回当前类对象的字段信息字符串
     */
    public String toLogString() {
        return "PortraitLite{portraitId='" + portraitId
                + "', title='" + title
                + "', cover='" + cover
                + "', studio='" + studio
                + "', date='" + date
                + "', number='" + number
                + "', rating='" + rating
                + "', views='" + views
                + "', favorite=" + favorite
                + ", url='" + url + "'}";
    }

    // ==================== equals / hashCode ====================

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PortraitLite that)) return false;
        return favorite == that.favorite
                && Objects.equals(portraitId, that.portraitId)
                && Objects.equals(title, that.title)
                && Objects.equals(cover, that.cover)
                && Objects.equals(studio, that.studio)
                && Objects.equals(date, that.date)
                && Objects.equals(number, that.number)
                && Objects.equals(rating, that.rating)
                && Objects.equals(views, that.views)
                && Objects.equals(url, that.url);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                portraitId,
                title,
                cover,
                studio,
                date,
                number,
                rating,
                views,
                favorite,
                url
        );
    }

    // ==================== DiffUtil 辅助方法 ====================

    public boolean isContentSame(@NonNull PortraitLite other) {
        return Objects.equals(portraitId, other.portraitId)
                && Objects.equals(title, other.title)
                && Objects.equals(cover, other.cover)
                && Objects.equals(studio, other.studio)
                && Objects.equals(date, other.date)
                && Objects.equals(number, other.number)
                && Objects.equals(rating, other.rating)
                && Objects.equals(views, other.views)
                && favorite == other.favorite
                && Objects.equals(url, other.url);
    }
}
