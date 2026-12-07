package com.example.pornhelper.dao;

import org.litepal.LitePal;

import com.example.pornhelper.table.Video;
import com.example.pornhelper.helper.DebugLog;

import java.util.List;
import java.util.ArrayList;

/**
 * Video 表 DAO
 * ======================
 * 日志规则：
 * ======================
 * 1. DebugLog 全局开关：DebugLog.enableLog()
 * 2. VideoDAO 文件级开关：VideoDAO.enableLog(tag)
 * 3. 两者都为 true 才打印
 * 4. 所有日志都走 DebugLog 的方法（d / e / w ...）
 * ======================
 * 完整使用范例：
 * ======================
 * ① 在 Application（仅 DEBUG 环境）开全局总闸：
 *     public class MyApplication extends Application {
 *         @Override
 *         public void onCreate() {
 *             super.onCreate();
 *             if (BuildConfig.DEBUG) {
 *                 DebugLog.enableLog();
 *             }
 *         }
 *     }

 * ② 在需要调试的地方开 VideoDAO 日志（可指定 tag）：
 *     VideoDAO.enableLog("VideoDAO");
 *     VideoDAO.enableLog("DB_Video");

 * ③ 业务代码里正常调用（不需要关心日志）：
 *     List<Video> list = VideoDAO.findAll();
 *     boolean exists = VideoDAO.existsByTitle("xxx");
 *     VideoDAO.insertIfTitleNotExists(video);

 * ④ Logcat 输出示例：
 *     D/VideoDAO: Video数据表  查询全部数量=10

 * ⑤ 异常时输出示例：
 *     E/VideoDAO: Video数据表  查询全部异常

 * ⑥ 不想打日志了：
 *     VideoDAO.disableLog();

 * ⑦ 上线 / Release 包（推荐写法）：
 *     if (BuildConfig.DEBUG) {
 *         DebugLog.enableLog();
 *         VideoDAO.enableLog("VideoDAO");
 *     } else {
 *         DebugLog.disableLog();
 *     }

 * ======================
 * 打印条件（必须同时满足）：
 * ======================
 * - DebugLog.isLogEnabled() == true
 * - VideoDAO.enabled == true
 * - 业务方法中调用了 debugLog.d(...) / debugLog.e(...)

 * ======================
 * 返回约定：
 * ======================
 * boolean -> true=命中/成功, false=未命中/已存在/失败/异常
 * List    -> 查到的结果列表；异常或查不到返回空 ArrayList（不返回 null）
 * int     -> 实际删除行数；异常返回 0
 */
public class VideoDAO {

    // ==================== 日志控制 ====================

    /** 默认 tag */
    private static final String DEFAULT_TAG = "VideoDAO";

    /** DebugLog 实例 */
    private static DebugLog debugLog = new DebugLog(DEFAULT_TAG);

    /** VideoDAO 文件级开关，默认关闭 */
    private static boolean enabled = false;

    /**
     * 开启 VideoDAO 日志
     * @param tag 自定义 tag；为 null 或空时自动使用 "VideoDAO"
     */
    public static void enableLog(String tag) {
        enabled = true;
        debugLog = new DebugLog(
                (tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG
        );
    }

    /**
     * 关闭 VideoDAO 日志（不影响 DebugLog 全局开关）
     */
    public static void disableLog() {
        enabled = false;
    }

    /**
     * 判断 VideoDAO 日志是否允许打印
     * 需同时满足：
     * - DebugLog 全局开关
     * - VideoDAO 文件级开关
     */
    public static boolean isLogEnabled() {
        return enabled && DebugLog.isLogEnabled();
    }

    // ==================== 内部工具 ====================

    private static String safeTrim(String s) {
        return s != null ? s.trim() : null;
    }

    // ==================== 是否存在 ====================

    /**
     * 是否存在指定标题
     * @param title 标题
     * @return true = 标题存在；false = 不存在 / 参数为空 / 数据库异常
     * 日志：
     * - Video数据表  标题存在 title=xxx
     * - Video数据表  标题不存在 title=xxx
     * - 异常：Video数据表  按标题判断存在性异常
     */
    public static boolean existsByTitle(String title) {
        String trimmed = safeTrim(title);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("Video数据表  按标题判断存在性跳过：title为空");
            return false;
        }
        try {
            Video video = LitePal.where("title = ?", trimmed).findFirst(Video.class);
            if (video != null) {
                if (isLogEnabled()) debugLog.d("Video数据表  标题存在 title=" + trimmed);
                return true;
            }
            if (isLogEnabled()) debugLog.d("Video数据表  标题不存在 title=" + trimmed);
            return false;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  按标题判断存在性异常", e);
            return false;
        }
    }

