package com.example.pornhelper.tag;

import androidx.annotation.ColorInt;

/**
 * Tag UI 配置（样式严格对齐 PlaySourceConfig）

 * [不改] 本类字段全是 @ColorInt int 与 dp/sp int，没有 @DrawableRes、
 *   没有 DiskCacheStrategy，前几批 Config 补的 0 / null 兜底在这里不适用；
 *   本类原本也没有 copyFrom，不擅自新增（会扩大 public API）。
 *   其余私有构造、全部 Builder 方法、build 逐行未改。

 * 使用范例：
 * <pre>
 * // 1. 默认配置
 * TagConfig cfg = TagConfig.defaultConfig();
 *
 * // 2. 自定义配置
 * TagConfig custom = new TagConfig.Builder()
 *         .itemBackground(0xFF000000)
 *         .itemCornerRadius(0)
 *         .textColor(0xFF938F99)
 *         .textSize(12)
 *         .strokeColors(0xFF938F99)
 *         .strokeWidth(1)
 *         .build();
 * </pre>
 */
public final class TagConfig {

    /* ===================== CardView 容器 ===================== */
    /** CardView 背景色（@ColorInt） */
    @ColorInt
    public final int itemBackground;

    /** CardView 圆角，单位 dp */
    public final int itemCornerRadius;

    /* ===================== 文字 ===================== */
    /** 文字颜色（@ColorInt） */
    @ColorInt
    public final int textColor;

    /** 文字大小，单位 sp */
    public final int textSize;

    /* ===================== 描边（GradientDrawable） ===================== */
    /** 描边颜色（@ColorInt） */
    @ColorInt
    public final int strokeColors;

    /** 描边宽度，单位 dp */
    public final int strokeWidth;

    private TagConfig(Builder b) {
        this.itemBackground = b.itemBackground;
        this.itemCornerRadius = b.itemCornerRadius;

        this.textColor = b.textColor;
        this.textSize = b.textSize;

        this.strokeColors = b.strokeColors;
        this.strokeWidth = b.strokeWidth;
    }

    /* =========================================================
     * 默认配置
     * ========================================================= */
    public static TagConfig defaultConfig() {
        // 默认值统一由 Builder 的字段初始化提供，避免两处重复定义
        return new Builder().build();
    }

    /* =========================================================
     * Builder
     * ========================================================= */
    public static final class Builder {

        private int itemBackground = 0xFF000000;
        private int itemCornerRadius = 0;

        private int textColor = 0xFF938F99;
        private int textSize = 12;

        private int strokeColors = 0xFF938F99;
        private int strokeWidth = 1;

        /* -------- Card -------- */
        public Builder itemBackground(@ColorInt int c) {
            this.itemBackground = c;
            return this;
        }

        public Builder itemCornerRadius(int dp) {
            this.itemCornerRadius = dp;
            return this;
        }

        /* -------- 文字 -------- */
        public Builder textColor(@ColorInt int c) {
            this.textColor = c;
            return this;
        }

        public Builder textSize(int sp) {
            this.textSize = sp;
            return this;
        }

        /* -------- 描边 -------- */
        public Builder strokeColors(@ColorInt int c) {
            this.strokeColors = c;
            return this;
        }

        public Builder strokeWidth(int dp) {
            this.strokeWidth = dp;
            return this;
        }

        /* -------- 构建 -------- */
        public TagConfig build() {
            return new TagConfig(this);
        }
    }
}
