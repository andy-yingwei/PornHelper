package com.example.pornhelper.studio;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;

import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.pornhelper.R;
import com.example.pornhelper.helper.ResHelper;

/**
 * ============================================================
 * StudioConfig
 * ============================================================
 * 用于配置 {@link StudioAdapter} 的视觉样式与行为参数：
 *   - 采用 Builder 模式构建，支持链式调用与 copyFrom 拷贝
 *   - 所有尺寸参数统一使用 dp / sp 逻辑单位
 *   - 提供 {@link #defaultConfig(Context)}（深色主题：黑底白字）
 *   - 配置对象不可变（14 个字段全 final），可跨 Adapter 复用

 * 配置分类：
 *   - 卡片：backgroundColor, backgroundRadius
 *   - 封面：coverHeight, coverRoundRadius, coverPlaceholder, coverError
 *   - 标题：nameTextSize, nameTextColor
 *   - 信息：infoTextSize, infoTextColor
 *   - 收藏：favoriteIconSize, favoriteIcon
 *   - 缓存：skipMemoryCache, diskCacheStrategy

 * 使用范例：
 * <pre>
 * // 1. 使用默认配置（深色主题）
 * StudioConfig config = StudioConfig.defaultConfig(context);
 *
 * // 2. 自定义配置（链式 Builder）
 * StudioConfig customConfig = new StudioConfig.Builder()
 *         .backgroundColor(Color.WHITE)
 *         .backgroundRadius(8)
 *         .coverHeight(200)
 *         .coverRoundRadius(6)
 *         .coverPlaceholder(R.drawable.placeholder_video)
 *         .coverError(R.drawable.placeholder_video)
 *         .skipMemoryCache(false)
 *         .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
 *         .nameTextSize(16)
 *         .nameTextColor(Color.BLACK)
 *         .infoTextSize(12)
 *         .infoTextColor(Color.GRAY)
 *         .favoriteIconSize(40)
 *         .favoriteIcon(R.drawable.ic_star_fill)
 *         .build();
 *
 * // 3. 基于已有配置修改（拷贝 + 覆盖；字段是 final，不能直接赋值）
 * StudioConfig modifiedConfig = new StudioConfig.Builder()
 *         .copyFrom(config)
 *         .coverHeight(260)
 *         .nameTextSize(20)
 *         .build();
 *
 * // 4. 应用到 Adapter
 * StudioAdapter adapter = new StudioAdapter(list, customConfig);
 * recyclerView.setAdapter(adapter);
 * </pre>
 *
 * 注意事项：
 *   - 配置对象创建后不可修改，需通过 copyFrom() + build() 派生新配置
 *   - 尺寸单位均为 dp / sp，Adapter 内部会自行转换为 px
 *   - defaultConfig(Context) 依赖 ResHelper.getColor(ctx, R.color.xxx)，
 *     请确保资源存在
 *   - Glide 缓存策略仅对封面加载生效；AES 路由库兜底为 NONE，不读此字段
 */
public final class StudioConfig {

    /* ===================== 卡片 ===================== */
    /** 卡片背景色（@ColorInt） */
    @ColorInt
    public final int backgroundColor;

    /** 卡片圆角，单位 dp */
    public final int backgroundRadius;

    /* ===================== 封面 ===================== */
    /** 封面高度，单位 dp */
    public final int coverHeight;

    /** 封面圆角，单位 dp */
    public final int coverRoundRadius;

    /** 占位图（@DrawableRes） */
    @DrawableRes
    public final int coverPlaceholder;

    /** 错误图（@DrawableRes） */
    @DrawableRes
    public final int coverError;

    /** 是否跳过内存缓存 */
    public final boolean skipMemoryCache;

    /** Glide 磁盘缓存策略 */
    public final DiskCacheStrategy diskCacheStrategy;

    /* ===================== 标题 ===================== */
    /** 标题文字大小，单位 sp */
    public final int nameTextSize;

    /** 标题文字颜色（@ColorInt） */
    @ColorInt
    public final int nameTextColor;

    /* ===================== 信息 ===================== */
    /** 信息行文字大小，单位 sp */
    public final int infoTextSize;

    /** 信息行文字颜色（@ColorInt） */
    @ColorInt
    public final int infoTextColor;

    /* ===================== 收藏 ===================== */
    /** 收藏图标宽高，单位 dp */
    public final int favoriteIconSize;

    /** 收藏图标（@DrawableRes） */
    @DrawableRes
    public final int favoriteIcon;

