package com.example.pornhelper.shortVideo;

import android.graphics.Color;

/**
 * 短视频 Item 视图配置：不可变对象，唯一构造入口是 Builder。

 * 设计约定：
 *  1) 所有字段 public final —— 可读但不可改，杜绝「改了字段却不刷新」；
 *     换肤 / 运行时改外观一律走 ShortVideoFeedView.setConfig(newConfig)。
 *  2) 不引用任何宿主 App 的 R，图标资源默认 0，由宿主用 Builder 注入，
 *     因此本类可以原样发布成独立库。
 *  3) XML 只保留结构，颜色 / 字号 / 尺寸 / 图标 / 显隐 / 间距全部来自这里。
 *  4) toBuilder() 支持基于已有配置微调，多页面复用不必重抄 Builder 链。
 */
public final class ShortViewConfig {

    // ===== 封面模式常量：数值与 Media3 PlayerView.ARTWORK_DISPLAY_MODE_* 对齐 =====
    public static final int COVER_ARTWORK_OFF  = 0;
    public static final int COVER_ARTWORK_FIT  = 1;
    public static final int COVER_ARTWORK_FILL = 2;

    // ===== 右侧动作栏：整体开关 =====
    /** 整区显隐；false 时 5 个动作项全部不参与布局 */
    public final boolean showRightActions;

    // ===== 右侧动作栏：单项开关（GONE 语义，隐藏后下方自动顶上来） =====
    public final boolean showAvatar;
    public final boolean showLike;
    public final boolean showComment;
    public final boolean showFavorite;
    public final boolean showShare;

    // ===== 右侧图标资源：0 = 不注入（Adapter 跳过 setImageResource） =====
    public final int avatarIconRes;
    public final int likeIconRes;
    public final int likedIconRes;
    public final int commentIconRes;
    public final int favoriteIconRes;
    public final int favoritedIconRes;
    public final int shareIconRes;

    // ===== 尺寸 =====
    /** 头像边长 dp */
    public final int avatarSizeDp;
    /** 点赞/评论/收藏/分享图标边长 dp */
    public final int iconSizeDp;
    /** 相邻可见动作项之间的垂直间距 dp；第 1 个可见项恒为 0（关键：否则隐藏上方项会留白） */
    public final int rightActionSpacingDp;

    // ===== 左下信息区 =====
    public final boolean showLeftInfo;
    public final boolean showAuthorName;
    public final boolean showTitle;
    public final boolean showTags;
    /** 标签最多显示个数 */
    public final int maxTagsCount;

    // ===== 进度条总开关 =====
    public final boolean showProgressBar;

    // ===== 封面（走 PlayerView 内置 artwork 层，无平级 ImageView） =====
    /** true = 设置 defaultArtwork 并启用 artwork 层；false = ARTWORK_DISPLAY_MODE_OFF */
    public final boolean showCover;
    /** COVER_ARTWORK_OFF / FIT / FILL */
    public final int coverArtworkMode;
    /** coverUrl 为空或图片加载失败时的本地兜底 drawable，0 = 不兜底 */
    public final int coverPlaceholderRes;

    // ===== 进度条外观（供 VideoProgressView 使用） =====
    /** 已播放部分颜色 */
    public final int progressColor;
    /** 未播放细线颜色 */
    public final int progressTrackColor;
    /** 缓冲进度线颜色 */
    public final int progressBufferedColor;
    /** 视觉线高 dp（画出来的那条线） */
    public final int progressHeightDp;
    /** 触摸区高度 dp（progressHost 的高度），与视觉线高解耦 */
    public final int progressTouchHeightDp;
    /** 静止时 thumb 半径 dp，0 = 不显示 */
    public final int progressThumbRadiusDp;
    /** 拖动时 thumb 放大到的半径 dp */
    public final int progressScrubThumbRadiusDp;

    // ===== 进度条时长文字（显示在进度区上方右侧） =====
    /** 是否显示时长文字；false 时整行 GONE */
    public final boolean showDurationText;
    /** true = "当前时间 / 总时长"；false = 只显示总时长 */
    public final boolean durationShowCurrentTime;
    /** 时长文字颜色（@ColorInt） */
    public final int durationTextColor;
    /** 时长文字大小 sp */
    public final int durationTextSizeSp;
    /** 文字底边与进度区顶边的间距 dp */
    public final int durationTextMarginDp;
    /** 文字右侧留白 dp */
    public final int durationTextEndMarginDp;

