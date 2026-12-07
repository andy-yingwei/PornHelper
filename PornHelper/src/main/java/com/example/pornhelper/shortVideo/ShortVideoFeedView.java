package com.example.pornhelper.shortVideo;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewTreeLifecycleOwner;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.viewpager2.widget.ViewPager2;

import com.example.pornhelper.helper.DebugLog;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 短视频 Feed 自定义控件（组合 FrameLayout，不继承 ViewPager2）。

 * 对外极简：布局里放一个 View → submitList(List&lt;ShortVideo&gt;) → 完事。
 * 内部自带：
 *   · ViewPager2（vertical，offscreenPageLimit=1）
 *   · ShortViewAdapter（渲染 + 发事件）
 *   · PlaybackController（每个控件实例一份，非单例）
 *   · 生命周期自感知（ViewTreeLifecycleOwner），宿主 Activity / Fragment 无需写播放代码

 * 与 adapter_short_video.xml 零耦合：本类不引用任何 item id，
 * 只通过 ShortViewAdapter 的公开方法交互。
 * 与 FavoriteShortVideo / DAO 零耦合：点赞收藏等持久化由宿主通过 getAdapter() 接回调。

 * 依赖（gradle）：
 *   androidx.viewpager2:viewpager2
 *   androidx.lifecycle:lifecycle-common / lifecycle-runtime（ViewTreeLifecycleOwner、LifecycleEventObserver）
 *   androidx.media3:media3-exoplayer / media3-ui / media3-datasource / media3-database : 1.11.1
 *   com.google.android.material:material（ChipGroup）
 *   androidx.core:core（WindowCompat / WindowInsetsControllerCompat，一般随 appcompat 传递）

 * 【内置横屏全屏模式】仅横屏视频出现 ic_rotate 独立浮层图标（竖屏视频不出现）；
 *   点击进入横屏 → 完整保留名称/标签/右栏图标/进度条/ic_portrait_rotate
 *   → 2 秒后【连旋转图标一起】全部隐藏，屏幕上只剩视频 → 触碰屏幕唤回全部并重新计时；
 *   显示态可点图标 / 下滑 / handleBackPressed() 退出；隐藏态靠下滑 / 返回键退出。
 *   图标资源由 ShortViewConfig 注入，res=0 时能力静默关闭；库不引用任何宿主 R。

 * 宿主唯一必须自己做的事：AndroidManifest 给该 Activity 声明
 *   android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"
 * 否则转屏重建 Activity，播放从头开始、进度归零。
 */
@UnstableApi
public final class ShortVideoFeedView extends FrameLayout {

    private static final String DEFAULT_TAG = "ShortVideoFeed";
    private static final int MAX_PLAY_RETRY = 20;
    private static final long PLAY_RETRY_DELAY_MS = 16L;

    // ==================== 打印（与 Adapter / Controller 同款） ====================
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    @OptIn(markerClass = UnstableApi.class)
    public void enableLog(String tag) {
        this.enabled = true;
        DebugLog.enableLog();
        String realTag = (tag == null || tag.trim().isEmpty()) ? DEFAULT_TAG : tag;
        debugLog = new DebugLog(realTag);
        adapter.enableLog(realTag);
        controller.enableLog(realTag);
        log("日志已开启，tag=" + realTag + "（Adapter / Controller 已同步开启）");
    }

    public void disableLog() {
        log("日志已关闭");
        this.enabled = false;
        adapter.disableLog();
        controller.disableLog();
    }

    private void log(String msg) {
        if (enabled && debugLog != null) debugLog.d(msg);
    }

    // ==================== 成员 ====================

    @NonNull
    private ViewPager2 viewPager2;
    @NonNull
    private ShortViewAdapter adapter;
    @NonNull
    private PlaybackController controller = null;

    /** 本轮新增：唤回层 + 全屏图标按钮（FeedView 自己 addView，宿主 XML 零改动） */
    @NonNull
    private View fullscreenOverlay;
    @NonNull
    private ImageView fullscreenButton;

    /** 自己维护一份数据快照，避免依赖 ListAdapter 异步提交后的 getCurrentList() */
    @NonNull
    private final List<ShortVideo> data = new ArrayList<>();

    /** 播放申请：playOnly 无返回值，靠 onAttachPlayer 回调清 pending */
    private int pendingPlayPosition = -1;
    private int playRetryCount = 0;

    /** 整页是否允许上下滑翻页；拖进度条时临时关掉，松手恢复成这个值 */
    private boolean pagingEnabled = true;

    private boolean released = false;

    /** 距列表末尾剩几条时通知宿主拉下一页；<=0 表示关闭自动通知 */
    private int nearEndThreshold = 3;
    @Nullable
    private OnNearEndListener nearEndListener;

    @Nullable
    private LifecycleOwner explicitLifecycleOwner;
    @Nullable
    private LifecycleOwner boundLifecycleOwner;

    @Nullable
    private OnErrorListener errorListener;

