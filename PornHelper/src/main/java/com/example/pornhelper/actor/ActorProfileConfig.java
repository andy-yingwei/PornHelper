package com.example.pornhelper.actor;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;

import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.pornhelper.R;
import com.example.pornhelper.helper.ResHelper;

/**
 * ActorProfileConfig —— Actor 详情页样式配置（Builder 模式，字段全 final）。
 * 尺寸 / 圆角用 dp，字号用 sp，颜色用 @ColorInt，图片用 @DrawableRes，
 * 颜色读取统一用 ResHelper.getColor(ctx, R.color.xxx)。
 */
public final class ActorProfileConfig {

    @ColorInt
    public final int background;

    public final int avatarSize;

    public final int avatarRadius;

    @DrawableRes
    public final int avatarPlaceholder;

    @DrawableRes
    public final int avatarError;

    public final boolean skipMemoryCache;

    public final DiskCacheStrategy diskCacheStrategy;

    public final float nameTextSize;

    @ColorInt
    public final int nameTextColor;

    public final int arrowSize;

    @DrawableRes
    public final int arrowCollapsed;

    @DrawableRes
    public final int arrowExpanded;

    @ColorInt
    public final int arrowColor;

    public final float infoTextSize;

    @ColorInt
    public final int infoTextColor;

    public final float favTextSize;

    @ColorInt
    public final int favTextColor;

    @ColorInt
    public final int favTextColorActive;

    @ColorInt
    public final int favStroke;

    @ColorInt
    public final int favStrokeActive;

    @ColorInt
    public final int favBackground;

    @ColorInt
    public final int favBackgroundActive;

    public final int favStrokeWidth;

    public final int favCornerRadius;

    public final String favAddText;

    public final String favRemoveText;

    private ActorProfileConfig(Builder b) {
        this.background = b.background;

        this.avatarSize = b.avatarSize;
        this.avatarRadius = b.avatarRadius;
        this.avatarPlaceholder = b.avatarPlaceholder;
        this.avatarError = b.avatarError;
        this.skipMemoryCache = b.skipMemoryCache;
        this.diskCacheStrategy = b.diskCacheStrategy;

        this.nameTextSize = b.nameTextSize;
        this.nameTextColor = b.nameTextColor;

        this.arrowSize = b.arrowSize;
        this.arrowCollapsed = b.arrowCollapsed;
        this.arrowExpanded = b.arrowExpanded;
        this.arrowColor = b.arrowColor;

        this.infoTextSize = b.infoTextSize;
        this.infoTextColor = b.infoTextColor;

        this.favTextSize = b.favTextSize;
        this.favTextColor = b.favTextColor;
        this.favTextColorActive = b.favTextColorActive;
        this.favStroke = b.favStroke;
        this.favStrokeActive = b.favStrokeActive;
        this.favBackground = b.favBackground;
        this.favBackgroundActive = b.favBackgroundActive;
        this.favStrokeWidth = b.favStrokeWidth;
        this.favCornerRadius = b.favCornerRadius;
        this.favAddText = b.favAddText;
        this.favRemoveText = b.favRemoveText;
    }

    public static ActorProfileConfig defaultConfig(Context ctx) {
        return new Builder()

                .background(ResHelper.getColor(ctx, R.color.black))

                .avatarSize(150)
                .avatarRadius(0)
                .avatarPlaceholder(R.drawable.placeholder_actor)
                .avatarError(R.drawable.placeholder_actor)
                .skipMemoryCache(true)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)

                .nameTextSize(16)
                .nameTextColor(ResHelper.getColor(ctx, R.color.white))

                .arrowSize(24)
                .arrowCollapsed(R.drawable.ic_arrow_down)
                .arrowExpanded(R.drawable.ic_arrow_up)
                .arrowColor(ResHelper.getColor(ctx, R.color.white))

                .infoTextSize(12)
                .infoTextColor(ResHelper.getColor(ctx, R.color.white))

                .favTextSize(14)
                .favTextColor(ResHelper.getColor(ctx, R.color.red))
                .favTextColorActive(ResHelper.getColor(ctx, R.color.white))
                .favStroke(ResHelper.getColor(ctx, R.color.red))
                .favStrokeActive(ResHelper.getColor(ctx, R.color.red))
                .favBackground(ResHelper.getColor(ctx, R.color.white))
                .favBackgroundActive(ResHelper.getColor(ctx, R.color.red))
                .favStrokeWidth(1)
                .favCornerRadius(10)
                .favAddText("添加收藏")
                .favRemoveText("取消收藏")

