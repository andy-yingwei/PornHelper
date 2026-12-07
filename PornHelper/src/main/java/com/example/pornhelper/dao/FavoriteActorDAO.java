package com.example.pornhelper.dao;

import org.litepal.LitePal;

import com.example.pornhelper.table.FavoriteActor;
import com.example.pornhelper.helper.DebugLog;

import java.util.List;
import java.util.ArrayList;

/**
 * FavoriteActor 表 DAO。

 * 日志需同时满足：DebugLog.isLogEnabled()（全局总闸）
 *                && FavoriteActorDAO.enabled（文件级开关）。
 * 返回约定：boolean → true=命中/成功；List → 查不到或异常返回空 ArrayList；
 *          int → 实际删除行数，异常返回 0。
 */
public class FavoriteActorDAO {

    // ==================== 日志控制 ====================

    private static final String DEFAULT_TAG = "FavoriteActorDAO";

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

    public static boolean existsByUrl(String url) {
        String trimmed = safeTrim(url);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteActor数据表  按url判断存在性跳过：url为空");
            return false;
        }
        try {
            FavoriteActor a = LitePal.where("url = ?", trimmed).findFirst(FavoriteActor.class);
            if (a != null) {
                if (isLogEnabled()) debugLog.d("FavoriteActor数据表  url存在 url=" + trimmed);
                return true;
            }
            if (isLogEnabled()) debugLog.d("FavoriteActor数据表  url不存在 url=" + trimmed);
            return false;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  按url判断存在性异常", e);
            return false;
        }
    }

    public static boolean existsByName(String name) {
        String trimmed = safeTrim(name);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteActor数据表  按姓名判断存在性跳过：name为空");
            return false;
        }
        try {
            FavoriteActor a = LitePal.where("name = ?", trimmed).findFirst(FavoriteActor.class);
            if (a != null) {
                if (isLogEnabled()) debugLog.d("FavoriteActor数据表  姓名存在 name=" + trimmed);
                return true;
            }
            if (isLogEnabled()) debugLog.d("FavoriteActor数据表  姓名不存在 name=" + trimmed);
            return false;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  按姓名判断存在性异常", e);
            return false;
        }
    }

    // ==================== 查询所有 ====================

    public static List<FavoriteActor> findAll() {
        try {
            List<FavoriteActor> list = LitePal.findAll(FavoriteActor.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteActor数据表  查询全部数量="
                        + (list != null ? list.size() : 0));
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  查询所有记录异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 模糊查询 ====================

    public static List<FavoriteActor> findByNameLike(String keyword) {
        String trimmed = safeTrim(keyword);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteActor数据表  模糊查询跳过：keyword为空");
            return new ArrayList<>();
        }
        try {
            List<FavoriteActor> list =
                    LitePal.where("name like ?", "%" + trimmed + "%").find(FavoriteActor.class);
            if (isLogEnabled()) {
                debugLog.d("FavoriteActor数据表  模糊查询姓名 命中数量="
                        + (list != null ? list.size() : 0) + " keyword=" + trimmed);
            }
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  模糊查询异常", e);
            return new ArrayList<>();
        }
    }

    // ==================== 插入（存在则跳过） ====================

    public static void insertIfNameNotExists(FavoriteActor actor) {
        if (actor == null) return;
        String name = safeTrim(actor.getName());
        if (name == null || name.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteActor数据表  插入跳过：name为空");
            return;
        }
        if (existsByName(name)) {
            if (isLogEnabled()) {
                debugLog.d("FavoriteActor数据表  姓名已存在跳过插入 name=" + name);
            }
            return;
        }
        try {
            actor.setName(name); // 统一 trim 后的值
            boolean ok = actor.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("FavoriteActor数据表  插入成功 name=" + name);
                } else {
                    debugLog.e("FavoriteActor数据表  插入失败 name=" + name, null);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  插入(按姓名去重)异常", e);
        }
    }

    public static boolean insertIfUrlNotExists(FavoriteActor actor) {
        if (actor == null) return false;
        if (existsByUrl(actor.getUrl())) {
            if (isLogEnabled()) {
                debugLog.d("FavoriteActor数据表  url已存在跳过插入 url=" + actor.getUrl());
            }
            return false;
        }
        try {
            boolean ok = actor.save();
            if (isLogEnabled()) {
                if (ok) {
                    debugLog.d("FavoriteActor数据表  插入成功 url=" + actor.getUrl());
                } else {
                    debugLog.e("FavoriteActor数据表  插入失败 url=" + actor.getUrl(), null);
                }
            }
            return ok;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  插入(按url去重)异常", e);
            return false;
        }
    }

    // ==================== 删除 ====================

    public static void deleteByName(String name) {
        String trimmed = safeTrim(name);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteActor数据表  按姓名删除跳过：name为空");
            return;
        }
        try {
            int rows = LitePal.deleteAll(FavoriteActor.class, "name = ?", trimmed);
            if (isLogEnabled()) {
                if (rows == 0) {
                    debugLog.e("FavoriteActor数据表删除失败  未找到name=" + trimmed + "对应记录 ", null);
                } else {
                    debugLog.d("FavoriteActor数据表删除成功  按姓名=" + trimmed + "删除成功 行数=" + rows);
                }
            }
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  按姓名删除异常", e);
        }
    }

    public static int deleteByUrl(String url) {
        String trimmed = safeTrim(url);
        if (trimmed == null || trimmed.isEmpty()) {
            if (isLogEnabled()) debugLog.w("FavoriteActor数据表  按url删除跳过：url为空");
            return 0;
        }
        try {
            int rows = LitePal.deleteAll(FavoriteActor.class, "url = ?", trimmed);
            if (isLogEnabled()) {
                if (rows == 0) {
                    debugLog.e("FavoriteActor数据表删除失败  未找到url=" + trimmed + "对应记录 ", null);
                } else {
                    debugLog.d("FavoriteActor数据表删除成功  按url=" + trimmed + "删除成功 行数=" + rows);
                }
            }
            return rows;
        } catch (Exception e) {
            if (isLogEnabled()) debugLog.e("FavoriteActor数据表  按url删除异常", e);
            return 0;
        }
    }
}