    // ==================== 本轮新增：横屏全屏模式状态 ====================

    /** null = 尺寸未知；true = 竖屏视频（不显示按钮）；false = 横屏视频（显示按钮） */
    @Nullable
    private Boolean currentIsPortrait = null;
    private boolean fullscreenMode = false;
    /**
     * 横屏 overlay UI 的唯一状态源：true=全部显示，false=全部隐藏。
     * 同时驱动 Adapter 的 holder UI、透明唤回层、以及旋转图标，
     * 保证「名称/标签/进度条/图标」永远同进同出，不会出现只剩一个按钮的情况。
     */
    private boolean overlayUiVisible = true;
    private boolean pagingBeforeFullscreen = true;
    private float swipeDownX;
    private float swipeDownY;

    private final Runnable autoHideRunnable = new Runnable() {
        @Override
        public void run() {
            if (!fullscreenMode || released) return;
            applyOverlayUiState(false);   // ★ 连 ic_portrait_rotate 一起隐藏
            log("横屏 UI 全部隐藏：名称/标签/动作图标/进度条/旋转图标，"
                    + "只留视频与透明唤回层");
        }
    };

    // ==================== 对外：错误回调 ====================

    public interface OnErrorListener {
        void onError(int position, @NonNull String message);
    }

    public void setOnErrorListener(@Nullable OnErrorListener l) {
        this.errorListener = l;
    }

    // ==================== 对外：接近末尾回调（分页加载用） ====================

    /**
     * 滑到接近列表末尾时回调。position 是全局绝对下标，
     * currentSize 是控件同步维护的 data.size()（不是异步的 adapter.getItemCount()）。
     * 宿主在此调 loadPage()，不要自己注册 ViewPager2 回调（viewPager2 是 private）。
     */
    public interface OnNearEndListener {
        void onNearEnd(int position, int currentSize);
    }

    public void setOnNearEndListener(@Nullable OnNearEndListener l) {
        this.nearEndListener = l;
    }

    /** 默认 3；设 <=0 关闭自动通知 */
    public void setNearEndThreshold(int threshold) {
        this.nearEndThreshold = threshold;
    }

    // ==================== 构造 ====================

    public ShortVideoFeedView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public ShortVideoFeedView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ShortVideoFeedView(@NonNull Context context, @Nullable AttributeSet attrs,
                              int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        // 翻页间隙不露白底
        setBackgroundColor(Color.BLACK);

        controller = new PlaybackController(context);
        adapter = new ShortViewAdapter(null, ShortViewConfig.getDefault());

        viewPager2 = new ViewPager2(context);
        viewPager2.setOrientation(ViewPager2.ORIENTATION_VERTICAL);
        // 只保留前后各一页的 View；媒体数据预加载由 PlaybackController 独立负责，
        // offscreenPageLimit 不会拉取任何 m3u8，别把它当预加载用。
        viewPager2.setOffscreenPageLimit(1);
        viewPager2.setUserInputEnabled(pagingEnabled);
        viewPager2.setAdapter(adapter);

        addView(viewPager2, new LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT));

        // 唤回层：只在「横屏 + UI 已隐藏」时 VISIBLE。点击即唤回完整 UI；
        // 下滑退出手势由 dispatchTouchEvent 统一识别，不在这里抢事件。
        fullscreenOverlay = new View(context);
        fullscreenOverlay.setBackgroundColor(Color.TRANSPARENT);
        fullscreenOverlay.setClickable(true);
        fullscreenOverlay.setVisibility(View.GONE);
        fullscreenOverlay.setOnClickListener(v -> showFullscreenUi());
        addView(fullscreenOverlay, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // 图标按钮：addView 在 overlay 之后 → 永远叠在上层。
        // 所以点它不会触发「触碰屏幕唤回」，而是直接进/出横屏（正是要求的语义）。
        fullscreenButton = new ImageView(context);
        fullscreenButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(0x99000000);
        btnBg.setCornerRadius(dp2px(20));
        fullscreenButton.setBackground(btnBg);
        fullscreenButton.setVisibility(View.GONE);
        fullscreenButton.setOnClickListener(v -> {
            if (fullscreenMode) exitFullscreen();
            else enterFullscreen();
        });
        addView(fullscreenButton, new LayoutParams(dp2px(40), dp2px(40)));

        wireCallbacks();
        applyFullscreenConfig();
        controller.getPlayer().addListener(orientationListener);
        viewPager2.registerOnPageChangeCallback(pageCallback);

        log("控件初始化完成：ViewPager2 竖向、offscreen=1、Adapter 已挂载、横屏全屏能力已内置");
    }

    // ==================== 内部接线 ====================

