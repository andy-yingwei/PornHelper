package com.example.pornhelper.comic;

import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 描述：漫画信息-精简版（列表项）
 */
public class ComicLite implements Parcelable {

    // ==================== 字段定义 ====================

    /** 漫画ID */
    private String comicId;

    /** 漫画名称 */
    private String title;

    /** 封面 */
    private String cover;

    /** 作者 */
    private String author;

    /** 连载状态：连载中 / 已完结 / 暂停 */
    private String status;

    /** 章节总数 */
    private String chapterCount;

    /** 最新章节名称（如 "第128话"） */
    private String latestChapter;

    /** 题材标签（完整列表，列表页不显示，仅随对象传递） */
    private List<String> tags = new ArrayList<>();

    /** 更新日期 */
    private String updateDate;

    /** 评分 */
    private String rating;

    /** 人气 / 阅读量 */
    private String views;

    /** 收藏状态 */
    private boolean favorite;

    /** 详情页地址 */
    private String url;

    // ==================== 构造方法 ====================

    /** 无参构造 */
    public ComicLite() {
    }

    /** 全参构造（字段顺序与声明顺序一致） */
    public ComicLite(String comicId, String title, String cover, String author,
                     String status, String chapterCount, String latestChapter,
                     List<String> tags, String updateDate, String rating, String views,
                     boolean favorite, String url) {
        this.comicId = comicId;
        this.title = title;
        this.cover = cover;
        this.author = author;
        this.status = status;
        this.chapterCount = chapterCount;
        this.latestChapter = latestChapter;
        this.tags = tags == null ? new ArrayList<>() : new ArrayList<>(tags);
        this.updateDate = updateDate;
        this.rating = rating;
        this.views = views;
        this.favorite = favorite;
        this.url = url;
    }

    // ==================== Parcelable 实现 ====================

    /** 从 Parcel 中读取数据（顺序必须与字段声明一致） */
    protected ComicLite(Parcel in) {
        comicId = in.readString();
        title = in.readString();
        cover = in.readString();
        author = in.readString();
        status = in.readString();
        chapterCount = in.readString();
        latestChapter = in.readString();
        tags = in.createStringArrayList();
        if (tags == null) tags = new ArrayList<>();
        updateDate = in.readString();
        rating = in.readString();
        views = in.readString();
        favorite = in.readByte() != 0;
        url = in.readString();
    }

    /** CREATOR：用于从 Parcel 创建对象 */
    public static final Creator<ComicLite> CREATOR = new Creator<ComicLite>() {
        @Override
        public ComicLite createFromParcel(Parcel in) {
            return new ComicLite(in);
        }

        @Override
        public ComicLite[] newArray(int size) {
            return new ComicLite[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    /** 将对象写入 Parcel（顺序必须与字段声明一致） */
    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(comicId);
        dest.writeString(title);
        dest.writeString(cover);
        dest.writeString(author);
        dest.writeString(status);
        dest.writeString(chapterCount);
        dest.writeString(latestChapter);
        dest.writeStringList(tags);
        dest.writeString(updateDate);
        dest.writeString(rating);
        dest.writeString(views);
        dest.writeByte((byte) (favorite ? 1 : 0));
        dest.writeString(url);
    }

    // ==================== Getter / Setter ====================

    public String getComicId() {
        return comicId;
    }

    public void setComicId(String comicId) {
        this.comicId = comicId;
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

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getChapterCount() {
        return chapterCount;
    }

    public void setChapterCount(String chapterCount) {
        this.chapterCount = chapterCount;
    }

    public String getLatestChapter() {
        return latestChapter;
    }

    public void setLatestChapter(String latestChapter) {
        this.latestChapter = latestChapter;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags == null ? new ArrayList<>() : new ArrayList<>(tags);
    }

    public String getUpdateDate() {
        return updateDate;
    }

    public void setUpdateDate(String updateDate) {
        this.updateDate = updateDate;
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

    // ==================== 便捷方法 ====================

    /** 标签数量 */
    public int getTagCount() {
        return tags == null ? 0 : tags.size();
    }

    /** 是否有标签 */
    public boolean hasTags() {
        return tags != null && !tags.isEmpty();
    }

    /**
     * 标签拼接为预览串，如 "热血, 冒险, 奇幻"
     * 列表页不显示，供详情页 / 日志使用
     */
    @NonNull
    public String getTagsText() {
        if (tags == null || tags.isEmpty()) return "";
        return String.join(", ", tags);
    }

    // ==================== 日志 / 调试方法 ====================

    /**
     * 返回当前类对象的字段信息字符串
     */
    public String toLogString() {
        return "ComicLite{comicId='" + comicId
                + "', title='" + title
                + "', cover='" + cover
                + "', author='" + author
                + "', status='" + status
                + "', chapterCount='" + chapterCount
                + "', latestChapter='" + latestChapter
                + "', tags=" + tags
                + ", updateDate='" + updateDate
                + "', rating='" + rating
                + "', views='" + views
                + "', favorite=" + favorite
                + ", url='" + url + "'}";
    }

    // ==================== equals / hashCode ====================

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ComicLite that)) return false;
        return favorite == that.favorite
                && Objects.equals(comicId, that.comicId)
                && Objects.equals(title, that.title)
                && Objects.equals(cover, that.cover)
                && Objects.equals(author, that.author)
                && Objects.equals(status, that.status)
                && Objects.equals(chapterCount, that.chapterCount)
                && Objects.equals(latestChapter, that.latestChapter)
                && Objects.equals(tags, that.tags)
                && Objects.equals(updateDate, that.updateDate)
                && Objects.equals(rating, that.rating)
                && Objects.equals(views, that.views)
                && Objects.equals(url, that.url);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                comicId,
                title,
                cover,
                author,
                status,
                chapterCount,
                latestChapter,
                tags,
                updateDate,
                rating,
                views,
                favorite,
                url
        );
    }

    // ==================== DiffUtil 辅助方法 ====================

    public boolean isContentSame(@NonNull ComicLite other) {
        return Objects.equals(comicId, other.comicId)
                && Objects.equals(title, other.title)
                && Objects.equals(cover, other.cover)
                && Objects.equals(author, other.author)
                && Objects.equals(status, other.status)
                && Objects.equals(chapterCount, other.chapterCount)
                && Objects.equals(latestChapter, other.latestChapter)
                && Objects.equals(tags, other.tags)
                && Objects.equals(updateDate, other.updateDate)
                && Objects.equals(rating, other.rating)
                && Objects.equals(views, other.views)
                && favorite == other.favorite
                && Objects.equals(url, other.url);
    }
}
