package com.example.pornhelper.portrait;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;

import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.pornhelper.R;
import com.example.pornhelper.helper.ResHelper;

/**
 * ============================================================
 * PortraitLiteConfig
 * ============================================================
 * PortraitLiteAdapter 的配置类（Builder 模式）
 * 控制卡片样式、封面、文字、Glide 策略等全部 UI 与加载参数
 * 字段分组：
 *   - 卡片：backgroundColor / backgroundRadius
 *   - 封面：coverHeight / coverRoundRadius / coverPlaceholder / coverError
 *   - 文字：titleTextSize / titleTextColor / infoTextSize / infoTextColor
 *   - Glide：skipMemoryCache / diskCacheStrategy

 * 提供默认配置 defaultConfig(Context)，基于暗色主题
 * 支持 copyFrom(PortraitLiteConfig) 拷贝已有配置

 * 本类不含任何收藏相关配置
 * ============================================================
 * 使用范例
 * ============================================================

 * 1. 默认暗色主题配置：
 * <pre>
 * PortraitLiteConfig config = PortraitLiteConfig.defaultConfig(context);
 * </pre>
 *
 * 2. 自定义配置（Builder）：
 * <pre>
 * PortraitLiteConfig config = new PortraitLiteConfig.Builder()
 *         .backgroundColor(Color.parseColor("#1A1A1A"))
 *         .backgroundRadius(8)
 *         .coverHeight(200)
 *         .coverRoundRadius(12)
 *         .coverPlaceholder(R.drawable.placeholder_actor)
 *         .coverError(R.drawable.placeholder_actor)
 *         .titleTextSize(18)
 *         .titleTextColor(Color.WHITE)
 *         .infoTextSize(14)
 *         .infoTextColor(Color.LTGRAY)
 *         .skipMemoryCache(true)
 *         .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
 *         .build();
 * </pre>
 *
 * 3. 基于默认配置修改个别字段：
 * <pre>
 * PortraitLiteConfig config = PortraitLiteConfig.defaultConfig(context);
 * config = new PortraitLiteConfig.Builder()
 *         .copyFrom(config)
 *         .coverHeight(220)
 *         .titleTextSize(20)
 *         .build();
 * </pre>
 *
 * 4. 传入 Adapter 使用：
 * <pre>
 * PortraitLiteAdapter adapter = new PortraitLiteAdapter(list, config);
 * recyclerView.setAdapter(adapter);
 * </pre>
 *
 * @date 2026-11-27
 * ============================================================
 */
public final class PortraitLiteConfig {

    /* =========================================================
     * 卡片
     * ========================================================= */

    /** 卡片背景色（@ColorInt） */
    @ColorInt
    public final int backgroundColor;

    /** 卡片圆角，单位 dp */
    public final int backgroundRadius;

    /* =========================================================
     * 封面
     * ========================================================= */

    /** 封面高度，单位 dp */
    public final int coverHeight;

    /** 封面圆角，单位 dp */
    public final int coverRoundRadius;

    /** 封面占位图（@DrawableRes） */
    @DrawableRes
    public final int coverPlaceholder;

    /** 封面加载失败图（@DrawableRes） */
    @DrawableRes
    public final int coverError;

    /* =========================================================
     * 文字
     * ========================================================= */

    /** 标题文字大小，单位 sp */
    public final int titleTextSize;

    /** 标题文字颜色（@ColorInt） */
    @ColorInt
    public final int titleTextColor;

    /** 信息行文字大小，单位 sp */
    public final int infoTextSize;

    /** 信息行文字颜色（@ColorInt） */
    @ColorInt
    public final int infoTextColor;

    /* =========================================================
     * Glide
     * ========================================================= */

    /** 是否跳过内存缓存 */
    public final boolean skipMemoryCache;

    /** Glide 磁盘缓存策略 */
    public final DiskCacheStrategy diskCacheStrategy;

    /* =========================================================
     * 私有构造
     * ========================================================= */
    private PortraitLiteConfig(Builder b) {
        this.backgroundColor = b.backgroundColor;
        this.backgroundRadius = b.backgroundRadius;

        this.coverHeight = b.coverHeight;
        this.coverRoundRadius = b.coverRoundRadius;
        this.coverPlaceholder = b.coverPlaceholder;
        this.coverError = b.coverError;

        this.titleTextSize = b.titleTextSize;
        this.titleTextColor = b.titleTextColor;
        this.infoTextSize = b.infoTextSize;
        this.infoTextColor = b.infoTextColor;

        this.skipMemoryCache = b.skipMemoryCache;
        this.diskCacheStrategy = b.diskCacheStrategy;
    }