    // ===== 文字样式 =====
    public final int authorTextColor;
    public final int authorTextSizeSp;
    public final int titleTextColor;
    public final int titleTextSizeSp;
    public final int tagsTextSizeSp;
    public final int tagsChipHeightDp;
    public final int tagsChipBackgroundColor;
    public final int tagsTextColor;
    /** 右侧计数文字（点赞/评论/收藏数）颜色，默认白色 —— 补齐 XML 清空后的样式来源 */
    public final int countTextColor;
    /** 右侧计数文字大小 sp，默认 12 */
    public final int countTextSizeSp;
    public final String defaultLikeText;
    public final String defaultCommentText;
    public final String defaultFavoriteText;

    // ===== 布局与遮罩 =====
    /** 左下信息区 / 右侧动作栏共用的底部留白 dp；进度区单独贴底 */
    public final int bottomInsetDp;
    public final boolean showGradientMask;
    /** 上下遮罩高度 dp */
    public final int gradientHeightDp;
    /** 顶部遮罩起始色（Adapter 用 GradientDrawable 生成，零 drawable 文件） */
    public final int gradientTopColor;
    /** 底部遮罩起始色 */
    public final int gradientBottomColor;

    // ===== 横屏全屏模式（图标资源由宿主注入，库不引用任何 R） =====
    /** 是否启用「横屏视频 → 全屏切换」；默认 true。enterIconRes=0 时能力自动静默关闭 */
    public final boolean enableOrientationFullscreen;
    /** 竖屏态按钮图标（进入横屏），0 = 不注入 → 整个能力静默关闭，不会出现文字按钮 */
    public final int fullscreenEnterIconRes;
    /** 横屏态按钮图标（退回竖屏），0 = 复用 enter 图标 */
    public final int fullscreenExitIconRes;
    /** 横屏 UI 自动隐藏延时 ms，默认 2000 */
    public final int fullscreenAutoHideMs;
    /** 横屏是否允许下滑退出，默认 true */
    public final boolean fullscreenSwipeToExit;
    /** 下滑退出阈值 dp，默认 120 */
    public final int fullscreenSwipeThresholdDp;
    /** 全屏按钮边长 dp，默认 40 */
    public final int fullscreenButtonSizeDp;
    /** 全屏按钮距边 dp，默认 16（顶部额外补 24dp 避开状态栏） */
    public final int fullscreenButtonMarginDp;
    /** 横屏是否隐藏状态栏，默认 true */
    public final boolean fullscreenHideStatusBar;

