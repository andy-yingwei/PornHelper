package com.example.pornhelper.helper;

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.glidehelper.AesOption;
import com.example.glidehelper.ImageLoader;
import com.example.glidehelper.LoadExecutor;
import com.example.glidehelper.LoadOption;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TripleImageLoader —— 三路图片加载器（任意 Adapter / 自定义 View 复用）。

 * 判定（与 ActorLiteAdapter.loadAvatar 原逻辑逐条一致）：
 *   AES           !isEmpty(aesKey) && !isEmpty(aesIv)        ← AND
 *   Cookie/Header cookies 非空 || headers 非空                 ← OR
 *   普通          else
 * 三个 setter 互斥；url 空 → 空 url 行为（见 Config）；override 尺寸 → 分支判定；
 * 三路各自 try/catch → error 日志 + error 图。

 * [A2] 三路统一走 ImageLoader（生命周期锚点 Glide.with(imageView)、
 *      forList 兜底、圆角口径一致）。roundRadiusDp == 0 时不再有解码期
 *      CenterCrop，依赖裁剪的 ImageView 请在 XML 上加
 *      android:scaleType="centerCrop"。
 * [B2] AES 分支不设磁盘策略：LoadOption.diskCacheStrategy() 会置
 *      diskCacheStrategySet=true，跳过 LoadExecutor 里「解密明文不落盘」
 *      的 DiskCacheStrategy.NONE 兜底。普通 / Cookie-Header 路下载的是
 *      网络原始字节，保留 Config 策略。
 * [C2] 只依赖 glidehelper、Glide 的 DiskCacheStrategy、Android SDK、
 *      androidx.annotation；不 import 任何业务 Config / DebugLog / R。
 * [零添加] LoadExecutor.executeAesInternal() 第一行会调用
 *      AesModelLoader.install(...)，无需 AppGlideModule / annotationProcessor。
 */
public class TripleImageLoader {

    private static final String DEFAULT_TAG = "TripleImageLoader";

    public static final class Config {

        public int placeholderResId;

        public int errorResId;

        public int roundRadiusDp;

        public int overrideHeightDp;

        public int overrideSizeDp;

        public boolean hideViewWhenUrlEmpty = false;
        public boolean skipMemoryCache;

        @Nullable public DiskCacheStrategy diskCacheStrategy = DiskCacheStrategy.AUTOMATIC;

        public Config placeholder(int resId) { this.placeholderResId = resId; return this; }
        public Config error(int resId) { this.errorResId = resId; return this; }
        public Config roundRadiusDp(int dp) { this.roundRadiusDp = dp; return this; }
        public Config overrideHeightDp(int dp) { this.overrideHeightDp = dp; return this; }
        public Config overrideSizeDp(int dp) { this.overrideSizeDp = dp; return this; }
        public Config hideViewWhenUrlEmpty(boolean hide) { this.hideViewWhenUrlEmpty = hide; return this; }
        public Config skipMemoryCache(boolean skip) { this.skipMemoryCache = skip; return this; }
        public Config diskCacheStrategy(@Nullable DiskCacheStrategy s) {
            this.diskCacheStrategy = s; return this;
        }
    }

    public interface LogCallback {
        void d(String msg);
        void w(String msg);
        void e(String msg, Throwable t);
    }

    @NonNull private Config config;

    private String aesKey;
    private String aesIv;
    private Map<String, String> cookies;
    private Map<String, String> headers;

    private boolean logEnabled;
    private String logTag = DEFAULT_TAG;
    @Nullable private LogCallback logCallback;

    public TripleImageLoader(@Nullable Config config) {
        this.config = config != null ? config : new Config();
    }

    public TripleImageLoader() {
        this(null);
    }

    public void setConfig(@NonNull Config config) {
        this.config = config;
    }

    @NonNull
    public Config getConfig() {
        return config;
    }