    private void wireCallbacks() {
        // ① 播放权：Adapter.playOnly 成功时回传 holder 的 PlayerView，
        //    原样交给 Controller。Controller 从自己的 mediaItems 取源，不需要 url。
        adapter.setOnVideoPlayCallback((position, playerView, videoUrl) -> {
            log("Adapter 回传播放权 pos=" + position + " url=" + videoUrl);
            if (position == pendingPlayPosition) {
                pendingPlayPosition = -1;
                removeCallbacks(retryRunnable);
                log("播放权已落定 pos=" + position + "，取消重试");
            }
            controller.playPosition(position, playerView);
        });

        // ② 进度：Controller 的 ProgressCallback 不带 position，
        //    必须自己取 getCurrentPosition() 再推给 Adapter。
        // ProgressCallback 现在有两个方法（onProgress / default onDuration），
        // 必须改成匿名类才能同时接住时间；只用 lambda 会走 default 空实现。
        controller.setProgressCallback(new PlaybackController.ProgressCallback() {
            @Override
            public void onProgress(int progress, int buffered) {
                int pos = controller.getCurrentPosition();
                if (pos >= 0) {
                    adapter.updateProgress(pos, progress, buffered);
                }
            }

            @Override
            public void onDuration(long positionMs, long durationMs) {
                int pos = controller.getCurrentPosition();
                if (pos >= 0) {
                    adapter.updateDuration(pos, positionMs, durationMs);
                }
            }
        });

        controller.setErrorCallback((position, message) -> {
            log("播放错误 pos=" + position + " → " + message);
            if (errorListener != null) {
                errorListener.onError(position, message);
            }
        });

        // ③ 拖动进度条：关翻页手势 + 转发给 Controller（唯一状态所有者）。
        //    VideoProgressView 自身也会 requestDisallowInterceptTouchEvent，双保险。
        adapter.setOnProgressScrubListener(new ShortViewAdapter.OnProgressScrubListener() {
            @Override
            public void onScrubStart(int position) {
                log("进度拖动开始 pos=" + position + "，临时关闭翻页手势");
                viewPager2.setUserInputEnabled(false);
                controller.onScrubStart(position);
            }

            @Override
            public void onScrub(int position, int progress) {
                controller.onScrub(position, progress);
            }

            @Override
            public void onScrubEnd(int position, int progress) {
                log("进度拖动结束 pos=" + position + " progress=" + progress
                        + "，恢复翻页手势=" + pagingEnabled);
                controller.onScrubEnd(position, progress);
                viewPager2.setUserInputEnabled(pagingEnabled);
                if (fullscreenMode) resetAutoHideTimer();   // 拖条后重新计时
            }
        });
    }

    private final ViewPager2.OnPageChangeCallback pageCallback =
            new ViewPager2.OnPageChangeCallback() {

                @Override
                public void onPageSelected(int position) {
                    // 立即申请起播：Controller.playPosition 里会同步推进预加载窗口
                    // （setCurrentPlayingIndex + updatePreloadWindow + invalidate），
                    // 这正是「快速划走时下面几条 m3u8 已经就绪」的来源。
                    // 快速 fling 期间可能连续回调，但 pendingPlayPosition 会被覆盖合并，
                    // 且 holder 未就绪的页会被 playOnly 跳过，不会逐个切源。
                    log("页面选中 pos=" + position + "，申请起播");
                    // 切页瞬间 getVideoSize() 可能仍是上一条的值，先撤销按钮防错显，
                    // 等 STATE_READY 再重读真实方向。
                    if (!fullscreenMode) {
                        currentIsPortrait = null;
                        updateFullscreenButton();
                    }
                    requestPlay(position);

                    // 分页通知：只挂在 onPageSelected，
                    // 不挂在 onPageScrollStateChanged 的 IDLE 兜底，避免同一次滚动触发两次。
                    if (nearEndListener != null && nearEndThreshold > 0
                            && !data.isEmpty()
                            && position >= data.size() - nearEndThreshold) {
                        nearEndListener.onNearEnd(position, data.size());
                    }
                }

                @Override
                public void onPageScrollStateChanged(int state) {
                    if (state == ViewPager2.SCROLL_STATE_IDLE) {
                        int pos = viewPager2.getCurrentItem();
                        log("滚动静止，兜底确认当前页 pos=" + pos);
                        requestPlay(pos);
                    }
                }
            };

    // ==================== 播放申请 / 重试 ====================

    private void requestPlay(int position) {
        if (checkReleased("requestPlay")) return;
        if (position < 0 || position >= data.size()) {
            log("播放申请跳过：pos 越界 pos=" + position + " size=" + data.size());
            return;
        }
        pendingPlayPosition = position;
        playRetryCount = 0;
        removeCallbacks(retryRunnable);
        tryPlayPending();
    }