    /**
     * 是否存在指定 url
     * @param url url
     * @return true = url 存在；false = url 不存在 / 参数为空 / 数据库异常
     * 日志：
     * - Video数据表  url存在 url=xxx
     * - Video数据表  url不存在 url=xxx
     * - 异常：Video数据表  按url判断存在性异常
     */
    public static boolean existsByUrl(String url) {
        String trimmed = safeTrim(url);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("Video数据表  按url判断存在性跳过：url为空");
            return false;
        }
        try {
            Video video = LitePal.where("url = ?", trimmed).findFirst(Video.class);
            if (video != null) {
                if (isLogEnabled()) debugLog.d("Video数据表  url存在 url=" + trimmed);
                return true;
            }
            if (isLogEnabled()) debugLog.d("Video数据表  url不存在 url=" + trimmed);
            return false;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  按url判断存在性异常", e);
            return false;
        }
    }

    // ==================== 模糊查询 ====================

    /**
     * 查询标题中包含给定文字的所有记录
     * @param keyword 标题关键字（模糊匹配，前后拼接 %）
     * @return 命中记录列表；无命中或异常返回空 ArrayList（绝不返回 null）
     * 日志：
     * - Video数据表  模糊查询标题 命中数量=x keyword=xxx
     * - 异常：Video数据表  模糊查询标题异常
     */
    public static List<Video> findByTitleLike(String keyword) {
        String trimmed = safeTrim(keyword);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("Video数据表  模糊查询跳过：keyword为空");
            return new ArrayList<>();
        }
        try {
            List<Video> list =
                    LitePal.where("title like ?", "%" + trimmed + "%").find(Video.class);
            if (isLogEnabled()) {
                debugLog.d("Video数据表  模糊查询标题 命中数量="
                        + (list != null ? list.size() : 0) + " keyword=" + trimmed);
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  模糊查询标题异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 查询所有 ====================

    /**
     * 查询所有视频记录
     * @return 全部记录列表；空表或异常返回空 ArrayList（绝不返回 null）
     * 日志：
     * - Video数据表  查询全部数量=x
     * - 异常：Video数据表  查询全部异常
     */
    public static List<Video> findAll() {
        try {
            List<Video> list = LitePal.findAll(Video.class);
            if (isLogEnabled()) {
                debugLog.d("Video数据表  查询全部数量="
                        + (list != null ? list.size() : 0));
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  查询全部异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 插入 ====================

    /**
     * 插入视频（标题已存在则跳过，不重复插入）
     * @param video Video 对象（非 null）
     * @return true = 首次插入成功；false = 标题已存在(跳过) / video 为 null / title 为空 / 插入失败或异常
     * 日志：
     * - Video数据表  标题已存在跳过插入 title=xxx
     * - Video数据表  插入成功 title=xxx
     * - Video数据表  插入失败
     * - 异常：Video数据表  插入(按标题去重)异常
     */
    public static boolean insertIfTitleNotExists(Video video) {
        if (video == null) {
            if (isLogEnabled()) debugLog.w("Video数据表  插入跳过：video为null");
            return false;
        }
        String title = safeTrim(video.getTitle());
        if (title == null || title.isEmpty()) {
            if (isLogEnabled()) debugLog.w("Video数据表  插入跳过：title为空");
            return false;
        }
        // 写回 trim 后的值，避免「查用 trim 值、存用原值」导致重复插入
        video.setTitle(title);
        if (existsByTitle(title)) {
            if (isLogEnabled()) {
                debugLog.d("Video数据表  标题已存在跳过插入 title=" + title);
            }
            return false;
        }
        try {
            boolean ok = video.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("Video数据表  插入成功 title=" + title);
                } else {
                    debugLog.e("Video数据表  插入失败 title=" + title, null);
                }
            }
            return ok;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  插入(按标题去重)异常", e);
            return false;
        }
    }

    /**
     * 插入视频（url 已存在则跳过，不重复插入）
     * @param video Video 对象（非 null）
     * @return true = 首次插入成功；false = url 已存在(跳过) / video 为 null / url 为空 / 插入失败或异常
     * 日志：
     * - Video数据表  url已存在跳过插入 url=xxx
     * - Video数据表  插入成功 url=xxx
     * - Video数据表  插入失败
     * - 异常：Video数据表  插入(按url去重)异常
     */
    public static boolean insertIfUrlNotExists(Video video) {
        if (video == null) {
            if (isLogEnabled()) debugLog.w("Video数据表  插入跳过：video为null");
            return false;
        }
        String url = safeTrim(video.getUrl());
        if (url == null || url.isEmpty()) {
            if (isLogEnabled()) debugLog.w("Video数据表  插入跳过：url为空");
            return false;
        }
        // 同上：写回 trim 后的值
        video.setUrl(url);
        if (existsByUrl(url)) {
            if (isLogEnabled()) {
                debugLog.d("Video数据表  url已存在跳过插入 url=" + url);
            }
            return false;
        }
        try {
            boolean ok = video.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("Video数据表  插入成功 url=" + url);
                } else {
                    debugLog.e("Video数据表  插入失败 url=" + url, null);
                }
            }
            return ok;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  插入(按url去重)异常", e);
            return false;
        }
    }

    // ==================== 删除 ====================

    /**
     * 删除标题匹配的记录
     * @param title 标题（精确匹配）
     * @return 实际删除行数；无匹配返回 0；异常返回 0
     * 日志：
     * - Video数据表  按标题删除 行数=x title=xxx
     * - 异常：Video数据表  按标题删除异常
     */
    public static int deleteByTitle(String title) {
        String trimmed = safeTrim(title);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("Video数据表  按标题删除跳过：title为空");
            return 0;
        }
        try {
            int rows = LitePal.deleteAll(Video.class, "title = ?", trimmed);
            if (isLogEnabled()) {
                debugLog.d("Video数据表  按标题删除 行数=" + rows + " title=" + trimmed);
            }
            return rows;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  按标题删除异常", e);
            return 0;
        }
    }

    /**
     * 删除 url 匹配的记录
     * @param url url（精确匹配）
     * @return 实际删除行数；无匹配返回 0；异常返回 0
     * 日志：
     * - Video数据表  按url删除 行数=x url=xxx
     * - 异常：Video数据表  按url删除异常
     */
    public static int deleteByUrl(String url) {
        String trimmed = safeTrim(url);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("Video数据表  按url删除跳过：url为空");
            return 0;
        }
        try {
            int rows = LitePal.deleteAll(Video.class, "url = ?", trimmed);
            if (isLogEnabled()) {
                debugLog.d("Video数据表  按url删除 行数=" + rows + " url=" + trimmed);
            }
            return rows;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("Video数据表  按url删除异常", e);
            return 0;
        }
    }
}