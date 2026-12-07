package com.example.pornhelper.actor;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;

import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.pornhelper.R;
import com.example.pornhelper.helper.ResHelper;

/**
 * ActorLiteConfig —— ActorLiteAdapter 的配置类（Builder 模式）。
 * 控制卡片、头像、文字、收藏图标、Glide 策略；默认暗色主题；支持 copyFrom。

 * <pre>
 * List&lt;ActorLite&gt; list = new ArrayList&lt;&gt;();
 * ActorLiteConfig config = ActorLiteConfig.defaultConfig(context);
 * ActorLiteAdapter adapter = new ActorLiteAdapter(list, config);
 * recyclerView.setAdapter(adapter);
 * </pre>
 * 字段、默认值、defaultConfig、Builder 全部方法、copyFrom 逐行未改。
 */
public final class ActorLiteConfig {

    @ColorInt
    public final int backgroundColor;

    public final int backgroundRadius;

    public final int avatarHeight;

    public final int avatarRoundRadius;

    @DrawableRes
    public final int avatarPlaceholder;

    @DrawableRes
    public final int avatarError;

    public final int nameTextSize;

    @ColorInt
    public final int nameTextColor;

    public final int infoTextSize;

    @ColorInt
    public final int infoTextColor;

    public final int favoriteIconSize;

    @DrawableRes
    public final int favoriteIcon;

    public final boolean skipMemoryCache;

    public final DiskCacheStrategy diskCacheStrategy;

    private ActorLiteConfig(Builder b) {
        this.backgroundColor = b.backgroundColor;
        this.backgroundRadius = b.backgroundRadius;

        this.avatarHeight = b.avatarHeight;
        this.avatarRoundRadius = b.avatarRoundRadius;
        this.avatarPlaceholder = b.avatarPlaceholder;
        this.avatarError = b.avatarError;

        this.nameTextSize = b.nameTextSize;
        this.nameTextColor = b.nameTextColor;
        this.infoTextSize = b.infoTextSize;
        this.infoTextColor = b.infoTextColor;

        this.favoriteIconSize = b.favoriteIconSize;
        this.favoriteIcon = b.favoriteIcon;

        this.skipMemoryCache = b.skipMemoryCache;
        this.diskCacheStrategy = b.diskCacheStrategy;
    }

    public static ActorLiteConfig defaultConfig(Context ctx) {
        return new Builder()

                .backgroundColor(ResHelper.getColor(ctx, R.color.black))
                .backgroundRadius(0)

                .avatarHeight(170)
                .avatarRoundRadius(0)
                .avatarPlaceholder(R.drawable.placeholder_actor)
                .avatarError(R.drawable.placeholder_actor)

                .nameTextSize(16)
                .nameTextColor(ResHelper.getColor(ctx, R.color.white))

                .infoTextSize(12)
                .infoTextColor(ResHelper.getColor(ctx, R.color.white))

                .favoriteIconSize(20)
                .favoriteIcon(R.drawable.ic_star_fill)

                .skipMemoryCache(true)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)

                .build();
    }

    public static final class Builder {

        private int backgroundColor = 0xFFFFFFFF;
        private int backgroundRadius = 0;

        private int avatarHeight = 170;
        private int avatarRoundRadius = 0;
        private int avatarPlaceholder = R.drawable.placeholder_actor;
        private int avatarError = R.drawable.placeholder_actor;

        private int nameTextSize = 16;
        private int nameTextColor = 0xFF000000;
        private int infoTextSize = 12;
        private int infoTextColor = 0xFF000000;

        private int favoriteIconSize = 20;
        private int favoriteIcon = R.drawable.ic_star_fill;

        private boolean skipMemoryCache = true;
        private DiskCacheStrategy diskCacheStrategy = DiskCacheStrategy.AUTOMATIC;

        public Builder backgroundColor(@ColorInt int color) {
            this.backgroundColor = color;
            return this;
        }

        public Builder backgroundRadius(int dp) {
            this.backgroundRadius = dp;
            return this;
        }

        public Builder avatarHeight(int dp) {
            this.avatarHeight = dp;
            return this;
        }

        public Builder avatarRoundRadius(int dp) {
            this.avatarRoundRadius = dp;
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

        public Builder nameTextSize(int sp) {
            this.nameTextSize = sp;
            return this;
        }

        public Builder nameTextColor(@ColorInt int color) {
            this.nameTextColor = color;
            return this;
        }

        public Builder infoTextSize(int sp) {
            this.infoTextSize = sp;
            return this;
        }

        public Builder infoTextColor(@ColorInt int color) {
            this.infoTextColor = color;
            return this;
        }

        public Builder favoriteIconSize(int dp) {
            this.favoriteIconSize = dp;
            return this;
        }

        public Builder favoriteIcon(@DrawableRes int res) {
            this.favoriteIcon = res;
            return this;
        }

        public Builder skipMemoryCache(boolean skip) {
            this.skipMemoryCache = skip;
            return this;
        }

        public Builder diskCacheStrategy(DiskCacheStrategy strategy) {
            this.diskCacheStrategy = strategy;
            return this;
        }

        public Builder copyFrom(ActorLiteConfig old) {
            if (old == null) return this;

            this.backgroundColor = old.backgroundColor;
            this.backgroundRadius = old.backgroundRadius;

            this.avatarHeight = old.avatarHeight;
            this.avatarRoundRadius = old.avatarRoundRadius;
            this.avatarPlaceholder = old.avatarPlaceholder;
            this.avatarError = old.avatarError;

            this.nameTextSize = old.nameTextSize;
            this.nameTextColor = old.nameTextColor;
            this.infoTextSize = old.infoTextSize;
            this.infoTextColor = old.infoTextColor;

            this.favoriteIconSize = old.favoriteIconSize;
            this.favoriteIcon = old.favoriteIcon;

            this.skipMemoryCache = old.skipMemoryCache;
            this.diskCacheStrategy = old.diskCacheStrategy;

            return this;
        }

        public ActorLiteConfig build() {
            return new ActorLiteConfig(this);
        }
    }
}