    /**
     * ShortViewAdapter.playOnly(int) 返回 void，找不到 holder 时只打日志。
     * 成功与否只能通过 OnVideoPlayCallback.onAttachPlayer 是否被回调来判断，
     * 因此这里用 pending + 有限重试等 ViewPager2 首次 layout 完成。
     */
    private void tryPlayPending() {
        if (released || pendingPlayPosition < 0) return;

        int pos = pendingPlayPosition;
        adapter.playOnly(pos);                 // 成功会同步回调 → 清 pendingPlayPosition

        if (pendingPlayPosition < 0) return;  // 已落定

        if (playRetryCount++ < MAX_PLAY_RETRY && isAttachedToWindow()) {
            postDelayed(retryRunnable, PLAY_RETRY_DELAY_MS);
        } else {
            log("起播重试耗尽 pos=" + pos
                    + "（holder 未就绪 / videoUrl 为空 / 控件未 attach），放弃本次申请");
            pendingPlayPosition = -1;
        }
    }

    private final Runnable retryRunnable = this::tryPlayPending;

    // ==================== 对外 API：数据 ====================

    /** 主入口：直接喂 900 条也行，实际只有视窗 + 离屏 holder 存活 */
    public void submitList(@Nullable List<ShortVideo> list) {
        submitList(list, 0);
    }

    /**
     * @param startPosition 起始页，越界自动回退到 0
     *
     * 顺序是硬约束：
     *   ① controller.submitList —— 会 reset 管理器、把 currentPosition 置 -1、清空进度缓存
     *   ② adapter.updateData   —— ListAdapter 异步提交
     *   ③ onCommitted 里 post → requestPlay —— 等 holder 就绪
     * 反过来会让 controller.playPosition 因 mediaItems 为空而越界跳过。
     */
    @OptIn(markerClass = UnstableApi.class)
    public void submitList(@Nullable List<ShortVideo> list, int startPosition) {
        if (checkReleased("submitList")) return;

        List<ShortVideo> snapshot = (list == null || list.isEmpty())
                ? new ArrayList<>() : new ArrayList<>(list);
        data.clear();
        data.addAll(snapshot);

        int start = (startPosition >= 0 && startPosition < snapshot.size())
                ? startPosition : 0;
        log("submitList 条数=" + snapshot.size() + " 起始页=" + start);

        removeCallbacks(retryRunnable);
        pendingPlayPosition = -1;
        currentIsPortrait = null;

        controller.submitList(new ArrayList<>(data));      // ①
        adapter.updateData(new ArrayList<>(data), () -> {  // ②
            log("Adapter 数据提交完成，准备起播");
            if (viewPager2.getCurrentItem() != start) {
                viewPager2.setCurrentItem(start, false);
            }
            post(() -> requestPlay(start));                 // ③
        });
    }

    /** 追加数据（无限流留口子）。请在 submitList 提交完成之后再调用。 */
    @OptIn(markerClass = UnstableApi.class)
    public void appendList(@Nullable List<ShortVideo> more) {
        if (checkReleased("appendList")) return;
        if (more == null || more.isEmpty()) return;

        List<ShortVideo> add = new ArrayList<>(more);
        data.addAll(add);

        controller.appendList(new ArrayList<>(add));
        // ListAdapter 是全量 diff 更新，这里给合并后的完整快照；
        // videoId 不变且内容未变时 DiffUtil 不会重绑当前 holder，不打断播放。
        adapter.updateData(new ArrayList<>(data), null);
        log("appendList 追加 " + add.size() + " 条，总计=" + data.size());
    }

    // ==================== 对外 API：外观与配置 ====================

    /** 运行时换肤：走 Adapter 的 payload 局部刷新，不重载封面、不碰播放器绑定 */
    @OptIn(markerClass = UnstableApi.class)
    public void setConfig(@NonNull ShortViewConfig config) {
        if (checkReleased("setConfig")) return;
        adapter.setConfig(config);
        applyFullscreenConfig();
        log("setConfig 已转发给 Adapter（payload 局部刷新），全屏浮层已同步");
    }

    @OptIn(markerClass = UnstableApi.class)
    @NonNull
    public ShortViewConfig getConfig() {
        return adapter.getConfig();
    }

    /** 向后预加载几条，你要的 3~4 就传 3 或 4；回看固定保留 1 条 */
    @OptIn(markerClass = UnstableApi.class)
    public void setPreloadWindow(int forward) {
        if (checkReleased("setPreloadWindow")) return;
        controller.setPreloadWindow(forward);
        log("setPreloadWindow forward=" + forward);
    }

    @OptIn(markerClass = UnstableApi.class)
    public void setPreloadWindow(int back, int forward) {
        if (checkReleased("setPreloadWindow")) return;
        controller.setPreloadWindow(back, forward);
        log("setPreloadWindow back=" + back + " forward=" + forward);
    }

    /** 相邻页预加载多少毫秒的起播数据 */
    @OptIn(markerClass = UnstableApi.class)
    public void setPreloadDurationMs(long ms) {
        if (checkReleased("setPreloadDurationMs")) return;
        controller.setPreloadDurationMs(ms);
    }

