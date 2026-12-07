package com.example.pornhelper.portrait;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;

import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.pornhelper.R;
import com.example.pornhelper.helper.ResHelper;

/**
 * ============================================================
 * PortraitImageConfig
 * ============================================================

 * PortraitImageAdapter 的配置类（Builder 模式）
 * 控制图片卡片样式、Glide 策略

 * 字段分组：
 *   - 卡片：backgroundColor / backgroundRadius
 *   - 图片：imageHeight / imageRoundRadius / imagePlaceholder / imageError
 *   - Glide：skipMemoryCache / diskCacheStrategy

 * 提供默认配置 defaultConfig(Context)，基于暗色主题
 * 支持 copyFrom(PortraitImageConfig) 拷贝已有配置
 * ============================================================
 * 使用范例
 * ============================================================
 * 1. 默认暗色主题配置：
 * <pre>
 * PortraitImageConfig config = PortraitImageConfig.defaultConfig(context);
 * </pre>
 *
 * 2. 自定义配置（Builder）：
 * <pre>
 * PortraitImageConfig config = new PortraitImageConfig.Builder()
 *         .backgroundColor(Color.parseColor("#1A1A1A"))
 *         .backgroundRadius(8)
 *         .imageHeight(300)
 *         .imageRoundRadius(6)
 *         .imagePlaceholder(R.drawable.placeholder_actor)
 *         .imageError(R.drawable.placeholder_actor)
 *         .skipMemoryCache(true)
 *         .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
 *         .build();
 * </pre>
 *
 * 3. 基于默认配置修改个别字段：
 * <pre>
 * PortraitImageConfig config = PortraitImageConfig.defaultConfig(context);
 * config = new PortraitImageConfig.Builder()
 *         .copyFrom(config)
 *         .imageHeight(320)
 *         .build();
 * </pre>
 *
 * @date 2026-11-27
 * ============================================================
 */
public final class PortraitImageConfig {

    /* =========================================================
     * 卡片
     * ========================================================= */

    /** 卡片背景色（@ColorInt） */
    @ColorInt
    public final int backgroundColor;

    /** 卡片圆角，单位 dp */
    public final int backgroundRadius;

    /* =========================================================
     * 图片
     * ========================================================= */

    /** 图片高度，单位 dp */
    public final int imageHeight;

    /** 图片圆角，单位 dp */
    public final int imageRoundRadius;

    /** 图片占位图（@DrawableRes） */
    @DrawableRes
    public final int imagePlaceholder;

    /** 图片加载失败图（@DrawableRes） */
    @DrawableRes
    public final int imageError;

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
    private PortraitImageConfig(Builder b) {
        this.backgroundColor = b.backgroundColor;
        this.backgroundRadius = b.backgroundRadius;

        this.imageHeight = b.imageHeight;
        this.imageRoundRadius = b.imageRoundRadius;
        this.imagePlaceholder = b.imagePlaceholder;
        this.imageError = b.imageError;

        this.skipMemoryCache = b.skipMemoryCache;
        this.diskCacheStrategy = b.diskCacheStrategy;
    }

    /* =========================================================
     * 默认配置（暗色主题）
     *
     * [保留完整链式] backgroundColor 走 Context 资源，与 Builder
     * 字段初始值（0xFFFFFFFF）不同，不能简化成 new Builder().build()。
     * ========================================================= */
    public static PortraitImageConfig defaultConfig(Context ctx) {
        return new Builder()

                /* 卡片 */
                .backgroundColor(ResHelper.getColor(ctx, R.color.black))
                .backgroundRadius(0)

                /* 图片 */
                .imageHeight(240)
                .imageRoundRadius(0)
                .imagePlaceholder(R.drawable.placeholder_actor)
                .imageError(R.drawable.placeholder_actor)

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

        /* 图片 */
        private int imageHeight = 240;
        private int imageRoundRadius = 0;
        private int imagePlaceholder = R.drawable.placeholder_actor;
        private int imageError = R.drawable.placeholder_actor;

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

        /* -------- 图片 -------- */
        public Builder imageHeight(int dp) {
            this.imageHeight = dp;
            return this;
        }

        public Builder imageRoundRadius(int dp) {
            this.imageRoundRadius = dp;
            return this;
        }

        public Builder imagePlaceholder(@DrawableRes int res) {
            this.imagePlaceholder = (res == 0) ? R.drawable.placeholder_actor : res;
            return this;
        }

        public Builder imageError(@DrawableRes int res) {
            this.imageError = (res == 0) ? R.drawable.placeholder_actor : res;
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
        public Builder copyFrom(PortraitImageConfig old) {
            if (old == null) return this;

            this.backgroundColor = old.backgroundColor;
            this.backgroundRadius = old.backgroundRadius;

            this.imageHeight = old.imageHeight;
            this.imageRoundRadius = old.imageRoundRadius;
            this.imagePlaceholder = old.imagePlaceholder;
            this.imageError = old.imageError;

            this.skipMemoryCache = old.skipMemoryCache;
            this.diskCacheStrategy = old.diskCacheStrategy;

            return this;
        }

        /* -------- 构建 -------- */
        public PortraitImageConfig build() {
            return new PortraitImageConfig(this);
        }
    }
}

