package com.example.pornhelper.dao;

import org.litepal.LitePal;

import com.example.pornhelper.table.FavoriteShortVideo;
import com.example.pornhelper.helper.DebugLog;

import java.util.List;
import java.util.ArrayList;

/**
 * FavoriteShortVideo 表 DAO
 * ======================
 * 日志规则（同 FavoriteActorDAO）：
 * ======================
 * 1. DebugLog 全局开关：DebugLog.enableLog()
 * 2. FavoriteShortVideoDAO 文件级开关：FavoriteShortVideoDAO.enableLog(tag)
 * 3. 两者都为 true 才打印
 * ======================
 * 去重策略（插入）：
 * - 三个插入入口按不同列精确匹配，命中则跳过：
 *   insertIfNotExistsId       -> videoid（与 ShortVideo 的 videoId 对齐，推荐）
 *   insertIfNotExistsVideoUrl -> videourl（播放地址）
 *   insertIfNotExistsTitle    -> title（完整标题）
 * - 判重前先 trim 首尾空格，插入前把 trim 值回填到对象，
 *   避免带空格原值入库后下次查不到造成重复插入
 * - videoUrl / title 都可能重复，用它们去重会跳过同 URL / 同标题的其他视频，
 *   是否适用取决于业务；数据唯一仍应以 videoId 为准
 * ======================
 * liked 字段约定（与 FavoriteShortVideo 表对齐）：
 * - 表内为 boolean，SQLite 落库为 INTEGER 0(false) / 1(true)
 * - LitePal.where(...) 的条件参数只接收 String，按状态筛选必须传 "1" / "0"
 * - 把 true 改回 false 时走实体类的 clearLiked()（内部 setToDefault("liked")），
 *   否则 LitePal 可能跳过该「改成 Java 默认值」的列
 * ======================
 * 列名约定：
 * - 表注释声明列名由字段名决定、全部小写：videoid / videourl / title / liked
 * - 统一用 COL_ 常量；SQLite 标识符大小写不敏感，原 DAO 里的 "videoId = ?"
 *   同样能命中，这里收成一处避免各处混用
 * ======================
 * 匹配与影响范围：
 * - 除 findByTitleLike 外，所有按列定位都是「精确匹配」，首尾空格先 trim
 * - videoId 唯一；videoUrl / title 可能重复，修改与删除会作用于全部匹配记录，
 *   返回实际影响行数，调用方据返回值即可判断是否命中
 * - 插入命中已存在记录则跳过；删除用精确匹配，避免模糊误删；
 *   要按关键字删，先 findByTitleLike 再按 videoId 删
 * ======================
 * 返回约定：
 * boolean -> true=命中/成功, false=未命中/已存在/失败/异常
 * List    -> 查到的结果列表；异常或查不到返回空 ArrayList（不返回 null）
 * int     -> 实际更新 / 删除行数；无匹配 0；异常 0
 * void 插入 -> 存在则跳过，成功/失败/异常只记日志
 */
public class FavoriteShortVideoDAO {

    // ==================== 日志控制 ====================

    private static final String DEFAULT_TAG = "FavoriteShortVideoDAO";
    private static DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private static boolean enabled = false;

    // ==================== 列名常量 ====================
    // 只由本类内部以常量传入 where / deleteAll，不接受外部拼接

    private static final String COL_VIDEO_ID = "videoId";
    private static final String COL_VIDEO_URL = "videoUrl";
    private static final String COL_TITLE = "title";
    private static final String COL_LIKED = "liked";

    public static void enableLog(String tag) {
        enabled = true;
        debugLog = new DebugLog((tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG);
    }

    public static void disableLog() {
        enabled = false;
    }

    public static boolean isLogEnabled() {
        return enabled && DebugLog.isLogEnabled();
    }

    // ==================== 内部工具 ====================

    private static String safeTrim(String s) {
        return s != null ? s.trim() : null;
    }

    /** 按列精确取首条记录；异常返回 null */
    private static FavoriteShortVideo findFirstByColumn(String column, String trimmedValue) {
        try {
            return LitePal.where(column + " = ?", trimmedValue).findFirst(FavoriteShortVideo.class);
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按" + column + "查询异常", e);
            return null;
        }
    }

    /** 按列精确取全部匹配记录；异常或查不到返回空 ArrayList */
    private static List<FavoriteShortVideo> findByColumn(String column, String trimmedValue) {
        try {
            List<FavoriteShortVideo> list =
                    LitePal.where(column + " = ?", trimmedValue).find(FavoriteShortVideo.class);
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按" + column + "查询全部异常", e);
            return new ArrayList<>();
        }
    }

    /** 查单条记录的点赞状态；记录不存在同样返回 false */
    private static boolean isLikedByColumn(String column, String label, String rawValue) {
        String trimmed = safeTrim(rawValue);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  查询liked跳过：" + label + "为空");
            return false;
        }
        FavoriteShortVideo v = findFirstByColumn(column, trimmed);
        boolean liked = v != null && v.isLiked();
        if (isLogEnabled()) {
            debugLog.d("FavoriteShortVideo数据表  查询liked " + label + "=" + trimmed
                    + " 结果=" + liked + (v == null ? " (记录不存在)" : ""));
        }
        return liked;
    }

