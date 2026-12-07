package com.example.pornhelper.shortVideo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.preload.DefaultPreloadManager;
import androidx.media3.exoplayer.source.preload.TargetPreloadStatusControl;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.example.pornhelper.helper.DebugLog;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 短视频播放控制层（每个 ShortVideoFeedView 实例一份，绝不做播放器单例）。

 * 核心约束（media3 1.11.1 官方 API）：
 *  1) 必须用【同一个 DefaultPreloadManager.Builder】既 build() 出 Manager，
 *     又 buildExoPlayer() 出 ExoPlayer，否则底层组件不共享，预加载等于白做。
 *  2) 起播时 preloadManager.getMediaSource(mediaItem) → player.setMediaSource()，
 *     拿不到才 fallback setMediaItem()；随后 prepare / seek / play，
 *     再 setCurrentPlayingIndex(pos) 通知管理器重排优先级。
 *  3) addMediaItems / removeMediaItems 之后必须 invalidate()。
 *  4) 不显式调用 setPreloadLooper：Builder 默认内部新建 THREAD_PRIORITY_AUDIO 线程，
 *     buildExoPlayer() 共享同一个 looper，预加载与播放天然同线程。
 *     官方明确禁止传入 main looper（会抛 IllegalStateException）。
 *     ⚠️ 因此 Player.Listener 回调在【播放线程】而非主线程，所有 UI 操作必须 post 回主线程。
 *  5) DefaultLoadControl 的 "preload" 播放器目标缓冲字节数卡住总预加载量。

 * 视频方向自适应（本轮新增）：
 *   · onVideoSizeChanged 拿到 VideoSize，算有效宽高比；
 *   · 横屏/方形 (>=1) → RESIZE_MODE_FIT，等比居中、上下留黑；
 *   · 竖屏 (<1)      → RESIZE_MODE_ZOOM，等比放大铺满、裁掉溢出、不变形。
 *   · 按 videoId 缓存判定结果，解决「两条同尺寸视频互切不回调」的漏设问题。

 * 视频时长显示（本轮新增）：ProgressCallback 增加 default onDuration(positionMs, durationMs)，
 *   轮询 / 起播 / 拖动松手三处把已算好的毫秒推给宿主；播放器时长未就绪时
 *   用 ShortVideo.getDurationLong() 的秒数兜底。onProgress 签名与百分比行为不变。

 * 状态唯一所有者：isScrubbing / positionCache / currentPosition / mediaItems / resizeModeCache。
 * 发布成库时：把 DebugLog 的 import 与 log()/logE() 换成 android.util.Log 即可。
 */
@UnstableApi
public final class PlaybackController {

    private static final String DEFAULT_TAG = "ShortVideo";
    private static final long PROGRESS_INTERVAL_MS = 200;
    private static final long DEFAULT_PRELOAD_DURATION_MS = 3000L;
    private static final long DEFAULT_CACHE_BYTES = 200L * 1024 * 1024;
    private static final int PRELOAD_TARGET_BUFFER_BYTES = 64 * 1024 * 1024;

    // ==================== 进程级共享磁盘缓存 ====================
    private static volatile SimpleCache sCache;

    private static SimpleCache getCache(@NonNull Context appCtx) {
        if (sCache == null) {
            synchronized (PlaybackController.class) {
                if (sCache == null) {
                    File dir = new File(appCtx.getCacheDir(), "short_video_cache");
                    sCache = new SimpleCache(
                            dir,
                            new LeastRecentlyUsedCacheEvictor(DEFAULT_CACHE_BYTES),
                            new StandaloneDatabaseProvider(appCtx));
                }
            }
        }
        return sCache;
    }

    // ==================== 对外回调 ====================

    public interface ProgressCallback {
        /** progressPercent / bufferedPercent 均为 0~100，不带 position */
        void onProgress(int progressPercent, int bufferedPercent);