    public void enableLog(@Nullable String tag) {
        this.logEnabled = true;
        this.logTag = (tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG;
    }

    public void disableLog() {
        this.logEnabled = false;
    }

    public void setLogCallback(@Nullable LogCallback callback) {
        this.logCallback = callback;
    }

    private void logD(String msg) {
        if (!logEnabled) return;
        if (logCallback != null) { logCallback.d(msg); return; }
        Log.d(logTag, msg);
    }

    private void logW(String msg) {
        if (!logEnabled) return;
        if (logCallback != null) { logCallback.w(msg); return; }
        Log.w(logTag, msg);
    }

    private void logE(String msg, Throwable t) {
        if (!logEnabled) return;
        if (logCallback != null) { logCallback.e(msg, t); return; }
        Log.e(logTag, msg, t);
    }

    private static String posSuffix(int position) {
        return position >= 0 ? " 位置=" + position : "";
    }

    public void setAesKeyIv(String key, String iv) {
        this.aesKey = key;
        this.aesIv = iv;
        this.cookies = null;
        this.headers = null;
    }

    public void setCookiesHeaders(@Nullable Map<String, String> cookies,
                                  @Nullable Map<String, String> headers) {
        // 防御性拷贝：避免外部 Map 在之后被改动影响已决定的分支。
        this.cookies = (cookies == null || cookies.isEmpty())
                ? null : new LinkedHashMap<>(cookies);
        this.headers = (headers == null || headers.isEmpty())
                ? null : new LinkedHashMap<>(headers);
        this.aesKey = null;
        this.aesIv = null;
    }

    public void clearAuthParams() {
        this.aesKey = null;
        this.aesIv = null;
        this.cookies = null;
        this.headers = null;
    }

    public void clear(@NonNull ImageView imageView) {
        try {
            LoadExecutor.cancelAndClear(imageView);
        } catch (Exception ignored) {
        }
    }

    public void load(@NonNull Context ctx,
                     @NonNull ImageView imageView,
                     @Nullable String url,
                     int position) {

        if (TextUtils.isEmpty(url)) {
            // 复用场景：本次不 into，先取消上一次可能仍在跑的请求
            clear(imageView);
            if (config.hideViewWhenUrlEmpty) {
                imageView.setVisibility(View.GONE);
            } else {
                imageView.setVisibility(View.VISIBLE);
                int ph = config.placeholderResId != 0
                        ? config.placeholderResId : config.errorResId;
                if (ph != 0) imageView.setImageResource(ph);
            }
            logW("加载图像跳过(url无效)" + posSuffix(position));
            return;
        }

        imageView.setVisibility(View.VISIBLE);

        ViewGroup.LayoutParams lp = imageView.getLayoutParams();
        if (lp != null) {
            if (config.overrideSizeDp > 0) {
                int px = dp2px(ctx, config.overrideSizeDp);
                lp.width = px;
                lp.height = px;
                imageView.setLayoutParams(lp);
            } else if (config.overrideHeightDp > 0) {
                lp.height = dp2px(ctx, config.overrideHeightDp);
                imageView.setLayoutParams(lp);
            }
        }

        if (!TextUtils.isEmpty(aesKey) && !TextUtils.isEmpty(aesIv)) {
            logD("图像加载模式: AES" + posSuffix(position));
            try {
                // withDiskCache = false：见类注释 [B2]，明文不落盘
                LoadOption option = newOption(false);
                logD("  AES 明文不落盘（磁盘策略由库兜底为 NONE）");

                ImageLoader.with(ctx).loadAesBitmap(
                        url, imageView, option,
                        AesOption.create(aesKey, aesIv));
            } catch (Exception e) {
                logE("AES加载图像错误", e);
                applyError(imageView);
            }

        } else if ((cookies != null && !cookies.isEmpty())
                || (headers != null && !headers.isEmpty())) {
            logD("图像加载模式: Cookie/Header" + posSuffix(position));
            try {
                LoadOption option = newOption(true);

                if (cookies != null && !cookies.isEmpty()) {
                    option.addCookies(cookies);
                    logD("  添加 cookies: " + cookies.size() + " 条");
                }
                if (headers != null && !headers.isEmpty()) {
                    option.addHeaders(headers);
                    logD("  添加 headers: " + headers.size() + " 条");
                }

                ImageLoader.with(ctx).load(url, imageView, option);
            } catch (Exception e) {
                logE("Cookie/Header加载图像错误", e);
                applyError(imageView);
            }

        } else {
            logD("图像加载模式: 普通" + posSuffix(position));
            try {
                LoadOption option = newOption(true);
                ImageLoader.with(ctx).load(url, imageView, option);
            } catch (Exception e) {
                logE("普通加载图像错误", e);
                applyError(imageView);
            }
        }
    }

    public void load(@NonNull Context ctx,
                     @NonNull ImageView imageView,
                     @Nullable String url) {
        load(ctx, imageView, url, -1);
    }

    private LoadOption newOption(boolean withDiskCache) {
        LoadOption option = new LoadOption().forList();

        if (config.placeholderResId != 0) {
            option.placeholder(config.placeholderResId);
        }
        if (config.errorResId != 0) {
            option.error(config.errorResId);
        }
        option.round(config.roundRadiusDp);
        option.skipMemoryCache(config.skipMemoryCache);

        if (withDiskCache && config.diskCacheStrategy != null) {
            option.diskCacheStrategy(config.diskCacheStrategy);
        }
        return option;
    }

    private void applyError(@NonNull ImageView imageView) {
        // 0 不是合法 resId，setImageResource(0) 会抛 Resources.NotFoundException
        if (config.errorResId != 0) {
            imageView.setImageResource(config.errorResId);
        }
    }

    private int dp2px(@NonNull Context ctx, int dp) {
        return (int) (dp * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }
}