    /**
     * 按列定位并修改 liked，三个 updateLikedByXxx 共用。
     * 命中多条时全部更新；返回实际更新行数（0 = 没找到 / 参数为空 / 异常）。
     */
    private static int updateLikedByColumn(String column, String label,
                                           String rawValue, boolean liked) {
        String trimmed = safeTrim(rawValue);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  修改liked跳过：" + label + "为空");
            return 0;
        }
        try {
            List<FavoriteShortVideo> list = findByColumn(column, trimmed);
            if (list.isEmpty()) {
                if (isLogEnabled()) {
                    debugLog.e("FavoriteShortVideo数据表修改liked失败  未找到" + label + "=" + trimmed
                            + "对应记录", null);
                }
                return 0;
            }
            int rows = 0;
            for (FavoriteShortVideo v : list) {
                if (liked) {
                    v.setLiked(true);      // 显式 true，update 写 1
                } else {
                    v.clearLiked();        // 内部 setToDefault("liked")，绕开默认值不落库
                }
                rows += v.update(v.getId());
            }
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表修改liked成功  " + label + "=" + trimmed
                        + " liked=" + liked + " 更新行数=" + rows);
            }
            return rows;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按" + label + "修改liked异常", e);
            return 0;
        }
    }

    /** 按列精确删除，三个 deleteByXxx 共用；返回实际删除行数 */
    private static int deleteByColumn(String column, String label, String rawValue) {
        String trimmed = safeTrim(rawValue);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  按" + label + "删除跳过：" + label + "为空");
            return 0;
        }
        try {
            int rows = LitePal.deleteAll(FavoriteShortVideo.class, column + " = ?", trimmed);
            if (isLogEnabled()) {
                if (rows == 0) {
                    debugLog.e("FavoriteShortVideo数据表删除失败  未找到" + label + "=" + trimmed
                            + "对应记录", null);
                } else {
                    debugLog.d("FavoriteShortVideo数据表删除成功  按" + label + "=" + trimmed
                            + "删除成功 行数=" + rows);
                }
            }
            return rows;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按" + label + "删除异常", e);
            return 0;
        }
    }

    // ==================== 是否存在 ====================

    /**
     * 是否存在指定 videoId
     * @param videoId 视频唯一ID
     * @return true=存在, false=不存在 / 参数为空 / 异常
     */
    public static boolean existsByVideoId(String videoId) {
        String trimmed = safeTrim(videoId);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  按videoId判断存在性跳过：videoId为空");
            return false;
        }
        boolean exists = findFirstByColumn(COL_VIDEO_ID, trimmed) != null;
        if (isLogEnabled()) {
            debugLog.d("FavoriteShortVideo数据表  videoId" + (exists ? "存在" : "不存在")
                    + " videoId=" + trimmed);
        }
        return exists;
    }

    // ==================== 查询所有 ====================

    /**
     * 查询所有收藏短视频
     * @return 全部记录列表；空表或异常返回空 ArrayList
     */
    public static List<FavoriteShortVideo> findAll() {
        try {
            List<FavoriteShortVideo> list = LitePal.findAll(FavoriteShortVideo.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表  查询全部数量="
                        + (list != null ? list.size() : 0));
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  查询所有记录异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 模糊查询 ====================

    /**
     * 按标题模糊查询
     * @param keyword 标题关键字
     * @return 命中列表；无命中或异常返回空 ArrayList
     */
    public static List<FavoriteShortVideo> findByTitleLike(String keyword) {
        String trimmed = safeTrim(keyword);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  模糊查询跳过：keyword为空");
            return new ArrayList<>();
        }
        try {
            List<FavoriteShortVideo> list = LitePal.where(COL_TITLE + " like ?", "%" + trimmed + "%")
                    .find(FavoriteShortVideo.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表  模糊查询标题 命中数量="
                        + (list != null ? list.size() : 0) + " keyword=" + trimmed);
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  模糊查询异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 按 liked 查询 ====================

    /**
     * 按点赞状态查询收藏记录
     * liked 落库是 0/1，where 条件参数只收 String，故传 "1" / "0"；
     * 传 "true" 一条都查不到。
     *
     * @param liked true=查已点赞, false=查未点赞
     * @return 命中列表；无命中或异常返回空 ArrayList
     */
    public static List<FavoriteShortVideo> findByLiked(boolean liked) {
        String flag = liked ? "1" : "0";
        try {
            List<FavoriteShortVideo> list =
                    LitePal.where(COL_LIKED + " = ?", flag).find(FavoriteShortVideo.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表  按liked查询 命中数量="
                        + (list != null ? list.size() : 0)
                        + " liked=" + liked + " 条件值=" + flag);
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按liked查询异常", e);
            return new ArrayList<>();
        }
    }

    /** 便捷方法：只查已点赞的收藏，等价于 findByLiked(true) */
    public static List<FavoriteShortVideo> findLiked() {
        return findByLiked(true);
    }

    /**
     * 按 videoId 查单条记录的点赞状态
     * 记录不存在同样返回 false，与"存在但未点赞"同值；需要区分时先调 existsByVideoId。
     */
    public static boolean isLikedByVideoId(String videoId) {
        return isLikedByColumn(COL_VIDEO_ID, "videoId", videoId);
    }

    /**
     * 按标题精确查询点赞状态（不是模糊）
     * 标题重复时只取首条；要按关键字批量看状态请用 findByTitleLike 后遍历 isLiked()。
     */
    public static boolean isLikedByVideoTitle(String title) {
        return isLikedByColumn(COL_TITLE, "title", title);
    }

    /**
     * 按视频播放地址 videoUrl（m3u8 / mp4）精确查询点赞状态
     * 注意查的是播放地址，不是 coverUrl 封面；URL 区分大小写，只 trim 首尾空格。
     */
    public static boolean isLikedByUrl(String videoUrl) {
        return isLikedByColumn(COL_VIDEO_URL, "videoUrl", videoUrl);
    }

    // ==================== 修改 liked ====================

    /**
     * 根据 videoId 找到记录并修改 liked
     * videoId 唯一，只会更新 1 条；true 用 setLiked(true)，
     * false 用 clearLiked() 绕开 LitePal「改成默认值不落库」的问题。
     *
     * @param videoId 视频唯一ID
     * @param liked   目标点赞状态
     * @return 实际更新行数；0=未找到 / 参数为空 / 异常
     */
    public static int updateLikedByVideoId(String videoId, boolean liked) {
        return updateLikedByColumn(COL_VIDEO_ID, "videoId", videoId, liked);
    }

    /**
     * 根据 videoUrl 找到记录并修改 liked（精确匹配播放地址）
     * URL 可能重复，命中多条时全部更新；返回值即实际更新条数。
     *
     * @param videoUrl 视频播放地址（完整值）
     * @param liked    目标点赞状态
     * @return 实际更新行数；0=未找到 / 参数为空 / 异常
     */
    public static int updateLikedByVideoUrl(String videoUrl, boolean liked) {
        return updateLikedByColumn(COL_VIDEO_URL, "videoUrl", videoUrl, liked);
    }

    /**
     * 根据 title 找到记录并修改 liked（精确匹配完整标题，不是模糊）
     * 标题可能重复，命中多条时全部更新；只想改首条请自行 findFirst + update(id)。
     *
     * @param title 视频标题/描述（完整值）
     * @param liked 目标点赞状态
     * @return 实际更新行数；0=未找到 / 参数为空 / 异常
     */
    public static int updateLikedByTitle(String title, boolean liked) {
        return updateLikedByColumn(COL_TITLE, "title", title, liked);
    }

    // ==================== 插入（存在则跳过） ====================

    /**
     * 以 videoId 为条件插入：videoId 已存在则跳过
     * 精确匹配 trim 后的值；插入前把 trim 值回填到对象，
     * 避免带空格原值入库后下次查不到造成重复插入。
     *
     * @param video FavoriteShortVideo 对象（videoId 必填）
     */
    public static void insertIfNotExistsId(FavoriteShortVideo video) {
        if (video == null) return;
        String videoId = safeTrim(video.getVideoId());
        if (videoId == null || videoId.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  插入跳过：videoId为空");
            return;
        }
        if (existsByVideoId(videoId)) {
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表  videoId已存在跳过插入 videoId=" + videoId);
            }
            return;
        }
        try {
            video.setVideoId(videoId);
            boolean ok = video.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("FavoriteShortVideo数据表  插入成功 videoId=" + videoId);
                } else {
                    debugLog.e("FavoriteShortVideo数据表  插入失败 videoId=" + videoId, null);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按videoId插入异常", e);
        }
    }

    /**
     * 以 title 为条件插入：完整标题已存在则跳过（精确匹配，不是模糊）
     * 标题可能重复，用本方法意味着「同标题只留一条」，不同视频同标题会被跳过；
     * 数据唯一仍应以 videoId 为准。
     *
     * @param video FavoriteShortVideo 对象（title 必填）
     */
    public static void insertIfNotExistsTitle(FavoriteShortVideo video) {
        if (video == null) return;
        String title = safeTrim(video.getTitle());
        if (title == null || title.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  插入跳过：title为空");
            return;
        }
        if (findFirstByColumn(COL_TITLE, title) != null) {
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表  title已存在跳过插入 title=" + title);
            }
            return;
        }
        try {
            video.setTitle(title);
            boolean ok = video.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("FavoriteShortVideo数据表  插入成功 title=" + title);
                } else {
                    debugLog.e("FavoriteShortVideo数据表  插入失败 title=" + title, null);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按title插入异常", e);
        }
    }

    /**
     * 以 videoUrl 为条件插入：播放地址已存在则跳过（精确匹配，非 coverUrl 封面）
     * URL 区分大小写，只 trim 首尾空格；带不同 query 参数的同一视频会被当成不同记录。
     *
     * @param video FavoriteShortVideo 对象（videoUrl 必填）
     */
    public static void insertIfNotExistsVideoUrl(FavoriteShortVideo video) {
        if (video == null) return;
        String videoUrl = safeTrim(video.getVideoUrl());
        if (videoUrl == null || videoUrl.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteShortVideo数据表  插入跳过：videoUrl为空");
            return;
        }
        if (findFirstByColumn(COL_VIDEO_URL, videoUrl) != null) {
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表  videoUrl已存在跳过插入 videoUrl=" + videoUrl);
            }
            return;
        }
        try {
            video.setVideoUrl(videoUrl);
            boolean ok = video.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("FavoriteShortVideo数据表  插入成功 videoUrl=" + videoUrl);
                } else {
                    debugLog.e("FavoriteShortVideo数据表  插入失败 videoUrl=" + videoUrl, null);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  按videoUrl插入异常", e);
        }
    }

    // ==================== 删除 ====================

    /**
     * 按 videoId 删除
     * @param videoId 视频唯一ID
     * @return 删除行数；无匹配 0；异常 0
     */
    public static int deleteByVideoId(String videoId) {
        return deleteByColumn(COL_VIDEO_ID, "videoId", videoId);
    }

    /**
     * 根据 videoUrl 删除记录（精确匹配播放地址，非 coverUrl）
     * URL 可能重复，命中多条时全部删除。
     *
     * @param videoUrl 视频播放地址（完整值）
     * @return 删除行数；无匹配 0；异常 0
     */
    public static int deleteByVideoUrl(String videoUrl) {
        return deleteByColumn(COL_VIDEO_URL, "videoUrl", videoUrl);
    }

    /**
     * 根据 title 删除记录（精确匹配完整标题，不是模糊，避免误删）
     * 标题可能重复，命中多条时全部删除；要按关键字删，
     * 先 findByTitleLike(keyword) 再按 videoId 逐条 deleteByVideoId。
     *
     * @param title 视频标题/描述（完整值）
     * @return 删除行数；无匹配 0；异常 0
     */
    public static int deleteByTitle(String title) {
        return deleteByColumn(COL_TITLE, "title", title);
    }

    /**
     * 清空收藏表
     * @return 删除行数；异常 0
     */
    public static int deleteAll() {
        try {
            int rows = LitePal.deleteAll(FavoriteShortVideo.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteShortVideo数据表  清空收藏表 行数=" + rows);
            }
            return rows;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteShortVideo数据表  清空收藏表异常", e);
            return 0;
        }
    }
}