    private ShortViewConfig(Builder b) {
        this.showRightActions = b.showRightActions;
        this.showAvatar = b.showAvatar;
        this.showLike = b.showLike;
        this.showComment = b.showComment;
        this.showFavorite = b.showFavorite;
        this.showShare = b.showShare;
        this.avatarIconRes = b.avatarIconRes;
        this.likeIconRes = b.likeIconRes;
        this.likedIconRes = b.likedIconRes;
        this.commentIconRes = b.commentIconRes;
        this.favoriteIconRes = b.favoriteIconRes;
        this.favoritedIconRes = b.favoritedIconRes;
        this.shareIconRes = b.shareIconRes;
        this.avatarSizeDp = b.avatarSizeDp;
        this.iconSizeDp = b.iconSizeDp;
        this.rightActionSpacingDp = b.rightActionSpacingDp;
        this.showLeftInfo = b.showLeftInfo;
        this.showAuthorName = b.showAuthorName;
        this.showTitle = b.showTitle;
        this.showTags = b.showTags;
        this.maxTagsCount = b.maxTagsCount;
        this.showProgressBar = b.showProgressBar;
        this.showCover = b.showCover;
        this.coverArtworkMode = b.coverArtworkMode;
        this.coverPlaceholderRes = b.coverPlaceholderRes;
        this.progressColor = b.progressColor;
        this.progressTrackColor = b.progressTrackColor;
        this.progressBufferedColor = b.progressBufferedColor;
        this.progressHeightDp = b.progressHeightDp;
        this.progressTouchHeightDp = b.progressTouchHeightDp;
        this.progressThumbRadiusDp = b.progressThumbRadiusDp;
        this.progressScrubThumbRadiusDp = b.progressScrubThumbRadiusDp;
        this.showDurationText = b.showDurationText;
        this.durationShowCurrentTime = b.durationShowCurrentTime;
        this.durationTextColor = b.durationTextColor;
        this.durationTextSizeSp = b.durationTextSizeSp;
        this.durationTextMarginDp = b.durationTextMarginDp;
        this.durationTextEndMarginDp = b.durationTextEndMarginDp;
        this.authorTextColor = b.authorTextColor;
        this.authorTextSizeSp = b.authorTextSizeSp;
        this.titleTextColor = b.titleTextColor;
        this.titleTextSizeSp = b.titleTextSizeSp;
        this.tagsTextSizeSp = b.tagsTextSizeSp;
        this.tagsChipHeightDp = b.tagsChipHeightDp;
        this.tagsChipBackgroundColor = b.tagsChipBackgroundColor;
        this.tagsTextColor = b.tagsTextColor;
        this.countTextColor = b.countTextColor;
        this.countTextSizeSp = b.countTextSizeSp;
        this.defaultLikeText = b.defaultLikeText;
        this.defaultCommentText = b.defaultCommentText;
        this.defaultFavoriteText = b.defaultFavoriteText;
        this.bottomInsetDp = b.bottomInsetDp;
        this.showGradientMask = b.showGradientMask;
        this.gradientHeightDp = b.gradientHeightDp;
        this.gradientTopColor = b.gradientTopColor;
        this.gradientBottomColor = b.gradientBottomColor;
        this.enableOrientationFullscreen = b.enableOrientationFullscreen;
        this.fullscreenEnterIconRes = b.fullscreenEnterIconRes;
        this.fullscreenExitIconRes = b.fullscreenExitIconRes;
        this.fullscreenAutoHideMs = b.fullscreenAutoHideMs;
        this.fullscreenSwipeToExit = b.fullscreenSwipeToExit;
        this.fullscreenSwipeThresholdDp = b.fullscreenSwipeThresholdDp;
        this.fullscreenButtonSizeDp = b.fullscreenButtonSizeDp;
        this.fullscreenButtonMarginDp = b.fullscreenButtonMarginDp;
        this.fullscreenHideStatusBar = b.fullscreenHideStatusBar;
    }

    public static ShortViewConfig getDefault() {
        return new Builder().build();
    }

    /** 基于当前配置微调，例：cfg.toBuilder().setProgressColor(Color.RED).build() */
    public Builder toBuilder() {
        return new Builder(this);
    }

