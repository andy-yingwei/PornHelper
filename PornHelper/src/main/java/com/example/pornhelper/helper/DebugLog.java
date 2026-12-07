package com.example.pornhelper.helper;

import android.util.Log;

/**
 * DebugLog —— 通用调试日志工具类。
 *
 * 全局总开关是 static（DebugLog.enableLog() / disableLog()），tag 是实例级；
 * 是否打印 = DebugLog.isLogEnabled() == true && 调用方 enabled && 主动调 d/w/e。
 *
 * [本次改动] e(msg, t) 在 t 非 null 时补打完整堆栈
 * （Log.getStackTraceString），避免三路加载异常经 LogCallback 转发后
 * 只剩一句 message，排错看不到 root cause 的调用链。
 */
public class DebugLog {

    private static boolean logEnabled = false;

    public static void enableLog() {
        logEnabled = true;
    }

    public static void disableLog() {
        logEnabled = false;
    }

    public static boolean isLogEnabled() {
        return logEnabled;
    }

    private final String tag;

    public DebugLog(String tag) {
        this.tag = (tag != null && !tag.trim().isEmpty()) ? tag : "DebugLog";
    }

    public void d(String msg) {
        if (!logEnabled) return;
        Log.d(tag, msg != null ? msg : "msg=null");
    }

    public void w(String msg) {
        if (!logEnabled) return;
        Log.w(tag, msg != null ? msg : "msg=null");
    }

    public void e(String msg, Throwable t) {
        if (!logEnabled) return;
        String base = (msg != null ? msg : "msg=null");
        if (t == null) {
            Log.e(tag, base + " 异常=null");
        } else {
            Log.e(tag, base + " 异常=" + t.getMessage()
                    + "\n" + Log.getStackTraceString(t));
        }
    }
}