        /**
         * 播放时间（毫秒）；durationMs<=0 表示时长未知（直播 / 尚未就绪）。
         * default 空实现：旧调用方只实现 onProgress 即可编译，行为不变。
         */
        default void onDuration(long positionMs, long durationMs) {}
    }

    public interface MediaItemFactory {
        @NonNull
        MediaItem create(@NonNull ShortVideo item);
    }

    public interface ErrorCallback {
        void onError(int position, @NonNull String message);
    }

    private ProgressCallback progressCallback;
    private ErrorCallback errorCallback;
    private MediaItemFactory mediaItemFactory;

    public void setProgressCallback(@Nullable ProgressCallback v) { progressCallback = v; }
    public void setErrorCallback(@Nullable ErrorCallback v) { errorCallback = v; }
    public void setMediaItemFactory(@Nullable MediaItemFactory v) { mediaItemFactory = v; }

    // ==================== 打印 ====================
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        this.enabled = true;
        DebugLog.enableLog();
        debugLog = new DebugLog((tag == null || tag.trim().isEmpty()) ? DEFAULT_TAG : tag);
        log("日志已开启");
    }

    public void disableLog() {
        log("日志已关闭");
        this.enabled = false;
    }

    private void log(String msg) {
        if (enabled && debugLog != null) debugLog.d(msg);
    }

    private void logE(String msg, Throwable t) {
        if (enabled && debugLog != null) debugLog.e(msg, t);
    }

    // ==================== 成员 ====================

    @NonNull private final Context appContext;
    @NonNull private final DefaultHttpDataSource.Factory httpFactory;
    @NonNull private final DefaultPreloadManager preloadManager;
    @NonNull private final ExoPlayer player;
    @NonNull private final WindowStatusControl statusControl;

    /** 主线程 Handler：进度轮询 + 把 Player.Listener 的 UI 操作切回主线程 */
    @NonNull private final Handler uiHandler = new Handler(Looper.getMainLooper());

    @NonNull private final List<MediaItem> mediaItems = new ArrayList<>();
    @NonNull private final List<ShortVideo> videos = new ArrayList<>();
    @NonNull private final Map<String, Long> positionCache = new HashMap<>();
    /** 按 videoId 缓存「该视频该用哪种 resizeMode」，解决同尺寸互切不回调 */
    @NonNull private final Map<String, Integer> resizeModeCache = new HashMap<>();
    @NonNull private final Set<Integer> addedIndices = new HashSet<>();

    @Nullable private PlayerView currentPlayerView;
    private int currentPosition = -1;
    private String currentVideoId;
    private boolean isScrubbing = false;
    private int lastScrubPercent = 0;
    private boolean released = false;

    /** 是否按视频方向自动切 FIT/ZOOM；关掉后所有页保持 FIT */
    private boolean autoResizeByOrientation = true;

    private int backWindow = 1;
    private int forwardWindow = 4;
    private long preloadDurationMs = DEFAULT_PRELOAD_DURATION_MS;

    // ==================== 对外：方向自适应开关 ====================

    /**
     * 默认 true。宿主可通过 feed.getController().setAutoResizeByOrientation(false) 关掉，
     * 关掉后所有页统一 FIT（横屏留黑、竖屏也留黑），不再动态切换。
     */
    public void setAutoResizeByOrientation(boolean enabled) {
        this.autoResizeByOrientation = enabled;
        log("按视频方向自动切换 resizeMode=" + enabled);
    }

    // ==================== 进度轮询 ====================

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (released) return;
            uiHandler.postDelayed(this, PROGRESS_INTERVAL_MS);
            if (isScrubbing) return;

            long rawDuration = player.getDuration();
            long position = player.getCurrentPosition();

            // 原逻辑原样保留：只在时长与位置都有效时推进度百分比
            if (rawDuration > 0 && position >= 0) {
                int progress = (int) (position * 100 / rawDuration);
                if (progress > 100) progress = 100;
                int buffered = player.getBufferedPercentage();

                if (currentVideoId != null) {
                    positionCache.put(currentVideoId, position);
                }
                if (progressCallback != null) {
                    progressCallback.onProgress(progress, buffered);
                }
            }
            // 新增：时间独立推送，不受「duration 未就绪」提前 return 影响
            notifyDuration(position);
        }
    };

    // ==================== 构造 ====================

    public PlaybackController(@NonNull Context context) {
        this.appContext = context.getApplicationContext();

        httpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android) ExoPlayer")
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(15000)
                .setAllowCrossProtocolRedirects(true);

        CacheDataSource.Factory cacheDataSourceFactory = new CacheDataSource.Factory()
                .setCache(getCache(appContext))
                .setUpstreamDataSourceFactory(httpFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);

        DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(15000, 50000, 500, 2000)
                .setPlayerTargetBufferBytes("preload", PRELOAD_TARGET_BUFFER_BYTES)
                .build();

        statusControl = new WindowStatusControl();

        // 同一个 Builder 同时产出 Manager 与 Player；刻意不调 setPreloadLooper。
        DefaultPreloadManager.Builder builder =
                new DefaultPreloadManager.Builder(appContext, statusControl)
                        .setDataSourceFactory(cacheDataSourceFactory)
                        .setLoadControl(loadControl);

        preloadManager = builder.build();
        player = builder.buildExoPlayer();

        player.setRepeatMode(Player.REPEAT_MODE_ONE);
        // setHandleAudioBecomingNoisy(true) 属于 ExoPlayer.Builder，不是实例方法，已删除。
        // setAudioAttributes(..., true) 已开启 Media3 自动音频焦点管理。
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(), /* handleAudioFocus= */ true);
        player.setVolume(1.0f);
        player.addListener(playerListener);

        log("PlaybackController 创建完成：Manager 与 ExoPlayer 由同一 Builder 产出，"
                + "方向自适应=" + autoResizeByOrientation
                + "，预加载窗口 back=" + backWindow + " forward=" + forwardWindow);
    }

    // ==================== 数据 ====================

    public void submitList(@Nullable List<ShortVideo> list) {
        ensureAlive();
        log("submitList 开始，条数=" + (list == null ? 0 : list.size()));

        player.stop();
        player.clearMediaItems();
        preloadManager.reset();
        addedIndices.clear();
        mediaItems.clear();
        videos.clear();
        positionCache.clear();
        resizeModeCache.clear();            // ★ 换数据源后按比例重新判定
        currentPosition = -1;
        currentVideoId = null;
        if (currentPlayerView != null) {
            currentPlayerView.setPlayer(null);
            currentPlayerView = null;
        }

        if (list != null) {
            for (ShortVideo v : list) {
                videos.add(v);
                mediaItems.add(buildMediaItem(v));
            }
        }

        if (!mediaItems.isEmpty()) {
            updatePreloadWindow(0);
        }
        log("submitList 完成，MediaItem 条数=" + mediaItems.size()
                + "，已加入管理器=" + addedIndices.size());
    }

    public void appendList(@Nullable List<ShortVideo> more) {
        ensureAlive();
        if (more == null || more.isEmpty()) return;
        int oldSize = mediaItems.size();
        for (ShortVideo v : more) {
            videos.add(v);
            mediaItems.add(buildMediaItem(v));
        }
        if (currentPosition >= 0) updatePreloadWindow(currentPosition);
        log("appendList 追加 " + more.size() + " 条，" + oldSize + " → " + mediaItems.size());
    }

    @NonNull
    private MediaItem buildMediaItem(@NonNull ShortVideo v) {
        if (mediaItemFactory != null) {
            return mediaItemFactory.create(v);
        }
        String url = v.getVideoUrl();
        String id = v.getVideoId();
        MediaItem.Builder b = new MediaItem.Builder()
                .setUri(url == null ? "" : url)
                .setMediaId(id == null ? "" : id);
        if (!TextUtils.isEmpty(id)) {
            b.setCustomCacheKey(id);
        }
        return b.build();
    }

    public void setHeaders(@Nullable Map<String, String> headers) {
        ensureAlive();
        Map<String, String> h = new HashMap<>();
        if (headers != null) h.putAll(headers);
        if (!h.containsKey("User-Agent")) {
            h.put("User-Agent", "Mozilla/5.0 (Linux; Android) ExoPlayer");
        }
        httpFactory.setDefaultRequestProperties(h);
        log("视频请求头已更新，条数=" + h.size());
    }

    public void setPreloadWindow(int forward) {
        setPreloadWindow(1, Math.max(0, forward));
    }

    public void setPreloadWindow(int back, int forward) {
        ensureAlive();
        this.backWindow = Math.max(0, back);
        this.forwardWindow = Math.max(0, forward);
        log("预加载窗口调整：back=" + backWindow + " forward=" + forwardWindow);
        if (currentPosition >= 0) {
            updatePreloadWindow(currentPosition);
            preloadManager.invalidate();
        }
    }

    public void setPreloadDurationMs(long ms) {
        this.preloadDurationMs = Math.max(0, ms);
        if (currentPosition >= 0) preloadManager.invalidate();
        log("相邻页预加载时长=" + preloadDurationMs + "ms");
    }

    // ==================== 播放权 ====================

    public void playPosition(int position, @Nullable PlayerView playerView) {
        ensureAlive();
        if (playerView == null) {
            log("playPosition 跳过：PlayerView 为空，pos=" + position);
            return;
        }
        if (position < 0 || position >= mediaItems.size()) {
            log("playPosition 跳过：position 越界 pos=" + position
                    + " size=" + mediaItems.size());
            return;
        }

        if (position == currentPosition && currentPlayerView == playerView) {
            log("playPosition 同页同 View，只续播不重置，pos=" + position);
            if (!player.isPlaying()) player.play();
            return;
        }

        saveCurrentPosition();

        if (currentPlayerView != null && currentPlayerView != playerView) {
            currentPlayerView.setPlayer(null);
        }
        currentPlayerView = playerView;
        playerView.setPlayer(player);

        MediaItem item = mediaItems.get(position);
        MediaSource source = preloadManager.getMediaSource(item);
        if (source != null) {
            player.setMediaSource(source);
            log("起播 pos=" + position + " 命中预加载 MediaSource（秒开）");
        } else {
            player.setMediaItem(item);
            log("起播 pos=" + position + " 未命中预加载，回退 setMediaItem（需等待）");
        }
        player.prepare();

        ShortVideo v = videos.get(position);
        currentVideoId = v == null ? null : v.getVideoId();
        Long last = currentVideoId == null ? null : positionCache.get(currentVideoId);
        long seekTo = (last == null) ? 0L : last;
        player.seekTo(seekTo);
        player.play();
        currentPosition = position;

        // ★ 先用缓存回填新页的 resizeMode：
        //   onVideoSizeChanged 只在尺寸变化时回调，两条同尺寸视频互切不会触发，
        //   没有这一步，回看竖屏视频会退回 XML 的 fit、出现黑边。
        applyCachedResizeMode(playerView);

        preloadManager.setCurrentPlayingIndex(position);
        statusControl.currentPlayingIndex = position;
        updatePreloadWindow(position);
        preloadManager.invalidate();

        // 切页立即回填一次时长，不用等下一轮 200ms 轮询
        notifyDuration(seekTo);

        log("播放权 → pos=" + position + " videoId=" + currentVideoId
                + " 恢复位置=" + seekTo + "ms，管理器窗口=[" + windowStart(position)
                + "," + windowEnd(position) + "] 已加入=" + preloadManager.getSourceCount());
    }

    private void saveCurrentPosition() {
        if (currentVideoId == null) return;
        long d = player.getDuration();
        long p = player.getCurrentPosition();
        if (d > 0 && p >= 0) {
            positionCache.put(currentVideoId, p);
            log("保存旧进度 videoId=" + currentVideoId + " pos=" + p + "ms");
        }
    }

    // ==================== 视频方向 → resizeMode ====================

    /**
     * 切页时立刻给新 PlayerView 一个确定值。
     * 有缓存用缓存（竖屏回看直接 ZOOM 铺满），没有就用 FIT 这个最安全的初值，
     * 等 onVideoSizeChanged 再精确化。
     */
    private void applyCachedResizeMode(@NonNull PlayerView pv) {
        if (!autoResizeByOrientation) {
            pv.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
            return;
        }
        Integer cached = (currentVideoId == null)
                ? null : resizeModeCache.get(currentVideoId);
        int mode = (cached == null)
                ? AspectRatioFrameLayout.RESIZE_MODE_FIT : cached;
        pv.setResizeMode(mode);
        log("切页回填 resizeMode=" + modeName(mode)
                + "（来源=" + (cached == null ? "默认FIT" : "videoId缓存") + "）videoId=" + currentVideoId);
    }

    /**
     * 由 onVideoSizeChanged 触发，已经在主线程执行。

     * 有效宽高比 = width * pixelWidthHeightRatio / height。
     * pixelWidthHeightRatio 处理非方形像素（anamorphic）；unknown 时为 1。
     * unappliedRotationDegrees 官方已废弃且恒为 0（旋转由 player 内部处理），
     * 因此不需要交换 width/height。
     */
    private void applyResizeMode(@NonNull VideoSize size) {
        if (!autoResizeByOrientation) return;
        if (currentPlayerView == null) return;

        // VideoSize.UNKNOWN / 尺寸未就绪：保持 applyCachedResizeMode 设的 FIT，不瞎切
        if (size.width <= 0 || size.height <= 0) {
            log("视频尺寸未就绪，保持当前 resizeMode");
            return;
        }

        float ratio = (size.width * size.pixelWidthHeightRatio) / size.height;

        // ≥1：横屏或正方形 → FIT 等比居中，上下留黑，绝不裁内容
        // <1：竖屏 → ZOOM 等比放大铺满，裁掉溢出且不变形
        int mode = (ratio >= 1.0f)
                ? AspectRatioFrameLayout.RESIZE_MODE_FIT
                : AspectRatioFrameLayout.RESIZE_MODE_ZOOM;

        if (currentVideoId != null) {
            resizeModeCache.put(currentVideoId, mode);
        }
        currentPlayerView.setResizeMode(mode);

        log("视频方向判定 " + size.width + "x" + size.height
                + " pixelRatio=" + size.pixelWidthHeightRatio
                + " 有效比例=" + String.format("%.3f", ratio)
                + " → " + (ratio >= 1.0f ? "横屏/方形" : "竖屏")
                + " resizeMode=" + modeName(mode));
    }

    @NonNull
    private static String modeName(int mode) {
        switch (mode) {
            case AspectRatioFrameLayout.RESIZE_MODE_FIT:         return "FIT(留黑)";
            case AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH:  return "FIXED_WIDTH";
            case AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT: return "FIXED_HEIGHT";
            case AspectRatioFrameLayout.RESIZE_MODE_FILL:         return "FILL(拉伸)";
            case AspectRatioFrameLayout.RESIZE_MODE_ZOOM:         return "ZOOM(铺满裁切)";
            default: return "UNKNOWN(" + mode + ")";
        }
    }

    // ==================== 预加载窗口 ====================

    private void updatePreloadWindow(int current) {
        int from = windowStart(current);
        int to = windowEnd(current);

        Set<Integer> target = new HashSet<>();
        for (int i = from; i <= to; i++) target.add(i);

        List<MediaItem> toAdd = new ArrayList<>();
        List<Integer> ranking = new ArrayList<>();
        for (int i = from; i <= to; i++) {
            if (!addedIndices.contains(i)) {
                toAdd.add(mediaItems.get(i));
                ranking.add(i);
                addedIndices.add(i);
            }
        }

        List<MediaItem> toRemove = new ArrayList<>();
        for (Integer i : new HashSet<>(addedIndices)) {
            if (!target.contains(i)) {
                toRemove.add(mediaItems.get(i));
                addedIndices.remove(i);
            }
        }

        if (!toRemove.isEmpty()) preloadManager.removeMediaItems(toRemove);
        if (!toAdd.isEmpty())    preloadManager.addMediaItems(toAdd, ranking);
        preloadManager.invalidate();

        log("窗口更新 current=" + current + " 范围=[" + from + "," + to + "]"
                + " 新增=" + toAdd.size() + " 移除=" + toRemove.size()
                + " 管理器持有=" + preloadManager.getSourceCount());
    }

    private int windowStart(int current) {
        return Math.max(0, current - backWindow);
    }

    private int windowEnd(int current) {
        return Math.min(mediaItems.size() - 1, current + forwardWindow);
    }

    private final class WindowStatusControl
            implements TargetPreloadStatusControl<Integer, DefaultPreloadManager.PreloadStatus> {

        private volatile int currentPlayingIndex = 0;

        @Override
        public DefaultPreloadManager.PreloadStatus getTargetPreloadStatus(Integer index) {
            if (index == null) {
                return DefaultPreloadManager.PreloadStatus.PRELOAD_STATUS_NOT_PRELOADED;
            }
            int abs = Math.abs(index - currentPlayingIndex);
            if (abs == 1) {
                return DefaultPreloadManager.PreloadStatus
                        .specifiedRangeLoaded(preloadDurationMs);
            }
            if (abs == 2) {
                return DefaultPreloadManager.PreloadStatus.PRELOAD_STATUS_TRACKS_SELECTED;
            }
            if (abs <= Math.max(4, forwardWindow)) {
                return DefaultPreloadManager.PreloadStatus.PRELOAD_STATUS_SOURCE_PREPARED;
            }
            return DefaultPreloadManager.PreloadStatus.PRELOAD_STATUS_NOT_PRELOADED;
        }
    }

    // ==================== 拖动进度 ====================

    public void onScrubStart(int position) {
        if (position != currentPosition) return;
        isScrubbing = true;
        log("拖动开始 pos=" + position + "，轮询写回已暂停");
    }

    public void onScrub(int position, int progressPercent) {
        if (position != currentPosition) return;
        lastScrubPercent = clamp(progressPercent);
    }

    public void onScrubEnd(int position, int progressPercent) {
        if (position != currentPosition) return;
        int percent = clamp(progressPercent);
        isScrubbing = false;

        long duration = player.getDuration();
        long effectivePos = Math.max(0L, player.getCurrentPosition());
        if (duration > 0) {
            long target = duration * percent / 100L;
            player.seekTo(target);
            if (currentVideoId != null) positionCache.put(currentVideoId, target);
            effectivePos = target;
            log("拖动结束 pos=" + position + " → seekTo " + target + "ms (" + percent + "%)");
        } else {
            log("拖动结束 pos=" + position + "，duration 未就绪，仅记录百分比=" + percent);
        }
        if (progressCallback != null) {
            progressCallback.onProgress(percent, player.getBufferedPercentage());
        }
        // 松手立刻回填拖动后的时间，避免文字滞后一帧
        notifyDuration(effectivePos);
    }

    public void seekToPercent(int percent) {
        ensureAlive();
        long d = player.getDuration();
        if (d <= 0) return;
        player.seekTo(d * clamp(percent) / 100L);
    }

    /**
     * 真实时长优先；播放器还没就绪（直播 / TIME_UNSET）时用
     * ShortVideo.getDurationLong() 的服务端秒数兜底；两者都拿不到返回 0。
     */
    private long effectiveDurationMs(long playerDurationMs) {
        if (playerDurationMs > 0) return playerDurationMs;
        if (currentPosition >= 0 && currentPosition < videos.size()) {
            ShortVideo v = videos.get(currentPosition);
            if (v != null) {
                long sec = v.getDurationLong();
                if (sec > 0) return sec * 1000L;
            }
        }
        return 0L;
    }

    /** 把当前时间与总时长推给宿主；高频调用，不打日志。 */
    private void notifyDuration(long positionMs) {
        if (progressCallback == null) return;
        progressCallback.onDuration(
                Math.max(0L, positionMs),
                effectiveDurationMs(player.getDuration()));
    }

    public boolean isScrubbing() { return isScrubbing; }
    public int getCurrentPosition() { return currentPosition; }

    // ==================== 轮询 / 生命周期 ====================

    public void startProgressUpdates() {
        ensureAlive();
        uiHandler.removeCallbacks(progressRunnable);
        uiHandler.post(progressRunnable);
        log("进度轮询启动，间隔=" + PROGRESS_INTERVAL_MS + "ms");
    }

    public void stopProgressUpdates() {
        uiHandler.removeCallbacks(progressRunnable);
        log("进度轮询停止");
    }

    public void onResume() {
        ensureAlive();
        startProgressUpdates();
        if (currentPosition >= 0 && !player.isPlaying()) player.play();
        log("onResume：恢复播放");
    }

    public void onPause() {
        ensureAlive();
        saveCurrentPosition();
        player.pause();
        stopProgressUpdates();
        log("onPause：暂停播放并保存进度");
    }

    public void pause() {
        ensureAlive();
        saveCurrentPosition();
        player.pause();
    }

    public void resume() {
        ensureAlive();
        if (!player.isPlaying()) player.play();
    }

    public void release() {
        if (released) return;
        released = true;
        stopProgressUpdates();
        saveCurrentPosition();

        player.removeListener(playerListener);
        if (currentPlayerView != null) {
            currentPlayerView.setPlayer(null);
            currentPlayerView = null;
        }
        player.release();
        preloadManager.release();
        addedIndices.clear();
        mediaItems.clear();
        videos.clear();
        positionCache.clear();
        resizeModeCache.clear();
        log("release 完成：ExoPlayer 与 PreloadManager 均已释放（磁盘缓存进程级保留）");
    }

    @NonNull
    public ExoPlayer getPlayer() { return player; }

    // ==================== Player 监听 ====================

    private final Player.Listener playerListener = new Player.Listener() {

        /**
         * ⚠️ 这个回调在【播放线程】上，不在主线程：
         *    DefaultPreloadManager.Builder 默认用内部 THREAD_PRIORITY_AUDIO 线程，
         *    buildExoPlayer() 共享它作为 applicationLooper。
         *    setResizeMode() 是 UI 操作，必须 post 回主线程，否则偶发
         *    CalledFromWrongThreadException / 视觉不刷新。
         */
        @Override
        public void onVideoSizeChanged(@NonNull VideoSize videoSize) {
            uiHandler.post(() -> applyResizeMode(videoSize));
        }

        @Override
        public void onPlaybackStateChanged(int state) {
            switch (state) {
                case Player.STATE_BUFFERING:
                    log("播放状态：缓冲中 pos=" + currentPosition);
                    break;
                case Player.STATE_READY:
                    log("播放状态：就绪 pos=" + currentPosition
                            + " duration=" + player.getDuration() + "ms");
                    break;
                case Player.STATE_ENDED:
                    log("播放状态：结束 pos=" + currentPosition + "（REPEAT_MODE_ONE 会自动循环）");
                    break;
                case Player.STATE_IDLE:
                default:
                    break;
            }
        }

        @Override
        public void onIsPlayingChanged(boolean playing) {
            log("isPlaying=" + playing + " pos=" + currentPosition);
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            String msg = error.getMessage() == null
                    ? error.getClass().getSimpleName() : error.getMessage();
            logE("播放出错 pos=" + currentPosition + " → " + msg, error);
            if (errorCallback != null) errorCallback.onError(currentPosition, msg);
        }
    };

    // ==================== 工具 ====================

    private void ensureAlive() {
        if (released) {
            throw new IllegalStateException("PlaybackController 已 release，不可再使用");
        }
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 100 ? 100 : v);
    }
}