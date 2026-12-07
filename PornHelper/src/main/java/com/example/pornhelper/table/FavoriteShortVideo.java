package com.example.pornhelper.table;

import org.litepal.crud.LitePalSupport;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ****************************
 * 描述：收藏短视频信息表（全新设计，不兼容旧表结构）

 * 设计原则：
 * 1. 字段类型按语义与数据来源定：
 *    - liked -> boolean（SQLite 落库为 INTEGER 0/1）
 *    - likeCount / commentCount / shareCount / duration 保留 String，
 *      直接承接后端原值（可能是 "1024"，也可能是 "1.2w" / "10万+" / "0"），
 *      实体类不做解析，比较与排序交给业务层
 * 2. tags 仍以 JSON 字符串落库（LitePal 不支持集合类型字段），
 *    但对外只暴露 List<String>，JSON 细节封在类内部
 * 3. 字段名不带 is 前缀：boolean 的 getter 是 isLiked()，
 *    JavaBean 反推出属性名 liked，与列名一致，反射才对得上

 * 列名由字段名决定，全部小写：
 *   id / videoid / videourl / coverurl / title / authorname / authoravatar
 *   likecount / commentcount / sharecount / duration / liked / tagsjson
 * ****************************
 */
public class FavoriteShortVideo extends LitePalSupport {

    /** LitePal 自动维护的主键，save() 后回写，用于 update(id)；类型只能是 int/long */
    private long id;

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

    /** 点赞数（原文，如 "1024" / "1.2w"） */
    private String likeCount;

    /** 评论数（原文） */
    private String commentCount;

    /** 分享数（原文） */
    private String shareCount;

    /** 视频时长（秒）原文，直播流可为 "0" */
    private String duration;

    /** 是否已点赞：true / false */
    private boolean liked;

    /** 标签 JSON 字符串，如 ["搞笑","热门"]；对外请用 toTags() / applyTags() */
    private String tagsJson;

    // ==================== 构造方法 ====================

    /** 无参构造：LitePal 查询映射必需 */
    public FavoriteShortVideo() {
    }

    /**
     * 全字段构造：liked 直接传 boolean，tags 直接传 List<String>，
     * 计数与时长按后端原值传 String。
     * 网络模型里 "true"/"false" -> boolean 的归一化由适配层完成，不进实体类。
     */
    public FavoriteShortVideo(String videoId, String videoUrl, String coverUrl,
                              String title, String authorName, String authorAvatar,
                              String likeCount, String commentCount, String shareCount,
                              String duration, boolean liked, List<String> tags) {
        this.videoId = videoId;
        this.videoUrl = videoUrl;
        this.coverUrl = coverUrl;
        this.title = title;
        this.authorName = authorName;
        this.authorAvatar = authorAvatar;
        this.likeCount = likeCount;
        this.commentCount = commentCount;
        this.shareCount = shareCount;
        this.duration = duration;
        this.liked = liked;
        applyTags(tags);
    }

    // ==================== 网络适配层用的静态工具 ====================

    /**
     * 把后端可能给的 "true" / "false" / "1" / "0" / null 归一化成 boolean。
     * 放在这里只是为了让转换规则只有一份，实体本身不接收 String 点赞值。
     */
    public static boolean normalizeLiked(String value) {
        if (value == null) {
            return false;
        }
        String v = value.trim();
        return "true".equalsIgnoreCase(v) || "1".equals(v);
    }

    // ==================== 标签（JSON <-> List） ====================

    /** 读标签；JSON 损坏或为空时返回空集合，不抛异常 */
    public List<String> toTags() {
        if (tagsJson == null || tagsJson.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            JSONArray array = new JSONArray(tagsJson);
            List<String> tags = new ArrayList<>(array.length());
            for (int i = 0; i < array.length(); i++) {
                tags.add(array.optString(i, ""));
            }
            return tags;
        } catch (JSONException e) {
            return Collections.emptyList();
        }
    }

    /** 写标签；null / 空集合统一落库为 "[]"，避免列里出现 null */
    public void applyTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            this.tagsJson = "[]";
            return;
        }
        JSONArray array = new JSONArray();
        for (String tag : tags) {
            array.put(tag == null ? "" : tag);
        }
        this.tagsJson = array.toString();
    }

    // ==================== Getter / Setter ====================

    public long getId() {
        return id;
    }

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

    /**
     * boolean 原始类型按 JavaBean 规范用 isXxx()，属性名推导为 liked。
     * 同时保留 getLiked() 兜底，避免个别按 getXxx() 硬拼方法名的框架取不到值。
     */
    public boolean isLiked() {
        return liked;
    }

    public boolean getLiked() {
        return liked;
    }

    public void setLiked(boolean liked) {
        this.liked = liked;
    }

    /**
     * 取消点赞（true -> false）。
     * LitePal 对「改成 Java 默认值」的更新可能跳过该列，需显式 setToDefault，
     * 调用后照常 update(id) / updateAll(...) 才落库。
     */
    public void clearLiked() {
        this.liked = false;
        setToDefault("liked");
    }

    /** 仅供调试 / 数据迁移使用，业务代码请走 toTags() / applyTags() */
    public String getTagsJson() {
        return tagsJson;
    }

    public void setTagsJson(String tagsJson) {
        this.tagsJson = tagsJson;
    }

    // ==================== 返回类对象数据 ====================

    @Override
    public String toString() {
        return "FavoriteShortVideo{id=" + id
                + ", videoId='" + videoId
                + "', title='" + title
                + "', authorName='" + authorName
                + "', likeCount='" + likeCount
                + "', commentCount='" + commentCount
                + "', shareCount='" + shareCount
                + "', duration='" + duration
                + "', liked=" + liked
                + ", tags=" + toTags()
                + ", videoUrl='" + videoUrl
                + "', coverUrl='" + coverUrl
                + "', authorAvatar='" + authorAvatar + "'}";
    }
}

