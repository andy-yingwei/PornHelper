package com.example.pornhelper.shortVideo;

import java.util.List;
import java.util.Objects;

/**
 * 短视频数据模型
 * 所有字段统一用 String，服务端返回什么就存什么，解析零歧义
 */
public class ShortVideo {

    /** 视频唯一ID */
    private String videoId;

    /** 视频播放地址（m3u8 / mp4） */
    private String videoUrl;

    /** 视频封面图地址 */
    private String coverUrl;

    /** 视频标题/描述 */
    private String title;

    /** 作者昵称 */
    private String authorName;

    /** 作者头像地址 */
    private String authorAvatar;

    /** 点赞数 */
    private String likeCount;

    /** 评论数 */
    private String commentCount;

    /** 分享数 */
    private String shareCount;

    /** 视频时长（秒），直播流可为"0" */
    private String duration;

    /** 是否已点赞，"true" / "false" */
    private String isLiked;

    /** 是否已收藏，"true" / "false" */
    private String isFavorite;

    /** 视频标签列表，如 ["搞笑", "热门", "原创"] */
    private List<String> tags;

    public ShortVideo() {
    }

    public ShortVideo(String videoId, String videoUrl, String coverUrl, String title, List<String> tags) {
        this.videoId = videoId;
        this.videoUrl = videoUrl;
        this.coverUrl = coverUrl;
        this.title = title;
        this.tags = tags;
    }

    // ===== Getter / Setter =====

    public String getVideoId() {
        return videoId;
    }

    public void setVideoId(String videoId) {
        this.videoId = videoId;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getAuthorAvatar() {
        return authorAvatar;
    }

    public void setAuthorAvatar(String authorAvatar) {
        this.authorAvatar = authorAvatar;
    }

    public String getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(String likeCount) {
        this.likeCount = likeCount;
    }

    public String getCommentCount() {
        return commentCount;
    }

    public void setCommentCount(String commentCount) {
        this.commentCount = commentCount;
    }

    public String getShareCount() {
        return shareCount;
    }

    public void setShareCount(String shareCount) {
        this.shareCount = shareCount;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public String getIsLiked() {
        return isLiked;
    }

    public void setIsLiked(String isLiked) {
        this.isLiked = isLiked;
    }

    public String getIsFavorite() {
        return isFavorite;
    }

    public void setIsFavorite(String isFavorite) {
        this.isFavorite = isFavorite;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    /**
     * 获取视频时长（秒），解析失败返回 0
     */
    public long getDurationLong() {
        if (duration == null || duration.isEmpty()) {
            return 0;
        }
        try {
            return Long.parseLong(duration);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 是否已收藏（布尔便捷判断），字段为空或非 "true" 时返回 false
     */
    public boolean isFavorited() {
        return "true".equals(isFavorite);
    }

    // ==================== 返回类对象数据 ====================

    public String toLogString() {
        return "ShortVideo{videoId='" + videoId
                + "', videoUrl='" + videoUrl
                + "', coverUrl='" + coverUrl
                + "', title='" + title
                + "', authorName='" + authorName
                + "', authorAvatar='" + authorAvatar
                + "', likeCount='" + likeCount
                + "', commentCount='" + commentCount
                + "', shareCount='" + shareCount
                + "', duration='" + duration
                + "', isLiked='" + isLiked
                + "', isFavorite='" + isFavorite
                + "', tags=" + tags
                + "}";
    }

    // ==================== equals / hashCode ====================

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ShortVideo that = (ShortVideo) o;
        return Objects.equals(videoId, that.videoId)
                && Objects.equals(videoUrl, that.videoUrl)
                && Objects.equals(coverUrl, that.coverUrl)
                && Objects.equals(title, that.title)
                && Objects.equals(authorName, that.authorName)
                && Objects.equals(authorAvatar, that.authorAvatar)
                && Objects.equals(likeCount, that.likeCount)
                && Objects.equals(commentCount, that.commentCount)
                && Objects.equals(shareCount, that.shareCount)
                && Objects.equals(duration, that.duration)
                && Objects.equals(isLiked, that.isLiked)
                && Objects.equals(isFavorite, that.isFavorite)
                && Objects.equals(tags, that.tags);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                videoId, videoUrl, coverUrl, title,
                authorName, authorAvatar,
                likeCount, commentCount, shareCount,
                duration, isLiked, isFavorite, tags
        );
    }

    /**
     * 判断内容是否相同，用于 DiffUtil 等场景
     */
    public boolean isContentSame(ShortVideo other) {
        if (other == null) return false;
        return Objects.equals(videoId, other.videoId)
                && Objects.equals(videoUrl, other.videoUrl)
                && Objects.equals(coverUrl, other.coverUrl)
                && Objects.equals(title, other.title)
                && Objects.equals(authorName, other.authorName)
                && Objects.equals(authorAvatar, other.authorAvatar)
                && Objects.equals(likeCount, other.likeCount)
                && Objects.equals(commentCount, other.commentCount)
                && Objects.equals(shareCount, other.shareCount)
                && Objects.equals(duration, other.duration)
                && Objects.equals(tags, other.tags);
    }
}