    /* =========================================================
     * 默认配置（暗色主题）
     *
     * [保留完整链式] 3 个颜色走 Context 资源，与 Builder 字段初始值
     * （硬编码）不同，不能简化成 new Builder().build()。
     * ========================================================= */
    public static PortraitLiteConfig defaultConfig(Context ctx) {
        return new Builder()

                /* 卡片 */
                .backgroundColor(ResHelper.getColor(ctx, R.color.black))
                .backgroundRadius(0)

                /* 封面 */
                .coverHeight(170)
                .coverRoundRadius(0)
                .coverPlaceholder(R.drawable.placeholder_actor)
                .coverError(R.drawable.placeholder_actor)

                /* 标题 */
                .titleTextSize(16)
                .titleTextColor(ResHelper.getColor(ctx, R.color.white))

                /* 信息 */
                .infoTextSize(12)
                .infoTextColor(ResHelper.getColor(ctx, R.color.white))

                /* Glide */
                .skipMemoryCache(true)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)

                .build();
    }

    /* =========================================================
     * Builder
     * ========================================================= */
    public static final class Builder {

        /* 卡片 */
        private int backgroundColor = 0xFFFFFFFF;
        private int backgroundRadius = 0;

        /* 封面 */
        private int coverHeight = 170;
        private int coverRoundRadius = 0;
        private int coverPlaceholder = R.drawable.placeholder_actor;
        private int coverError = R.drawable.placeholder_actor;

        /* 文字 */
        private int titleTextSize = 16;
        private int titleTextColor = 0xFF000000;
        private int infoTextSize = 12;
        private int infoTextColor = 0xFF000000;

        /* Glide */
        private boolean skipMemoryCache = true;
        private DiskCacheStrategy diskCacheStrategy = DiskCacheStrategy.AUTOMATIC;

        /* -------- 卡片 -------- */
        public Builder backgroundColor(@ColorInt int color) {
            this.backgroundColor = color;
            return this;
        }

        public Builder backgroundRadius(int dp) {
            this.backgroundRadius = dp;
            return this;
        }

        /* -------- 封面 -------- */
        public Builder coverHeight(int dp) {
            this.coverHeight = dp;
            return this;
        }

        public Builder coverRoundRadius(int dp) {
            this.coverRoundRadius = dp;
            return this;
        }

        public Builder coverPlaceholder(@DrawableRes int res) {
            this.coverPlaceholder = (res == 0) ? R.drawable.placeholder_actor : res;
            return this;
        }

        public Builder coverError(@DrawableRes int res) {
            this.coverError = (res == 0) ? R.drawable.placeholder_actor : res;
            return this;
        }

        /* -------- 标题 -------- */
        public Builder titleTextSize(int sp) {
            this.titleTextSize = sp;
            return this;
        }

        public Builder titleTextColor(@ColorInt int color) {
            this.titleTextColor = color;
            return this;
        }

        /* -------- 信息 -------- */
        public Builder infoTextSize(int sp) {
            this.infoTextSize = sp;
            return this;
        }

        public Builder infoTextColor(@ColorInt int color) {
            this.infoTextColor = color;
            return this;
        }

        /* -------- Glide -------- */
        public Builder skipMemoryCache(boolean skip) {
            this.skipMemoryCache = skip;
            return this;
        }

        public Builder diskCacheStrategy(DiskCacheStrategy strategy) {
            this.diskCacheStrategy = (strategy == null) ? DiskCacheStrategy.AUTOMATIC : strategy;
            return this;
        }

        /* -------- 拷贝 -------- */
        public Builder copyFrom(PortraitLiteConfig old) {
            if (old == null) return this;

            this.backgroundColor = old.backgroundColor;
            this.backgroundRadius = old.backgroundRadius;

            this.coverHeight = old.coverHeight;
            this.coverRoundRadius = old.coverRoundRadius;
            this.coverPlaceholder = old.coverPlaceholder;
            this.coverError = old.coverError;

            this.titleTextSize = old.titleTextSize;
            this.titleTextColor = old.titleTextColor;
            this.infoTextSize = old.infoTextSize;
            this.infoTextColor = old.infoTextColor;

            this.skipMemoryCache = old.skipMemoryCache;
            this.diskCacheStrategy = old.diskCacheStrategy;

            return this;
        }

        /* -------- 构建 -------- */
        public PortraitLiteConfig build() {
            return new PortraitLiteConfig(this);
        }
    }
}