    /**
     * 视频请求头（签名 / cookie / 防盗链）。
     * 注意：这只作用于媒体请求；封面鉴权是 Adapter 的三路入口，两者独立。
     * 注意：必须在 submitList 之前设，否则已生成的 MediaItem 不会重建。
     */
    @OptIn(markerClass = UnstableApi.class)
    public void setVideoHeaders(@Nullable Map<String, String> headers) {
        if (checkReleased("setVideoHeaders")) return;
        controller.setHeaders(headers);
        log("setVideoHeaders 已转发给 Controller");
    }

    /**
     * 自定义 MediaItem（稳定化带签名 m3u8、注入 DRM 等）。
     * ★ 必须在 submitList 之前设：Controller 只在 submitList/appendList 里调 buildMediaItem。
     */
    @OptIn(markerClass = UnstableApi.class)
    public void setMediaItemFactory(@Nullable PlaybackController.MediaItemFactory factory) {
        if (checkReleased("setMediaItemFactory")) return;
        controller.setMediaItemFactory(factory);
        log("setMediaItemFactory 已设置（仅对后续 submitList/appendList 生效）");
    }

    // ==================== 对外 API：封面鉴权三路（转发给 Adapter） ====================

    @OptIn(markerClass = UnstableApi.class)
    public void setCoverAesKeyIv(String key, String iv) {
        if (checkReleased("setCoverAesKeyIv")) return;
        adapter.setAesKeyIv(key, iv);
        adapter.refreshCovers();
        log("封面鉴权 → 第1路 AES，已重载封面");
    }

    @OptIn(markerClass = UnstableApi.class)
    public void setCoverCookiesHeaders(Map<String, String> cookies,
                                       Map<String, String> headers) {
        if (checkReleased("setCoverCookiesHeaders")) return;
        adapter.setCookiesHeaders(cookies, headers);
        adapter.refreshCovers();
        log("封面鉴权 → 第2路 cookies+headers，已重载封面");
    }

    @OptIn(markerClass = UnstableApi.class)
    public void clearCoverAuth() {
        if (checkReleased("clearCoverAuth")) return;
        adapter.clearAuthParams();
        adapter.refreshCovers();
        log("封面鉴权 → 第3路 默认 UA，已重载封面");
    }

    // ==================== 对外 API：翻页 / 播放 ====================

    /** false = 整页彻底固定，连上下滑翻页都禁掉 */
    public void setPagingEnabled(boolean enabled) {
        if (checkReleased("setPagingEnabled")) return;
        pagingEnabled = enabled;
        viewPager2.setUserInputEnabled(enabled);
        log("翻页手势 enabled=" + enabled);
    }

    public boolean isPagingEnabled() {
        return pagingEnabled;
    }

    /** 宿主当前看到的页（ViewPager2 视角） */
    public int getCurrentPosition() {
        return viewPager2.getCurrentItem();
    }

    /** 实际在播的页（Controller 视角，起播 pending 时可能短暂落后） */
    @OptIn(markerClass = UnstableApi.class)
    public int getPlayingPosition() {
        return controller.getCurrentPosition();
    }

    public void scrollToPosition(int position) {
        if (checkReleased("scrollToPosition")) return;
        viewPager2.setCurrentItem(position, true);
    }

    // ==================== 对外 API：透传给宿主 ====================

    /** 宿主通过它接 onItemClick / onLikeClick / onFavoriteClick / onTagClick 等回调 */
    @OptIn(markerClass = UnstableApi.class)
    @NonNull
    public ShortViewAdapter getAdapter() {
        return adapter;
    }

    /** 高级用法（自定义 seek、错误回调等）；一般不需要直接碰 */
    @OptIn(markerClass = UnstableApi.class)
    @NonNull
    public PlaybackController getController() {
        return controller;
    }

    // ==================== 本轮新增：横屏全屏模式 ====================

    /**
     * 返回键兜底：宿主在 Activity.onBackPressed() 里调它。
     * 返回 true 表示已消费（横屏 → 退回竖屏 Feed），false 表示宿主按原逻辑处理。
     */
    @OptIn(markerClass = UnstableApi.class)
    public boolean handleBackPressed() {
        if (!fullscreenMode) return false;
        exitFullscreen();
        return true;
    }

    /** config 变化时同步浮层按钮的尺寸、边距、图标 */
    @OptIn(markerClass = UnstableApi.class)
    private void applyFullscreenConfig() {
        ShortViewConfig c = adapter.getConfig();
        int size = dp2px(c.fullscreenButtonSizeDp);
        LayoutParams lp = (LayoutParams) fullscreenButton.getLayoutParams();
        lp.width = size;
        lp.height = size;
        lp.gravity = Gravity.END | Gravity.TOP;
        lp.topMargin = dp2px(c.fullscreenButtonMarginDp + 24);   // +24 避开状态栏
        lp.rightMargin = dp2px(c.fullscreenButtonMarginDp);
        fullscreenButton.setLayoutParams(lp);
        updateFullscreenButton();
    }

