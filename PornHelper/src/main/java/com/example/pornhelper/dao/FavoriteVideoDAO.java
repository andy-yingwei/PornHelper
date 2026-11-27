package com.example.pornhelper.dao;

import org.litepal.LitePal;

import com.example.pornhelper.table.FavoriteVideo;
import com.example.pornhelper.helper.DebugLog;

import java.util.List;
import java.util.ArrayList;

/**
 * FavoriteVideo 表 DAO
 * ======================
 * 日志规则：
 * ======================
 * 1. DebugLog 全局开关：DebugLog.enableLog()
 * 2. FavoriteVideoDAO 文件级开关：FavoriteVideoDAO.enableLog(tag)
 * 3. 两者都为 true 才打印
 * 4. 所有日志都走 DebugLog 的方法（d / e / w ...）
 * ======================
 * 返回约定：
 * ======================
 * boolean -> true=命中/成功, false=未命中/已存在/失败/异常
 * List    -> 查到的结果列表；异常或查不到返回空 ArrayList（不返回 null）
 * void    -> 删除操作无返回值
 */
public class FavoriteVideoDAO {

    // ==================== 日志控制 ====================

    private static final String DEFAULT_TAG = "FavoriteVideoDAO";
    private static DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private static boolean enabled = false;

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

    // ==================== 是否存在 ====================

    /**
     * 是否存在指定 url
     */
    public static boolean existsByUrl(String url) {
        String trimmed = safeTrim(url);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  按url判断存在性跳过：url为空");
            return false;
        }
        try {
            FavoriteVideo v = LitePal.where("url = ?", trimmed).findFirst(FavoriteVideo.class);
            if (v != null) {
                if (isLogEnabled()) debugLog.d("FavoriteVideo数据表  url存在 url=" + trimmed);
                return true;
            }
            if (isLogEnabled()) debugLog.d("FavoriteVideo数据表  url不存在 url=" + trimmed);
            return false;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  按url判断存在性异常", e);
            return false;
        }
    }

    /**
     * 是否存在指定标题
     */
    public static boolean existsByTitle(String title) {
        String trimmed = safeTrim(title);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  按标题判断存在性跳过：title为空");
            return false;
        }
        try {
            FavoriteVideo v = LitePal.where("title = ?", trimmed).findFirst(FavoriteVideo.class);
            if (v != null) {
                if (isLogEnabled()) debugLog.d("FavoriteVideo数据表  标题存在 title=" + trimmed);
                return true;
            }
            if (isLogEnabled()) debugLog.d("FavoriteVideo数据表  标题不存在 title=" + trimmed);
            return false;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  按标题判断存在性异常", e);
            return false;
        }
    }

    // ==================== 查询所有 ====================

    /**
     * 查询所有收藏视频
     */
    public static List<FavoriteVideo> findAll() {
        try {
            List<FavoriteVideo> list = LitePal.findAll(FavoriteVideo.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteVideo数据表  查询全部数量="
                        + (list != null ? list.size() : 0));
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  查询所有记录异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 模糊查询 ====================

    /**
     * 按标题模糊查询
     */
    public static List<FavoriteVideo> findByTitleLike(String keyword) {
        String trimmed = safeTrim(keyword);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  模糊查询跳过：keyword为空");
            return new ArrayList<>();
        }
        try {
            List<FavoriteVideo> list =
                    LitePal.where("title like ?", "%" + trimmed + "%").find(FavoriteVideo.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteVideo数据表  模糊查询标题 命中数量="
                        + (list != null ? list.size() : 0) + " keyword=" + trimmed);
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  模糊查询异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 插入（存在则跳过） ====================

    /**
     * 插入视频（标题已存在则跳过）
     *
     * @param video FavoriteVideo 对象（非 null）
     */
    public static void insertIfTitleNotExists(FavoriteVideo video) {
        if (video == null) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  插入跳过：video为null");
            return;
        }
        String title = safeTrim(video.getTitle());
        if (title == null || title.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  插入跳过：title为空");
            return;
        }
        video.setTitle(title);
        if (existsByTitle(title)) {
            if (isLogEnabled()) {
                debugLog.d("FavoriteVideo数据表  标题已存在跳过插入 title=" + title);
            }
            return;
        }
        try {
            boolean ok = video.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("FavoriteVideo数据表  插入成功 title=" + title);
                } else {
                    debugLog.e("FavoriteVideo数据表  插入失败 title=" + title, null);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  插入(按标题去重)异常", e);
        }
    }

    /**
     * 插入视频（url 已存在则跳过）
     */
    public static boolean insertIfUrlNotExists(FavoriteVideo video) {
        if (video == null) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  插入跳过：video为null");
            return false;
        }
        String url = safeTrim(video.getUrl());
        if (url == null || url.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  插入跳过：url为空");
            return false;
        }
        video.setUrl(url);
        if (existsByUrl(url)) {
            if (isLogEnabled()) {
                debugLog.d("FavoriteVideo数据表  url已存在跳过插入 url=" + url);
            }
            return false;
        }
        try {
            boolean ok = video.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("FavoriteVideo数据表  插入成功 url=" + url);
                } else {
                    debugLog.e("FavoriteVideo数据表  插入失败 url=" + url, null);
                }
            }
            return ok;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  插入(按url去重)异常", e);
            return false;
        }
    }

    // ==================== 删除 ====================

    /**
     * 按标题删除
     *
     * @param title 标题（精确匹配，自动 trim）
     */
    public static void deleteByTitle(String title) {
        String trimmed = safeTrim(title);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  按标题删除跳过：title为空");
            return;
        }
        try {
            int rows = LitePal.deleteAll(FavoriteVideo.class, "title = ?", trimmed);
            if (isLogEnabled()) {
                if (rows == 0) {
                    debugLog.e("FavoriteVideo数据表删除失败  未找到title=" + trimmed + "对应记录 ", null);
                } else {
                    debugLog.d("FavoriteVideo数据表删除成功  按标题=" + trimmed + "删除成功 行数=" + rows);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  按标题删除异常", e);
        }
    }

    /**
     * 按 url 删除
     */
    public static void deleteByUrl(String url) {
        String trimmed = safeTrim(url);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteVideo数据表  按url删除跳过：url为空");
            return;
        }
        try {
            int rows = LitePal.deleteAll(FavoriteVideo.class, "url = ?", trimmed);
            if (isLogEnabled()) {
                if (rows == 0) {
                    debugLog.e("FavoriteVideo数据表删除失败  未找到url=" + trimmed + "对应记录 ", null);
                } else {
                    debugLog.d("FavoriteVideo数据表删除成功  按url=" + trimmed + "删除成功 行数=" + rows);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteVideo数据表  按url删除异常", e);
        }
    }
}