    // ==================== Builder ====================
    public static final class Builder {
        private boolean showRightActions = true;
        private boolean showAvatar = true;
        private boolean showLike = true;
        private boolean showComment = true;
        private boolean showFavorite = true;
        private boolean showShare = true;
        private int avatarIconRes = 0;
        private int likeIconRes = 0;
        private int likedIconRes = 0;
        private int commentIconRes = 0;
        private int favoriteIconRes = 0;
        private int favoritedIconRes = 0;
        private int shareIconRes = 0;
        private int avatarSizeDp = 45;
        private int iconSizeDp = 25;
        private int rightActionSpacingDp = 16;
        private boolean showLeftInfo = true;
        private boolean showAuthorName = true;
        private boolean showTitle = true;
        private boolean showTags = true;
        private int maxTagsCount = 6;
        private boolean showProgressBar = true;
        private boolean showCover = true;
        private int coverArtworkMode = COVER_ARTWORK_FILL;
        private int coverPlaceholderRes = 0;
        private int progressColor = Color.WHITE;
        private int progressTrackColor = Color.parseColor("#66FFFFFF");
        private int progressBufferedColor = Color.parseColor("#99FFFFFF");
        private int progressHeightDp = 3;
        private int progressTouchHeightDp = 36;
        private int progressThumbRadiusDp = 0;
        private int progressScrubThumbRadiusDp = 6;
        private boolean showDurationText = true;
        private boolean durationShowCurrentTime = true;
        private int durationTextColor = Color.WHITE;
        private int durationTextSizeSp = 12;
        private int durationTextMarginDp = 8;
        private int durationTextEndMarginDp = 16;
        private int authorTextColor = Color.WHITE;
        private int authorTextSizeSp = 16;
        private int titleTextColor = Color.WHITE;
        private int titleTextSizeSp = 14;
        private int tagsTextSizeSp = 11;
        private int tagsChipHeightDp = 24;
        private int tagsChipBackgroundColor = Color.parseColor("#9E9E9E");
        private int tagsTextColor = Color.BLACK;
        private int countTextColor = Color.WHITE;
        private int countTextSizeSp = 12;
        private String defaultLikeText = "0";
        private String defaultCommentText = "0";
        private String defaultFavoriteText = "0";
        private int bottomInsetDp = 80;
        private boolean showGradientMask = true;
        private int gradientHeightDp = 120;
        private int gradientTopColor = Color.parseColor("#66000000");
        private int gradientBottomColor = Color.parseColor("#99000000");
        private boolean enableOrientationFullscreen = true;
        private int fullscreenEnterIconRes = 0;
        private int fullscreenExitIconRes = 0;
        private int fullscreenAutoHideMs = 2000;
        private boolean fullscreenSwipeToExit = true;
        private int fullscreenSwipeThresholdDp = 120;
        private int fullscreenButtonSizeDp = 40;
        private int fullscreenButtonMarginDp = 16;
        private boolean fullscreenHideStatusBar = true;

        public Builder() {
        }

        private Builder(ShortViewConfig s) {
            this.showRightActions = s.showRightActions;
            this.showAvatar = s.showAvatar;
            this.showLike = s.showLike;
            this.showComment = s.showComment;
            this.showFavorite = s.showFavorite;
            this.showShare = s.showShare;
            this.avatarIconRes = s.avatarIconRes;
            this.likeIconRes = s.likeIconRes;
            this.likedIconRes = s.likedIconRes;
            this.commentIconRes = s.commentIconRes;
            this.favoriteIconRes = s.favoriteIconRes;
            this.favoritedIconRes = s.favoritedIconRes;
            this.shareIconRes = s.shareIconRes;
            this.avatarSizeDp = s.avatarSizeDp;
            this.iconSizeDp = s.iconSizeDp;
            this.rightActionSpacingDp = s.rightActionSpacingDp;
            this.showLeftInfo = s.showLeftInfo;
            this.showAuthorName = s.showAuthorName;
            this.showTitle = s.showTitle;
            this.showTags = s.showTags;
            this.maxTagsCount = s.maxTagsCount;
            this.showProgressBar = s.showProgressBar;
            this.showCover = s.showCover;
            this.coverArtworkMode = s.coverArtworkMode;
            this.coverPlaceholderRes = s.coverPlaceholderRes;
            this.progressColor = s.progressColor;
            this.progressTrackColor = s.progressTrackColor;
            this.progressBufferedColor = s.progressBufferedColor;
            this.progressHeightDp = s.progressHeightDp;
            this.progressTouchHeightDp = s.progressTouchHeightDp;
            this.progressThumbRadiusDp = s.progressThumbRadiusDp;
            this.progressScrubThumbRadiusDp = s.progressScrubThumbRadiusDp;
            this.showDurationText = s.showDurationText;
            this.durationShowCurrentTime = s.durationShowCurrentTime;
            this.durationTextColor = s.durationTextColor;
            this.durationTextSizeSp = s.durationTextSizeSp;
            this.durationTextMarginDp = s.durationTextMarginDp;
            this.durationTextEndMarginDp = s.durationTextEndMarginDp;
            this.authorTextColor = s.authorTextColor;
            this.authorTextSizeSp = s.authorTextSizeSp;
            this.titleTextColor = s.titleTextColor;
            this.titleTextSizeSp = s.titleTextSizeSp;
            this.tagsTextSizeSp = s.tagsTextSizeSp;
            this.tagsChipHeightDp = s.tagsChipHeightDp;
            this.tagsChipBackgroundColor = s.tagsChipBackgroundColor;
            this.tagsTextColor = s.tagsTextColor;
            this.countTextColor = s.countTextColor;
            this.countTextSizeSp = s.countTextSizeSp;
            this.defaultLikeText = s.defaultLikeText;
            this.defaultCommentText = s.defaultCommentText;
            this.defaultFavoriteText = s.defaultFavoriteText;
            this.bottomInsetDp = s.bottomInsetDp;
            this.showGradientMask = s.showGradientMask;
            this.gradientHeightDp = s.gradientHeightDp;
            this.gradientTopColor = s.gradientTopColor;
            this.gradientBottomColor = s.gradientBottomColor;
            this.enableOrientationFullscreen = s.enableOrientationFullscreen;
            this.fullscreenEnterIconRes = s.fullscreenEnterIconRes;
            this.fullscreenExitIconRes = s.fullscreenExitIconRes;
            this.fullscreenAutoHideMs = s.fullscreenAutoHideMs;
            this.fullscreenSwipeToExit = s.fullscreenSwipeToExit;
            this.fullscreenSwipeThresholdDp = s.fullscreenSwipeThresholdDp;
            this.fullscreenButtonSizeDp = s.fullscreenButtonSizeDp;
            this.fullscreenButtonMarginDp = s.fullscreenButtonMarginDp;
            this.fullscreenHideStatusBar = s.fullscreenHideStatusBar;
        }