    private boolean isFullscreenCapable() {
        ShortViewConfig c = adapter.getConfig();
        return c.enableOrientationFullscreen && c.fullscreenEnterIconRes != 0;
    }

    /** 有效宽高比口径与 PlaybackController 完全一致 */
    private void refreshOrientation(@Nullable VideoSize vs) {
        if (vs == null || vs.width <= 0 || vs.height <= 0) {
            currentIsPortrait = null;
        } else {
            float ratio = (vs.width * vs.pixelWidthHeightRatio) / vs.height;
            currentIsPortrait = ratio < 1.0f;
            log("方向判定 " + vs.width + "x" + vs.height
                    + " 有效比例=" + String.format("%.3f", ratio)
                    + " → " + (currentIsPortrait ? "竖屏视频（不显示全屏图标）"
                    : "横屏视频（显示全屏图标）"));
        }
        updateFullscreenButton();
    }

    private void updateFullscreenButton() {
        if (!isFullscreenCapable()) {
            fullscreenButton.setVisibility(View.GONE);
            return;
        }
        ShortViewConfig c = adapter.getConfig();
        boolean show;
        if (fullscreenMode) {
            // ★ 横屏态不再恒显示：跟着 overlayUiVisible 同进同出。
            //   自动隐藏时它一起 GONE，屏幕上只剩视频；唤回时一起回来。
            show = overlayUiVisible;
            if (show) {
                int exitRes = c.fullscreenExitIconRes != 0
                        ? c.fullscreenExitIconRes : c.fullscreenEnterIconRes;
                fullscreenButton.setImageResource(exitRes);
            }
        } else {
            // 竖屏态：仅横屏视频显示 ic_rotate（与 overlay 显隐无关）
            show = Boolean.FALSE.equals(currentIsPortrait);
            if (show) fullscreenButton.setImageResource(c.fullscreenEnterIconRes);
        }
        fullscreenButton.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) fullscreenButton.bringToFront();
    }

    /**
     * overlay UI 统一开关：一处调用，同时同步三处。
     *   ① Adapter 存活 holder 的名称/标签/右栏/渐变/进度条
     *   ② 透明唤回层（隐藏态 VISIBLE 才有东西可点）
     *   ③ 旋转图标（本次修的重点）
     * 不切 setConfig，不走 DiffUtil，不重载封面，不碰播放器绑定。
     */
    @OptIn(markerClass = UnstableApi.class)
    private void applyOverlayUiState(boolean visible) {
        this.overlayUiVisible = visible;
        adapter.setOverlayUiVisible(visible);
        fullscreenOverlay.setVisibility(visible ? View.GONE : View.VISIBLE);
        updateFullscreenButton();
    }

    private final Player.Listener orientationListener = new Player.Listener() {
        @Override
        public void onVideoSizeChanged(@NonNull VideoSize videoSize) {
            // Player.Listener 回调在播放线程，UI 必须 post 回主线程
            post(() -> refreshOrientation(videoSize));
        }

        @Override
        public void onPlaybackStateChanged(int state) {
            if (state == Player.STATE_BUFFERING) {
                post(() -> { currentIsPortrait = null; updateFullscreenButton(); });
            } else if (state == Player.STATE_READY) {
                // 同尺寸视频互切不触发 onVideoSizeChanged，READY 时主动重读一次
                post(() -> refreshOrientation(controller.getPlayer().getVideoSize()));
            }
        }
    };

    @OptIn(markerClass = UnstableApi.class)
    private void enterFullscreen() {
        if (fullscreenMode || !isFullscreenCapable() || checkReleased("enterFullscreen")) return;
        fullscreenMode = true;
        pagingBeforeFullscreen = pagingEnabled;

        setPagingEnabled(false);                       // 横屏下关掉竖向翻页
        setActivityOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        setStatusBarVisible(false);
        applyOverlayUiState(true);                     // 完整 UI（含 ic_portrait_rotate）
        resetAutoHideTimer();                          // 2 秒后连旋转图标一起隐藏
        log("进入横屏全屏：完整 UI 可见（含旋转图标），"
                + adapter.getConfig().fullscreenAutoHideMs + "ms 后全部隐藏");
    }

    @OptIn(markerClass = UnstableApi.class)
    private void exitFullscreen() {
        if (!fullscreenMode) return;
        fullscreenMode = false;
        removeCallbacks(autoHideRunnable);

        applyOverlayUiState(true);                     // 恢复完整 UI（图标按竖屏规则重新判定）
        setActivityOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        setStatusBarVisible(true);
        setPagingEnabled(pagingBeforeFullscreen);
        refreshOrientation(controller.getPlayer().getVideoSize());  // 重新决定按钮显隐
        log("退出横屏全屏：方向 / UI / 翻页 / 状态栏全部恢复");
    }

    /**
     * 触碰屏幕唤回。隐藏态下图标已 GONE，整屏只有透明唤回层可点，
     * 因此任何一次触碰都走这里；显示态下点图标仍直接 exitFullscreen，不会走到这里。
     */
    @OptIn(markerClass = UnstableApi.class)
    private void showFullscreenUi() {
        if (!fullscreenMode) return;
        applyOverlayUiState(true);      // ★ 名称/标签/图标/进度条 + 旋转图标一起回来
        resetAutoHideTimer();
        log("触碰屏幕 → 恢复完整 UI（含旋转图标），重新计时");
    }

    private void resetAutoHideTimer() {
        removeCallbacks(autoHideRunnable);
        if (fullscreenMode && !released) {
            postDelayed(autoHideRunnable, adapter.getConfig().fullscreenAutoHideMs);
        }
    }

    /**
     * 全屏态下统一处理两件事，且不消费非手势事件（子 View 照常可点）：
     *   ① 任何 ACTION_DOWN 都重置 2 秒计时 —— 点收藏 / 拖条时不会突然隐藏
     *   ② ACTION_UP 判定「竖直下滑超阈值」→ 退出横屏（显示态 / 隐藏态都生效）
     * 用 dy > |dx| * 1.5 做方向判别，避免横向拖动进度条被误判成退出。
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (fullscreenMode) {
            ShortViewConfig c = adapter.getConfig();
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                swipeDownX = ev.getX();
                swipeDownY = ev.getY();
                resetAutoHideTimer();
            } else if (action == MotionEvent.ACTION_UP && c.fullscreenSwipeToExit) {
                float dx = ev.getX() - swipeDownX;
                float dy = ev.getY() - swipeDownY;
                float threshold = dp2px(c.fullscreenSwipeThresholdDp);
                if (dy > threshold && dy > Math.abs(dx) * 1.5f) {
                    log("下滑手势 → 退出横屏（dy=" + (int) dy + "px）");
                    exitFullscreen();
                    return true;
                }
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    /**
     * 只解包到框架 android.app.Activity，不依赖任何宿主 Activity 子类。
     * 供 setActivityOrientation / setStatusBarVisible 共用，避免两处重复解包。
     */
    @Nullable
    private Activity findHostActivity() {
        Context c = getContext();
        while (c instanceof ContextWrapper && !(c instanceof Activity)) {
            c = ((ContextWrapper) c).getBaseContext();
        }
        return c instanceof Activity ? (Activity) c : null;
    }

    private void setActivityOrientation(int orientation) {
        Activity act = findHostActivity();
        if (act != null) {
            act.setRequestedOrientation(orientation);
        } else {
            log("无法切换设备方向：宿主 Context 不是 Activity（例如放进 Dialog 的场景）");
        }
    }

    /**
     * 根治「横屏左右黑边不等」：
     *
     *  ① WindowCompat.setDecorFitsSystemWindows(window, false)
     *     让 content 区【不再为系统栏保留空间】。这是关键那一步：
     *     横屏时导航栏会变成左/右侧一条竖带，光把栏 hide 掉、decor 却仍在避让，
     *     那条不可见空间就变成纯黑，与视频 letterbox 连成一片 →
     *     PlayerView 的可用区整体偏一侧，FIT 居中后左黑边 ≈ 右黑边 + L。
     *
     *  ② 隐藏类型用 systemBars()（status + navigation + caption），
     *     而不是只 statusBars()。横屏侧边那条是 navigationBar，必须一起处理。
     *
     *  visible=true（退出横屏）时两步都恢复：竖屏态状态栏照常显示，不受影响。
     *  setFullscreenHideStatusBar(false) 时整段跳过，交给宿主统一管理沉浸式。
     */
    @OptIn(markerClass = UnstableApi.class)
    private void setStatusBarVisible(boolean visible) {
        if (!adapter.getConfig().fullscreenHideStatusBar) return;

        // ① 先关掉 decor 避让 —— 消除左右偏移的真正动作
        Activity act = findHostActivity();
        if (act != null) {
            WindowCompat.setDecorFitsSystemWindows(act.getWindow(), visible);
        } else {
            log("状态栏：宿主 Context 不是 Activity，无法调整 decor 避让");
        }

        // ② 再让系统栏本身不绘制
        WindowInsetsControllerCompat ctrl = ViewCompat.getWindowInsetsController(this);
        if (ctrl == null) {
            log("状态栏：WindowInsetsController 不可用，跳过");
            return;
        }
        int types = WindowInsetsCompat.Type.systemBars();
        if (visible) ctrl.show(types);
        else ctrl.hide(types);

        log("系统栏 visible=" + visible
                + "，decorFitsSystemWindows=" + visible
                + "，types=systemBars(status+navigation+caption)");
    }

    private int dp2px(int dp) {
        return Math.round(getResources().getDisplayMetrics().density * dp);
    }

    // ==================== 生命周期 ====================

    /**
     * Fragment 场景强烈建议显式调用：
     *   feed.setLifecycleOwner(getViewLifecycleOwner());
     *
     * 原因：Fragment 的 View 挂在 Activity 的 decor 下，ViewTreeLifecycleOwner.get()
     * 有可能拿到 Activity 的 LifecycleOwner。那样 Fragment 被替换时 Activity 仍 RESUMED，
     * 播放器不会走 ON_DESTROY。Activity 场景可不调，自动取 View 树上的 owner 即可。
     */
    public void setLifecycleOwner(@Nullable LifecycleOwner owner) {
        this.explicitLifecycleOwner = owner;
        log("显式 setLifecycleOwner=" + (owner == null
                ? "null（回退自动探测）" : owner.getClass().getSimpleName()));
        if (isAttachedToWindow()) {
            attachLifecycleOwner();
        }
    }

    private final LifecycleEventObserver lifecycleObserver = (source, event) -> {
        if (event == Lifecycle.Event.ON_RESUME) {
            if (checkReleased("ON_RESUME")) return;
            log("生命周期 ON_RESUME：Controller.onResume（内部会启动轮询并恢复播放）");
            controller.onResume();
            // 数据已提交但起播申请可能因未 attach 被放弃时，这里兜底重试一次
            if (pendingPlayPosition >= 0) {
                post(() -> tryPlayPending());
            }
        } else if (event == Lifecycle.Event.ON_PAUSE) {
            if (checkReleased("ON_PAUSE")) return;
            log("生命周期 ON_PAUSE：Controller.onPause（内部会暂停并保存进度）");
            controller.onPause();
        } else if (event == Lifecycle.Event.ON_DESTROY) {
            log("生命周期 ON_DESTROY：释放全部资源");
            releaseInternal();
        }
    };

    private void attachLifecycleOwner() {
        if (released) return;

        LifecycleOwner owner = (explicitLifecycleOwner != null)
                ? explicitLifecycleOwner
                : ViewTreeLifecycleOwner.get(this);

        if (owner == null) {
            log("警告：未探测到 LifecycleOwner，播放生命周期不会自动管理；"
                    + "请调用 setLifecycleOwner(...)（Fragment 用 getViewLifecycleOwner()）");
            return;
        }
        if (owner == boundLifecycleOwner) return;

        if (boundLifecycleOwner != null) {
            boundLifecycleOwner.getLifecycle().removeObserver(lifecycleObserver);
        }
        boundLifecycleOwner = owner;
        owner.getLifecycle().addObserver(lifecycleObserver);
        log("已绑定 LifecycleOwner=" + owner.getClass().getSimpleName()
                + " 当前状态=" + owner.getLifecycle().getCurrentState());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        log("控件 attach 到窗口");
        attachLifecycleOwner();
        // 重新 attach 时若数据已就绪但起播申请被放弃，补一次
        if (!released && !data.isEmpty() && controller.getCurrentPosition() < 0) {
            post(() -> requestPlay(viewPager2.getCurrentItem()));
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        log("控件从窗口 detach：暂停播放、清理重试、解绑 LifecycleOwner（不 release）");
        removeCallbacks(retryRunnable);
        pendingPlayPosition = -1;

        // 无论有没有 LifecycleOwner 都要暂停：
        // 若 owner 是 Activity（Fragment 场景），View detach 时 Activity 仍 RESUMED，
        // 不主动 pause 就会出现「页面已经不在了但声音还在响」。
        if (!released) {
            controller.onPause();
        }
        if (boundLifecycleOwner != null) {
            boundLifecycleOwner.getLifecycle().removeObserver(lifecycleObserver);
            boundLifecycleOwner = null;
        }
        super.onDetachedFromWindow();
    }

    /** 由 ON_DESTROY 触发；调用后本控件实例不可再用 */
    private void releaseInternal() {
        if (released) return;
        released = true;

        removeCallbacks(retryRunnable);
        removeCallbacks(autoHideRunnable);
        pendingPlayPosition = -1;
        fullscreenOverlay.setVisibility(View.GONE);
        // 必须在 controller.release() 之前摘掉方向监听：
        // release 后 player 已释放，再调 removeListener 会抛 IllegalStateException。
        controller.getPlayer().removeListener(orientationListener);
        try {
            viewPager2.unregisterOnPageChangeCallback(pageCallback);
        } catch (Exception e) {
            log("unregisterOnPageChangeCallback 异常（已忽略）：" + e.getMessage());
        }
        controller.release();
        if (boundLifecycleOwner != null) {
            boundLifecycleOwner.getLifecycle().removeObserver(lifecycleObserver);
            boundLifecycleOwner = null;
        }
        log("release 完成：ExoPlayer / PreloadManager / 页面回调 / 方向监听 / 计时器 / 生命周期监听均已释放");
    }

    /** 宿主若不用 LifecycleOwner（例如把控件放进 Dialog），可手动调 */
    public void release() {
        log("宿主手动调用 release()");
        releaseInternal();
    }

    private boolean checkReleased(String api) {
        if (released) {
            log("调用 " + api + " 被忽略：控件已 release");
            return true;
        }
        return false;
    }
}