    /* =========================================================
     * 私有构造
     * ========================================================= */
    private StudioConfig(Builder b) {
        this.backgroundColor = b.backgroundColor;
        this.backgroundRadius = b.backgroundRadius;

        this.coverHeight = b.coverHeight;
        this.coverRoundRadius = b.coverRoundRadius;
        this.coverPlaceholder = b.coverPlaceholder;
        this.coverError = b.coverError;
        this.skipMemoryCache = b.skipMemoryCache;
        this.diskCacheStrategy = b.diskCacheStrategy;

        this.nameTextSize = b.nameTextSize;
        this.nameTextColor = b.nameTextColor;

        this.infoTextSize = b.infoTextSize;
        this.infoTextColor = b.infoTextColor;

        this.favoriteIconSize = b.favoriteIconSize;
        this.favoriteIcon = b.favoriteIcon;
    }

    /* =========================================================
     * 默认配置（深色主题：黑底白字）
     *
     * [保留完整链式] 3 个颜色走 Context 资源，与 Builder 字段初始值
     * （硬编码 0xFFFFFFFF / 0xFF000000）不同，不能简化成
     * new Builder().build()。
     * ========================================================= */
    public static StudioConfig defaultConfig(Context ctx) {
        return new Builder()
                /* 卡片 */
                .backgroundColor(ResHelper.getColor(ctx, R.color.black))
                .backgroundRadius(0)

                /* 封面 */
                .coverHeight(180)
                .coverRoundRadius(0)
                .coverPlaceholder(R.drawable.placeholder_video)
                .coverError(R.drawable.placeholder_video)
                .skipMemoryCache(false)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)

                /* 标题 */
                .nameTextSize(16)
                .nameTextColor(ResHelper.getColor(ctx, R.color.white))

                /* 信息 */
                .infoTextSize(12)
                .infoTextColor(ResHelper.getColor(ctx, R.color.white))

                /* 收藏 */
                .favoriteIconSize(20)
                .favoriteIcon(R.drawable.ic_star_fill)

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
        private int coverHeight = 180;
        private int coverRoundRadius = 0;
        private int coverPlaceholder = R.drawable.placeholder_video;
        private int coverError = R.drawable.placeholder_video;
        private boolean skipMemoryCache = false;
        private DiskCacheStrategy diskCacheStrategy = DiskCacheStrategy.AUTOMATIC;

        /* 标题 */
        private int nameTextSize = 16;
        private int nameTextColor = 0xFF000000;

        /* 信息 */
        private int infoTextSize = 12;
        private int infoTextColor = 0xFF000000;

        /* 收藏 */
        private int favoriteIconSize = 20;
        private int favoriteIcon = R.drawable.ic_star_fill;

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
            this.coverPlaceholder = (res == 0) ? R.drawable.placeholder_video : res;
            return this;
        }

        public Builder coverError(@DrawableRes int res) {
            this.coverError = (res == 0) ? R.drawable.placeholder_video : res;
            return this;
        }

        public Builder skipMemoryCache(boolean skip) {
            this.skipMemoryCache = skip;
            return this;
        }

        public Builder diskCacheStrategy(DiskCacheStrategy strategy) {
            this.diskCacheStrategy = (strategy == null) ? DiskCacheStrategy.AUTOMATIC : strategy;
            return this;
        }

        /* -------- 标题 -------- */
        public Builder nameTextSize(int sp) {
            this.nameTextSize = sp;
            return this;
        }

        public Builder nameTextColor(@ColorInt int color) {
            this.nameTextColor = color;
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

        /* -------- 收藏 -------- */
        public Builder favoriteIconSize(int dp) {
            this.favoriteIconSize = dp;
            return this;
        }

        public Builder favoriteIcon(@DrawableRes int res) {
            this.favoriteIcon = res;
            return this;
        }

        /* -------- 拷贝 -------- */
        public Builder copyFrom(StudioConfig old) {
            if (old == null) return this;

            this.backgroundColor = old.backgroundColor;
            this.backgroundRadius = old.backgroundRadius;

            this.coverHeight = old.coverHeight;
            this.coverRoundRadius = old.coverRoundRadius;
            this.coverPlaceholder = old.coverPlaceholder;
            this.coverError = old.coverError;
            this.skipMemoryCache = old.skipMemoryCache;
            this.diskCacheStrategy = old.diskCacheStrategy;

            this.nameTextSize = old.nameTextSize;
            this.nameTextColor = old.nameTextColor;

            this.infoTextSize = old.infoTextSize;
            this.infoTextColor = old.infoTextColor;

            this.favoriteIconSize = old.favoriteIconSize;
            this.favoriteIcon = old.favoriteIcon;

            return this;
        }

        /* -------- 构建 -------- */
        public StudioConfig build() {
            return new StudioConfig(this);
        }
    }
}