        // ===== 右侧开关 =====
        public Builder setShowRightActions(boolean v) { this.showRightActions = v; return this; }
        public Builder setShowAvatar(boolean v) { this.showAvatar = v; return this; }
        public Builder setShowLike(boolean v) { this.showLike = v; return this; }
        public Builder setShowComment(boolean v) { this.showComment = v; return this; }
        public Builder setShowFavorite(boolean v) { this.showFavorite = v; return this; }
        public Builder setShowShare(boolean v) { this.showShare = v; return this; }

        // ===== 右侧图标（0 = 不注入） =====
        public Builder setAvatarIconRes(int v) { this.avatarIconRes = v; return this; }
        public Builder setLikeIconRes(int v) { this.likeIconRes = v; return this; }
        public Builder setLikedIconRes(int v) { this.likedIconRes = v; return this; }
        public Builder setCommentIconRes(int v) { this.commentIconRes = v; return this; }
        public Builder setFavoriteIconRes(int v) { this.favoriteIconRes = v; return this; }
        public Builder setFavoritedIconRes(int v) { this.favoritedIconRes = v; return this; }
        public Builder setShareIconRes(int v) { this.shareIconRes = v; return this; }

        // ===== 尺寸 =====
        public Builder setAvatarSizeDp(int v) { this.avatarSizeDp = v; return this; }
        public Builder setIconSizeDp(int v) { this.iconSizeDp = v; return this; }
        public Builder setRightActionSpacingDp(int v) { this.rightActionSpacingDp = v; return this; }

        // ===== 左下信息区 =====
        public Builder setShowLeftInfo(boolean v) { this.showLeftInfo = v; return this; }
        public Builder setShowAuthorName(boolean v) { this.showAuthorName = v; return this; }
        public Builder setShowTitle(boolean v) { this.showTitle = v; return this; }
        public Builder setShowTags(boolean v) { this.showTags = v; return this; }
        public Builder setMaxTagsCount(int v) { this.maxTagsCount = v; return this; }

        // ===== 进度条开关 =====
        public Builder setShowProgressBar(boolean v) { this.showProgressBar = v; return this; }

        // ===== 封面 =====
        public Builder setShowCover(boolean v) { this.showCover = v; return this; }
        public Builder setCoverArtworkMode(int v) { this.coverArtworkMode = v; return this; }
        public Builder setCoverPlaceholderRes(int v) { this.coverPlaceholderRes = v; return this; }