                .build();
    }

    public boolean isAvatarRounded() {
        return avatarRadius > 0;
    }

    public static final class Builder {

        @ColorInt
        private int background = 0xFF000000;

        private int avatarSize = 150;
        private int avatarRadius = 0;
        @DrawableRes
        private int avatarPlaceholder = R.drawable.placeholder_actor;
        @DrawableRes
        private int avatarError = R.drawable.placeholder_actor;
        private boolean skipMemoryCache = true;
        private DiskCacheStrategy diskCacheStrategy = DiskCacheStrategy.AUTOMATIC;

        private float nameTextSize = 16f;
        @ColorInt
        private int nameTextColor = 0xFFFFFFFF;

        private int arrowSize = 24;
        @DrawableRes
        private int arrowCollapsed = R.drawable.ic_arrow_down;
        @DrawableRes
        private int arrowExpanded = R.drawable.ic_arrow_up;
        @ColorInt
        private int arrowColor = 0xFFFFFFFF;

        private float infoTextSize = 12f;
        @ColorInt
        private int infoTextColor = 0xFFFFFFFF;

        private float favTextSize = 14f;
        @ColorInt
        private int favTextColor = 0xFFFF0000;
        @ColorInt
        private int favTextColorActive = 0xFFFFFFFF;
        @ColorInt
        private int favStroke = 0xFFFF0000;
        @ColorInt
        private int favStrokeActive = 0xFFFF0000;
        @ColorInt
        private int favBackground = 0xFFFFFFFF;
        @ColorInt
        private int favBackgroundActive = 0xFFFF0000;
        private int favStrokeWidth = 1;
        private int favCornerRadius = 10;
        private String favAddText = "添加收藏";
        private String favRemoveText = "取消收藏";

        public Builder background(@ColorInt int c) {
            this.background = c;
            return this;
        }

        public Builder avatarSize(int dp) {
            this.avatarSize = dp;
            return this;
        }

        public Builder avatarRadius(int dp) {
            this.avatarRadius = dp;
            return this;
        }

        public Builder avatarPlaceholder(@DrawableRes int res) {
            this.avatarPlaceholder = (res == 0) ? R.drawable.placeholder_actor : res;
            return this;
        }

        public Builder avatarError(@DrawableRes int res) {
            this.avatarError = (res == 0) ? R.drawable.placeholder_actor : res;
            return this;
        }

        public Builder skipMemoryCache(boolean v) {
            this.skipMemoryCache = v;
            return this;
        }

        public Builder diskCacheStrategy(DiskCacheStrategy strategy) {
            this.diskCacheStrategy = (strategy == null) ? DiskCacheStrategy.AUTOMATIC : strategy;
            return this;
        }

        public Builder nameTextSize(float sp) {
            this.nameTextSize = sp;
            return this;
        }

        public Builder nameTextColor(@ColorInt int c) {
            this.nameTextColor = c;
            return this;
        }

        public Builder arrowSize(int dp) {
            this.arrowSize = dp;
            return this;
        }

        public Builder arrowCollapsed(@DrawableRes int res) {
            this.arrowCollapsed = res;
            return this;
        }

        public Builder arrowExpanded(@DrawableRes int res) {
            this.arrowExpanded = res;
            return this;
        }

        public Builder arrowColor(@ColorInt int c) {
            this.arrowColor = c;
            return this;
        }

        public Builder infoTextSize(float sp) {
            this.infoTextSize = sp;
            return this;
        }

        public Builder infoTextColor(@ColorInt int c) {
            this.infoTextColor = c;
            return this;
        }

        public Builder favTextSize(float sp) {
            this.favTextSize = sp;
            return this;
        }

        public Builder favTextColor(@ColorInt int c) {
            this.favTextColor = c;
            return this;
        }

        public Builder favTextColorActive(@ColorInt int c) {
            this.favTextColorActive = c;
            return this;
        }

        public Builder favStroke(@ColorInt int c) {
            this.favStroke = c;
            return this;
        }

        public Builder favStrokeActive(@ColorInt int c) {
            this.favStrokeActive = c;
            return this;
        }

        public Builder favBackground(@ColorInt int c) {
            this.favBackground = c;
            return this;
        }

        public Builder favBackgroundActive(@ColorInt int c) {
            this.favBackgroundActive = c;
            return this;
        }

        public Builder favStrokeWidth(int dp) {
            this.favStrokeWidth = dp;
            return this;
        }

        public Builder favCornerRadius(int dp) {
            this.favCornerRadius = dp;
            return this;
        }

        public Builder favAddText(String text) {
            this.favAddText = text;
            return this;
        }

        public Builder favRemoveText(String text) {
            this.favRemoveText = text;
            return this;
        }

        public Builder copyFrom(ActorProfileConfig old) {
            if (old == null) return this;
            this.background = old.background;
            this.avatarSize = old.avatarSize;
            this.avatarRadius = old.avatarRadius;
            this.avatarPlaceholder = old.avatarPlaceholder;
            this.avatarError = old.avatarError;
            this.skipMemoryCache = old.skipMemoryCache;
            this.diskCacheStrategy = old.diskCacheStrategy;
            this.nameTextSize = old.nameTextSize;
            this.nameTextColor = old.nameTextColor;
            this.arrowSize = old.arrowSize;
            this.arrowCollapsed = old.arrowCollapsed;
            this.arrowExpanded = old.arrowExpanded;
            this.arrowColor = old.arrowColor;
            this.infoTextSize = old.infoTextSize;
            this.infoTextColor = old.infoTextColor;
            this.favTextSize = old.favTextSize;
            this.favTextColor = old.favTextColor;
            this.favTextColorActive = old.favTextColorActive;
            this.favStroke = old.favStroke;
            this.favStrokeActive = old.favStrokeActive;
            this.favBackground = old.favBackground;
            this.favBackgroundActive = old.favBackgroundActive;
            this.favStrokeWidth = old.favStrokeWidth;
            this.favCornerRadius = old.favCornerRadius;
            this.favAddText = old.favAddText;
            this.favRemoveText = old.favRemoveText;
            return this;
        }

        public ActorProfileConfig build() {
            return new ActorProfileConfig(this);
        }
    }
}