        // ===== 进度条外观 =====
        public Builder setProgressColor(int v) { this.progressColor = v; return this; }
        public Builder setProgressTrackColor(int v) { this.progressTrackColor = v; return this; }
        public Builder setProgressBufferedColor(int v) { this.progressBufferedColor = v; return this; }
        public Builder setProgressHeightDp(int v) { this.progressHeightDp = v; return this; }
        public Builder setProgressTouchHeightDp(int v) { this.progressTouchHeightDp = v; return this; }
        public Builder setProgressThumbRadiusDp(int v) { this.progressThumbRadiusDp = v; return this; }
        public Builder setProgressScrubThumbRadiusDp(int v) { this.progressScrubThumbRadiusDp = v; return this; }

        // ===== 进度条时长文字 =====
        public Builder setShowDurationText(boolean v) { this.showDurationText = v; return this; }
        public Builder setDurationShowCurrentTime(boolean v) { this.durationShowCurrentTime = v; return this; }
        public Builder setDurationTextColor(int v) { this.durationTextColor = v; return this; }
        public Builder setDurationTextSizeSp(int v) { this.durationTextSizeSp = v; return this; }
        public Builder setDurationTextMarginDp(int v) { this.durationTextMarginDp = v; return this; }
        public Builder setDurationTextEndMarginDp(int v) { this.durationTextEndMarginDp = v; return this; }

        // ===== 文字样式 =====
        public Builder setAuthorTextColor(int v) { this.authorTextColor = v; return this; }
        public Builder setAuthorTextSizeSp(int v) { this.authorTextSizeSp = v; return this; }
        public Builder setTitleTextColor(int v) { this.titleTextColor = v; return this; }
        public Builder setTitleTextSizeSp(int v) { this.titleTextSizeSp = v; return this; }
        public Builder setTagsTextSizeSp(int v) { this.tagsTextSizeSp = v; return this; }
        public Builder setTagsChipHeightDp(int v) { this.tagsChipHeightDp = v; return this; }
        public Builder setTagsChipBackgroundColor(int v) { this.tagsChipBackgroundColor = v; return this; }
        public Builder setTagsTextColor(int v) { this.tagsTextColor = v; return this; }
        public Builder setCountTextColor(int v) { this.countTextColor = v; return this; }
        public Builder setCountTextSizeSp(int v) { this.countTextSizeSp = v; return this; }
        public Builder setDefaultLikeText(String v) { this.defaultLikeText = v; return this; }
        public Builder setDefaultCommentText(String v) { this.defaultCommentText = v; return this; }
        public Builder setDefaultFavoriteText(String v) { this.defaultFavoriteText = v; return this; }

        // ===== 布局与遮罩 =====
        public Builder setBottomInsetDp(int v) { this.bottomInsetDp = v; return this; }
        public Builder setShowGradientMask(boolean v) { this.showGradientMask = v; return this; }
        public Builder setGradientHeightDp(int v) { this.gradientHeightDp = v; return this; }
        public Builder setGradientTopColor(int v) { this.gradientTopColor = v; return this; }
        public Builder setGradientBottomColor(int v) { this.gradientBottomColor = v; return this; }

        // ===== 横屏全屏模式 =====
        public Builder setEnableOrientationFullscreen(boolean v) { this.enableOrientationFullscreen = v; return this; }
        public Builder setFullscreenEnterIconRes(int v) { this.fullscreenEnterIconRes = v; return this; }
        public Builder setFullscreenExitIconRes(int v) { this.fullscreenExitIconRes = v; return this; }
        public Builder setFullscreenAutoHideMs(int v) { this.fullscreenAutoHideMs = v; return this; }
        public Builder setFullscreenSwipeToExit(boolean v) { this.fullscreenSwipeToExit = v; return this; }
        public Builder setFullscreenSwipeThresholdDp(int v) { this.fullscreenSwipeThresholdDp = v; return this; }
        public Builder setFullscreenButtonSizeDp(int v) { this.fullscreenButtonSizeDp = v; return this; }
        public Builder setFullscreenButtonMarginDp(int v) { this.fullscreenButtonMarginDp = v; return this; }
        public Builder setFullscreenHideStatusBar(boolean v) { this.fullscreenHideStatusBar = v; return this; }

        public ShortViewConfig build() {
            return new ShortViewConfig(this);
        }
    }
}