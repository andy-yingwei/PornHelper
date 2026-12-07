package com.example.pornhelper.shortVideo;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pornhelper.R;
import com.example.pornhelper.helper.DebugLog;
import com.example.pornhelper.helper.TripleImageLoader;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 短视频 Feed Adapter（供 ViewPager2 使用）。

 * 职责边界：
 *   · 只做「渲染 + 发事件」：不持有 ExoPlayer、不存进度、不读写数据库、不决定谁播放。
 *   · 播放权唯一入口是 playOnly(pos)，由 ShortVideoFeedView 的页面选中回调驱动；
 *     holder 的 attach/detach 生命周期【不抢播放器】，避免滑到相邻页串音。
 *   · 进度状态归 PlaybackController，本类只提供 updateProgress() 推数值。

 * 保留项：
 *   · DebugLog 打印体系：enableLog(tag) / disableLog()，关键逻辑全中文打印。
 *   · 三路封面鉴权统一交给 TripleImageLoader（与前几批组件同口径），
 *     本类只转发 setAesKeyIv / setCookiesHeaders / clearAuthParams。

 * 标签用 TextView + GradientDrawable 胶囊背景实现，不 new material Chip：
 *   · 规避 setEnsureAccessibleTouchTarget / setEnsureMinTouchTargetSize 的版本差异
 *   · 不被 48dp 最小触摸区撑高，tagsChipHeightDp 写几 dp 就是几 dp
 *   · 不要求宿主主题必须是 MaterialComponents / Material3 后裔

 * 发布成库时需处理的两处宿主依赖：DebugLog、TripleImageLoader。
 *
 * ============================================================
 * [本次迁移] 封面三路 ImageLoader/LoadOption → TripleImageLoader，
 *   TripleImageLoader.java 本身一行不改（用户手上那版：
 *   hideViewWhenUrlEmpty=false、7 处「图像」日志）。
 *
 *   保留不变的部分（逐行核对）：
 *   - showCover=false 或 coverUrl 为空 → 业务层直接
 *     playerView.setDefaultArtwork(placeholder) 后 return，库不参与空 url
 *     分支（库的 GONE / VISIBLE+占位图是给普通 ImageView 用的，与
 *     PlayerView artwork 层语义不同）；
 *   - CoverBridge（不 attach 的 AppCompatImageView）继续作为加载目标，
 *     它是 ImageView 子类，可直接传给 TripleImageLoader.load()；
 *     未 attach → getLayoutParams() 为 null，库里的 override 尺寸分支
 *     天然跳过，不需要配置；
 *   - 回调里的防复用校验（pos 有效 + videoId 与 token 一致）原样保留；
 *   - refreshCovers() 仍走 PAYLOAD_COVER 局部刷新；
 *   - 上一轮的进度条时长文字（tvDuration / updateDuration /
 *     formatDuration / applyDurationHint）全部保留。
 *
 *   删除：aesKey/aesIv/cookies/headers 四个字段、buildLoadOption()、
 *         ImageLoader / LoadOption / HashMap 三个 import。
 *   新增：coverLoader 实例、applyLoaderConfig()、构造里挂一次 LogCallback，
 *         enableLog/disableLog 同步库开关，setConfig 时同步库 Config。
 *
 *   [必须知道的三条语义差异，不猜、按库源码列出]
 *   1) 原第1路是把 key/iv 放进 HTTP 头 X-Aes-Key / X-Aes-Iv 交给服务端
 *      或拦截器；库第1路是 loadAesBitmap(...) 客户端解密位图。
 *      如果服务端返回的是普通图、只靠 key 头鉴权，迁移后会被当密文解密
 *      而失败 —— 这是行为变化，不是 bug 修复，需要业务侧确认。
 *   2) 原第3路固定注入 User-Agent: Mozilla/5.0 (Linux; Android)；
 *      库普通路 newOption() 不加任何默认头，UA 会消失。同理 AES 路
 *      （库 setAesKeyIv 会清 cookies/headers）也不再带 UA。
 *      若服务端依赖 UA，请在网络层/拦截器统一加，本类不擅自塞 workaround。
 *   3) 原三路共用 new LoadOption().forList() + addHeaders；库 newOption()
 *      还会按 Config 加 placeholder / error / round(0) / skipMemoryCache /
 *      diskCacheStrategy。这里 Config 只给了 placeholder=error=
 *      config.coverPlaceholderRes，其余保持库默认，与原来基本等价。
 *      日志文案由本类的「第X路」变为库统一的「图像加载模式: ...」。
 *   4) coverPlaceholderRes == 0 时，原逻辑异常分支会
 *      setDefaultArtwork(null) 清空；库 applyError() 有 errorResId!=0
 *      保护，什么都不做 → artwork 可能保留上一条视频的图。
 *      Builder 给 coverPlaceholderRes 注入一个本地兜底 drawable 即可消除，
 *      本类不擅自塞 workaround。
 *
 * 对外 public API 零增减。
 * ============================================================
 */
@UnstableApi   // 用到 PlayerView.ARTWORK_DISPLAY_MODE_*；仅 lint 标记，不影响编译
public final class ShortViewAdapter
        extends ListAdapter<ShortVideo, ShortViewAdapter.VideoHolder> {

    private static final String DEFAULT_TAG = "Test";
    private static final Object PAYLOAD_CONFIG = new Object();
    private static final Object PAYLOAD_COVER = new Object();

    private static final DiffUtil.ItemCallback<ShortVideo> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<ShortVideo>() {
                @Override
                public boolean areItemsTheSame(@NonNull ShortVideo o, @NonNull ShortVideo n) {
                    return TextUtils.equals(o.getVideoId(), n.getVideoId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull ShortVideo o, @NonNull ShortVideo n) {
                    return o.isContentSame(n);
                }
            };

    // ==================== 打印体系（原样保留） ====================
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        this.enabled = true;
        DebugLog.enableLog();
        String realTag = (tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG;
        debugLog = new DebugLog(realTag);
        // 库日志与本类用同一个 tag；callback 已在构造里挂好
        coverLoader.enableLog(realTag);
        log("日志已开启，tag=" + realTag);
    }

    public void disableLog() {
        log("日志已关闭");
        this.enabled = false;
        // 库 logD/W/E 第一行判 logEnabled，关掉后不会再转发到 callback
        coverLoader.disableLog();
    }

    private void log(String msg) {
        if (enabled && debugLog != null) debugLog.d(msg);
    }

    private void logE(String msg, Throwable t) {
        if (enabled && debugLog != null) debugLog.e(msg, t);
    }

    // ==================== 封面三路加载（统一交给 TripleImageLoader） ====================
    private final TripleImageLoader coverLoader = new TripleImageLoader();

    public void setAesKeyIv(String key, String iv) {
        coverLoader.setAesKeyIv(key, iv);
        log("封面鉴权切换为【第1路 AES key/iv】，后续封面加载生效");
    }

    public void setCookiesHeaders(Map<String, String> cookies, Map<String, String> headers) {
        coverLoader.setCookiesHeaders(cookies, headers);
        log("封面鉴权切换为【第2路 cookies + headers】，后续封面加载生效");
    }

    public void clearAuthParams() {
        coverLoader.clearAuthParams();
        log("封面鉴权已清空，回退到【第3路 普通加载】");
    }

    /**
     * 构造 / 换肤时同步一次库 Config。
     * 只给占位图与错误图（都用 coverPlaceholderRes）：库空 url 分支不会
     * 走到（Adapter 已前置拦截），异常兜底 applyError() 会用它。
     * coverPlaceholderRes != 0 时，效果与原 loadCover 的
     * 「加载异常 → setDefaultArtwork(placeholder)」一致；
     * 为 0 时库 applyError() 有 !=0 保护会跳过，见类注释差异 4。
     * roundRadius / override / skipMemoryCache / diskCacheStrategy 全保持库默认。
     */
    private void applyLoaderConfig() {
        coverLoader.setConfig(new TripleImageLoader.Config()
                .placeholder(config.coverPlaceholderRes)
                .error(config.coverPlaceholderRes)
                .hideViewWhenUrlEmpty(false));
    }

    /** 运行中切换鉴权后，显式调这个只重载封面，不刷样式、不打断播放 */
    public void refreshCovers() {
        log("主动重载全部封面，条数=" + getCurrentList().size());
        notifyItemRangeChanged(0, getCurrentList().size(), PAYLOAD_COVER);
    }

    // ==================== 对外回调 ====================

    /** 播放权唯一入口 */
    public interface OnVideoPlayCallback {
        void onAttachPlayer(int position, PlayerView playerView, String videoUrl);
    }

    public interface OnItemClickListener {
        void onItemClick(ShortVideo item, int position);
    }

    /** 点赞：返回切换后的状态，持久化由宿主做 */
    public interface OnLikeActionListener {
        void onLikeClick(ShortVideo item, boolean willLike);
    }

    /** 收藏：返回切换后的状态，持久化由宿主做 */
    public interface OnFavoriteActionListener {
        void onFavoriteClick(ShortVideo item, boolean willFav);
    }

    /** position = 该 ShortVideo 在列表中的 adapter 序号；tag = 被点标签文本 */
    public interface OnTagClickListener {
        void onTagClick(ShortVideo item, int position, String tag);
    }

    /** 拖动事件转发给 FeedView → Controller；Adapter 不 seek、不缓存 */
    public interface OnProgressScrubListener {
        void onScrubStart(int position);
        void onScrub(int position, int progress);
        void onScrubEnd(int position, int progress);
    }

    private OnVideoPlayCallback playCallback;
    private OnItemClickListener itemClickListener;
    private OnLikeActionListener likeListener;
    private OnFavoriteActionListener favoriteListener;
    private OnTagClickListener tagClickListener;
    private OnProgressScrubListener scrubListener;

    public void setOnVideoPlayCallback(@Nullable OnVideoPlayCallback v) { playCallback = v; }
    public void setOnItemClickListener(@Nullable OnItemClickListener v) { itemClickListener = v; }
    public void setOnLikeActionListener(@Nullable OnLikeActionListener v) { likeListener = v; }
    public void setOnFavoriteActionListener(@Nullable OnFavoriteActionListener v) { favoriteListener = v; }
    public void setOnTagClickListener(@Nullable OnTagClickListener v) { tagClickListener = v; }
    public void setOnProgressScrubListener(@Nullable OnProgressScrubListener v) { scrubListener = v; }

    // ==================== 状态 ====================

    @NonNull
    private ShortViewConfig config;
    private RecyclerView recyclerView;

    /** 横屏自动隐藏用：true=按 config 正常显示 overlay UI，false=临时全部隐藏 */
    private boolean overlayUiVisible = true;

    @NonNull
    public ShortViewConfig getConfig() { return config; }

    public ShortViewAdapter(@Nullable List<ShortVideo> list, @Nullable ShortViewConfig config) {
        super(DIFF_CALLBACK);
        this.config = config != null ? config : ShortViewConfig.getDefault();
        this.debugLog = new DebugLog(DEFAULT_TAG);

        // 库日志统一转发到本类 debugLog；匿名类读实例字段，换 tag 自动跟随。
        // 库 logEnabled 默认 false，未开日志时零输出。
        coverLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { log(msg); }
            @Override public void w(String msg) {
                if (enabled && debugLog != null) debugLog.w(msg);
            }
            @Override public void e(String msg, Throwable t) { logE(msg, t); }
        });
        applyLoaderConfig();

        log("Adapter 创建，config=" + briefConfig(config));
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    public ShortViewAdapter(@Nullable List<ShortVideo> list) {
        this(list, null);
    }

    /** 喂数据；900 条一次性提交即可，实际只有视窗 + 离屏 holder 存活 */
    public void updateData(@Nullable List<ShortVideo> list) {
        updateData(list, null);
    }

    /** 带 commit 回调：submitList 是异步的，FeedView 要等提交完才有 holder 起播 */
    public void updateData(@Nullable List<ShortVideo> list, @Nullable Runnable onCommitted) {
        List<ShortVideo> newList = (list == null || list.isEmpty())
                ? new ArrayList<>() : new ArrayList<>(list);
        log("喂数据 submitList，条数=" + newList.size());
        submitList(newList, () -> {
            log("submitList 提交完成，条数=" + newList.size() + "，可以起播");
            if (onCommitted != null) onCommitted.run();
        });
    }

    /** 运行时换肤：只刷样式，不重载封面、不碰播放器绑定、不打断播放 */
    public void setConfig(@NonNull ShortViewConfig newConfig) {
        this.config = newConfig;
        applyLoaderConfig();   // 换肤时同步占位/错误图，仍不重载封面
        log("换肤 setConfig，" + briefConfig(newConfig) + "，走 payload 局部刷新");
        notifyItemRangeChanged(0, getCurrentList().size(), PAYLOAD_CONFIG);
    }

    // ==================== RecyclerView 生命周期 ====================

    @Override
    public void onAttachedToRecyclerView(@NonNull RecyclerView rv) {
        super.onAttachedToRecyclerView(rv);
        this.recyclerView = rv;
        log("Adapter 已挂载到 RecyclerView");
    }

    @Override
    public void onDetachedFromRecyclerView(@NonNull RecyclerView rv) {
        super.onDetachedFromRecyclerView(rv);
        this.recyclerView = null;
        log("Adapter 已从 RecyclerView 卸载，清空 holder 引用");
    }

    // 刻意不 override onViewAttachedToWindow / onViewDetachedFromWindow 去 attach 播放器：
    // 那是早期「滑到相邻页就播错视频声音」的根因，播放权只归 onPageSelected。

    @NonNull
    @Override
    public VideoHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.adapter_short_video, parent, false);
        final VideoHolder h = new VideoHolder(view);
        log("创建 ViewHolder，已把 VideoProgressView 注入 progressHost");

        h.progressView.applyConfig(config);
        h.progressView.setOnScrubListener(new VideoProgressView.OnScrubListener() {
            @Override
            public void onScrubStart() {
                int p = h.getBindingAdapterPosition();
                log("进度条拖动开始 pos=" + p + "（Controller 应关闭翻页手势）");
                if (p >= 0 && scrubListener != null) scrubListener.onScrubStart(p);
            }

            @Override
            public void onScrub(int progress) {
                int p = h.getBindingAdapterPosition();
                // MOVE 高频，这里不逐帧打印；需要逐帧跟踪可放开下一行：
                // log("进度条拖动中 pos=" + p + " progress=" + progress);
                if (p >= 0 && scrubListener != null) scrubListener.onScrub(p, progress);
            }

            @Override
            public void onScrubEnd(int progress) {
                int p = h.getBindingAdapterPosition();
                log("进度条拖动结束 pos=" + p + " progress=" + progress
                        + "（Controller 应 seekTo 并恢复翻页手势）");
                if (p >= 0 && scrubListener != null) scrubListener.onScrubEnd(p, progress);
            }
        });

        h.itemView.setOnClickListener(v -> {
            int p = validPos(h);
            if (p < 0) return;
            log("整页点击 pos=" + p);
            if (itemClickListener != null) itemClickListener.onItemClick(getItem(p), p);
        });

        h.ivLike.setOnClickListener(v -> {
            int p = validPos(h);
            if (p < 0) return;
            ShortVideo item = getItem(p);
            if (item == null) return;
            boolean will = !isTrue(item.getIsLiked());
            item.setIsLiked(will ? "true" : "false");
            applyLikeIcon(h, item, config);
            log("点赞切换 pos=" + p + " videoId=" + item.getVideoId()
                    + " → " + (will ? "已点赞" : "取消点赞") + "，等待宿主持久化");
            if (likeListener != null) likeListener.onLikeClick(item, will);
        });

        h.ivFavorite.setOnClickListener(v -> {
            int p = validPos(h);
            if (p < 0) return;
            ShortVideo item = getItem(p);
            if (item == null) return;
            boolean will = !isTrue(item.getIsFavorite());
            item.setIsFavorite(will ? "true" : "false");
            applyFavoriteIcon(h, item, config);
            log("收藏切换 pos=" + p + " videoId=" + item.getVideoId()
                    + " → " + (will ? "收藏" : "取消收藏") + "，等待宿主持久化");
            if (favoriteListener != null) favoriteListener.onFavoriteClick(item, will);
        });

        return h;
    }

    @Override
    public void onBindViewHolder(@NonNull VideoHolder h, int position) {
        ShortVideo item = getItem(position);
        if (item == null) return;
        log("完整 bind pos=" + position + " videoId=" + item.getVideoId());
        applyConfig(h, item);
        applyDurationHint(h, item);   // 先用服务端秒数显示总时长，实时值由 Controller 覆盖
        loadCover(h, item);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoHolder h, int position,
                                 @NonNull List<Object> payloads) {
        if (payloads.isEmpty()) {
            super.onBindViewHolder(h, position, payloads);
            return;
        }
        boolean needConfig = false;
        boolean needCover = false;
        boolean needFull = false;
        for (Object p : payloads) {
            if (p == PAYLOAD_CONFIG) needConfig = true;
            else if (p == PAYLOAD_COVER) needCover = true;
            else { needFull = true; break; }
        }
        if (needFull) {
            super.onBindViewHolder(h, position, payloads);
            return;
        }
        ShortVideo item = getItem(position);
        if (item == null) return;
        if (needConfig) {
            log("payload 换肤 pos=" + position + "：只刷样式，不重载封面、不碰播放器");
            applyConfig(h, item);
        }
        if (needCover) {
            log("payload 重载封面 pos=" + position + "：只重走三路加载，不刷样式");
            loadCover(h, item);
        }
    }

    // ==================== 对外：播放 / 进度 ====================

    /** FeedView 在页面选中时唯一调用的播放入口 */
    public void playOnly(int position) {
        if (position < 0 || position >= getCurrentList().size()) {
            log("playOnly 跳过：position 越界 pos=" + position);
            return;
        }
        ShortVideo item = getItem(position);
        VideoHolder h = findHolder(position);
        if (h == null || item == null || TextUtils.isEmpty(item.getVideoUrl())) {
            log("playOnly 跳过：holder 未就绪或 videoUrl 为空 pos=" + position);
            return;
        }
        log("播放权 → pos=" + position + " videoId=" + item.getVideoId()
                + " url=" + item.getVideoUrl());
        if (playCallback != null) {
            playCallback.onAttachPlayer(position, h.playerView, item.getVideoUrl());
        }
    }

    /** Controller 轮询后的唯一推送入口；本类不缓存、不判断 isScrubbing（由 View 自己挡） */
    public void updateProgress(int position, int progressPercent, int bufferedPercent) {
        VideoHolder h = findHolder(position);
        if (h != null) h.progressView.update(progressPercent, bufferedPercent);
    }

    /**
     * Controller 的 onDuration 推送入口。高频（200ms）调用，只 setText / 显隐，
     * 不碰样式、不重设 LayoutParams、不打日志。
     */
    public void updateDuration(int position, long positionMs, long durationMs) {
        VideoHolder h = findHolder(position);
        if (h != null) applyDurationText(h, positionMs, durationMs);
    }

    /** seek 完成后立即回填，避免松手回跳一帧 */
    public void setProgress(int position, int progressPercent) {
        VideoHolder h = findHolder(position);
        if (h != null) h.progressView.setProgress(progressPercent);
    }

    // ==================== 样式总入口 ====================

    private void applyConfig(@NonNull VideoHolder h, @NonNull ShortVideo item) {
        Context ctx = h.itemView.getContext();
        ShortViewConfig c = config;

        applyArtworkMode(h, c);
        applyRightActions(h, ctx, c);
        applyBottomInsets(h, ctx, c);
        applyGradient(h, ctx, c);
        applyLeftInfo(h, item, c);
        applyIcons(h, item, ctx, c);
        buildTags(h, item, ctx, c);
        applyProgressHost(h, ctx, c);
        applyOverlayUiVisibility(h);   // ★ 放最后：隐藏态下任何 rebind 都不让 UI 自己冒出来
    }

    // ==================== 横屏自动隐藏：overlay UI 轻量显隐 ====================

    /**
     * 横屏自动隐藏 / 触碰唤回的轻量开关。
     * 只遍历 ViewPager2 里存活的 holder（视窗 + 离屏各一页，通常 2~3 个），
     * 不改 config、不走 DiffUtil、不重载封面、不碰播放器绑定、不打断播放。
     *
     * 恢复显示时重新走 applyConfig()，因此严格尊重当前 config 的
     * showLeftInfo / showRightActions / showGradientMask / showProgressBar，
     * 不会把宿主本来设成 false 的项错误地显示出来。
     */
    public void setOverlayUiVisible(boolean visible) {
        if (this.overlayUiVisible == visible) return;
        this.overlayUiVisible = visible;
        log("overlay UI 显隐=" + visible);
        if (recyclerView == null) return;
        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            RecyclerView.ViewHolder vh =
                    recyclerView.getChildViewHolder(recyclerView.getChildAt(i));
            if (!(vh instanceof VideoHolder)) continue;
            VideoHolder h = (VideoHolder) vh;
            int pos = h.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION || pos >= getCurrentList().size()) continue;
            ShortVideo item = getItem(pos);
            if (item == null) continue;
            if (visible) applyConfig(h, item);   // 按 config 完整恢复
            else hideOverlayUi(h);               // 直接 GONE
        }
    }

    /** bind / 换肤 / payload 刷新时兜底：隐藏态不被 applyConfig 打破 */
    private void applyOverlayUiVisibility(@NonNull VideoHolder h) {
        if (!overlayUiVisible) hideOverlayUi(h);
    }

    /** 只隐藏浮动 UI，绝不碰 playerView 与 artwork 层 */
    private void hideOverlayUi(@NonNull VideoHolder h) {
        h.layoutLeftInfo.setVisibility(View.GONE);
        h.layoutRightActions.setVisibility(View.GONE);
        h.gradientTop.setVisibility(View.GONE);
        h.gradientBottom.setVisibility(View.GONE);
        h.progressHost.setVisibility(View.GONE);
        h.tvDuration.setVisibility(View.GONE);   // 横屏自动隐藏时与进度条同进同出
    }

    /**
     * ★★★ 核心逻辑：隐藏上方项，下方自动顶上来 ★★★
     *
     * 结构前提（adapter_short_video.xml 已保证）：
     *   layoutRightActions 是 vertical LinearLayout，5 个动作项是【平级、同构直接子容器】，
     *   XML 里【不写任何 layout_marginTop】。
     *
     * 做法：
     *   1) showRightActions 控制整区 GONE；
     *   2) showXxx 控制单项 GONE —— LinearLayout.onMeasure 跳过 GONE 子 View，后面自然上移；
     *   3) 每次按【当前可见序列】重算 topMargin：第 1 个可见项 = 0，其余 = rightActionSpacingDp。
     *      若把间距写死在 XML，隐藏第一项后第二项会带着 marginTop 顶到最上面，出现空白，
     *      看起来就是「没顶到位」——这是最容易踩的坑。
     */
    private void applyRightActions(@NonNull VideoHolder h, @NonNull Context ctx,
                                   @NonNull ShortViewConfig c) {
        LinearLayout host = h.layoutRightActions;
        host.setVisibility(c.showRightActions ? View.VISIBLE : View.GONE);
        if (!c.showRightActions) {
            log("右侧动作栏：整区隐藏（showRightActions=false）");
            return;
        }

        ViewGroup[] items = {
                h.layoutAvatar, h.layoutLike, h.layoutComment, h.layoutFavorite, h.layoutShare
        };
        String[] names = {"Avatar", "Like", "Comment", "Favorite", "Share"};
        boolean[] shows = {
                c.showAvatar, c.showLike, c.showComment, c.showFavorite, c.showShare
        };

        int gap = dp2px(ctx, c.rightActionSpacingDp);
        boolean firstVisible = true;
        StringBuilder seq = new StringBuilder("右侧动作栏可见序列=[");

        for (int i = 0; i < items.length; i++) {
            View v = items[i];
            boolean show = shows[i];
            v.setVisibility(show ? View.VISIBLE : View.GONE);

            // 父容器是 LinearLayout，必须 cast 成 LinearLayout.LayoutParams
            ViewGroup.LayoutParams raw = v.getLayoutParams();
            if (!(raw instanceof LinearLayout.LayoutParams)) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
            if (show) {
                lp.topMargin = firstVisible ? 0 : gap;
                firstVisible = false;
                if (seq.charAt(seq.length() - 1) != '[') seq.append(", ");
                seq.append(names[i]).append("(top=").append(lp.topMargin).append("px)");
            } else {
                lp.topMargin = 0;
            }
            v.setLayoutParams(lp);
        }
        seq.append("]，间距=").append(c.rightActionSpacingDp).append("dp / ").append(gap).append("px");
        log(seq.toString());
    }

    private void applyBottomInsets(@NonNull VideoHolder h, @NonNull Context ctx,
                                   @NonNull ShortViewConfig c) {
        int inset = dp2px(ctx, c.bottomInsetDp);
        setBottomMargin(h.layoutRightActions, inset);
        setBottomMargin(h.layoutLeftInfo, inset);
        // progressHost 单独贴底（bottomMargin=0），信息区在它上方 bottomInsetDp
    }

    private void setBottomMargin(@NonNull View v, int px) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            ((FrameLayout.LayoutParams) lp).bottomMargin = px;
            v.setLayoutParams(lp);
        }
    }

    private void applyGradient(@NonNull VideoHolder h, @NonNull Context ctx,
                               @NonNull ShortViewConfig c) {
        int visible = c.showGradientMask ? View.VISIBLE : View.GONE;
        h.gradientTop.setVisibility(visible);
        h.gradientBottom.setVisibility(visible);
        if (!c.showGradientMask) return;

        int heightPx = dp2px(ctx, c.gradientHeightDp);
        setHeight(h.gradientTop, heightPx);
        setHeight(h.gradientBottom, heightPx);

        // 代码生成渐变，零 drawable 文件，颜色随 Config 走
        h.gradientTop.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{c.gradientTopColor, Color.TRANSPARENT}));
        h.gradientBottom.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{c.gradientBottomColor, Color.TRANSPARENT}));
    }

    private void setHeight(@NonNull View v, int px) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            ((FrameLayout.LayoutParams) lp).height = px;
            v.setLayoutParams(lp);
        }
    }

    private void applyLeftInfo(@NonNull VideoHolder h, @NonNull ShortVideo item,
                               @NonNull ShortViewConfig c) {
        h.layoutLeftInfo.setVisibility(c.showLeftInfo ? View.VISIBLE : View.GONE);

        h.tvAuthorName.setVisibility(c.showAuthorName ? View.VISIBLE : View.GONE);
        h.tvAuthorName.setText(nvl(item.getAuthorName()));
        h.tvAuthorName.setTextColor(c.authorTextColor);
        h.tvAuthorName.setTextSize(TypedValue.COMPLEX_UNIT_SP, c.authorTextSizeSp);

        h.tvTitle.setVisibility(c.showTitle ? View.VISIBLE : View.GONE);
        h.tvTitle.setText(nvl(item.getTitle()));
        h.tvTitle.setTextColor(c.titleTextColor);
        h.tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, c.titleTextSizeSp);

        h.tvLikeCount.setText(item.getLikeCount() == null ? c.defaultLikeText : item.getLikeCount());
        h.tvCommentCount.setText(item.getCommentCount() == null ? c.defaultCommentText : item.getCommentCount());
        h.tvFavoriteCount.setText(item.getShareCount() == null ? c.defaultFavoriteText : item.getShareCount());
        applyCountStyle(h.tvLikeCount, c);
        applyCountStyle(h.tvCommentCount, c);
        applyCountStyle(h.tvFavoriteCount, c);
    }

    private void applyCountStyle(@NonNull TextView tv, @NonNull ShortViewConfig c) {
        tv.setTextColor(c.countTextColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, c.countTextSizeSp);
    }

    private void applyIcons(@NonNull VideoHolder h, @NonNull ShortVideo item,
                            @NonNull Context ctx, @NonNull ShortViewConfig c) {
        applyIcon(h.ivAvatar, c.avatarIconRes, c.avatarSizeDp, ctx);
        applyIcon(h.ivComment, c.commentIconRes, c.iconSizeDp, ctx);
        applyIcon(h.ivShare, c.shareIconRes, c.iconSizeDp, ctx);
        applyLikeIcon(h, item, c);
        applyFavoriteIcon(h, item, c);
    }

    private void applyIcon(@NonNull ImageView iv, int res, int sizeDp, @NonNull Context ctx) {
        if (res != 0) iv.setImageResource(res);
        else iv.setImageDrawable(null);

        int px = dp2px(ctx, sizeDp);
        ViewGroup.LayoutParams lp = iv.getLayoutParams();
        if (lp == null) lp = new LinearLayout.LayoutParams(px, px);
        lp.width = px;
        lp.height = px;
        iv.setLayoutParams(lp);             // 传回原对象，保持 LayoutParams 具体类型
    }

    private void applyLikeIcon(@NonNull VideoHolder h, @NonNull ShortVideo item,
                               @NonNull ShortViewConfig c) {
        int res = (isTrue(item.getIsLiked()) && c.likedIconRes != 0)
                ? c.likedIconRes : c.likeIconRes;
        applyIcon(h.ivLike, res, c.iconSizeDp, h.itemView.getContext());
    }

    private void applyFavoriteIcon(@NonNull VideoHolder h, @NonNull ShortVideo item,
                                   @NonNull ShortViewConfig c) {
        int res = (isTrue(item.getIsFavorite()) && c.favoritedIconRes != 0)
                ? c.favoritedIconRes : c.favoriteIconRes;
        applyIcon(h.ivFavorite, res, c.iconSizeDp, h.itemView.getContext());
    }

    /**
     * 标签：TextView + GradientDrawable 胶囊，替代 material Chip。
     * 修复 setEnsureAccessibleTouchTarget(false) 无法解析的问题，且各 Material 版本通用。
     * ChipGroup 只是个容器，对普通 View 同样做换行布局。
     */
    private void buildTags(@NonNull VideoHolder h, @NonNull ShortVideo item,
                           @NonNull Context ctx, @NonNull ShortViewConfig c) {
        h.chipGroupTags.removeAllViews();
        h.chipGroupTags.setVisibility(c.showTags ? View.VISIBLE : View.GONE);
        if (!c.showTags || item.getTags() == null || item.getTags().isEmpty()) return;

        int total = item.getTags().size();
        int max = Math.min(total, Math.max(0, c.maxTagsCount));
        int tagH = dp2px(ctx, c.tagsChipHeightDp);
        int pos = h.getBindingAdapterPosition();
        log("标签渲染 pos=" + pos + " 原始=" + total + " 个，截断后=" + max + " 个");

        for (int i = 0; i < max; i++) {
            final int tagIndex = i;
            final String tag = item.getTags().get(i);
            if (tag == null) continue;

            TextView chip = new TextView(ctx);
            chip.setText(tag);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, c.tagsTextSizeSp);
            chip.setTextColor(c.tagsTextColor);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setEllipsize(TextUtils.TruncateAt.END);
            chip.setIncludeFontPadding(false);
            chip.setPadding(dp2px(ctx, 10), 0, dp2px(ctx, 10), 0);
            chip.setBackground(makeTagBackground(c, tagH));

            // 先 addView 让 ChipGroup 生成正确类型的 LayoutParams，再改宽高，
            // 避免直接 new ChipGroup.LayoutParams(int,int) 在各版本签名不一致
            h.chipGroupTags.addView(chip);
            ViewGroup.LayoutParams lp = chip.getLayoutParams();
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.height = tagH;
            chip.setLayoutParams(lp);

            chip.setOnClickListener(v -> {
                int p = validPos(h);
                if (p < 0) return;
                log("标签点击 pos=" + p + "（视频序号）tagIndex=" + tagIndex
                        + "（tags 下标）tag=" + tag);
                if (tagClickListener != null) {
                    tagClickListener.onTagClick(getItem(p), p, tag);
                }
            });
        }
    }

    /** 胶囊背景：颜色来自 Config，零 drawable 文件，与渐变遮罩同一套做法 */
    @NonNull
    private static GradientDrawable makeTagBackground(@NonNull ShortViewConfig c,
                                                      int tagHeightPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(c.tagsChipBackgroundColor);
        d.setCornerRadius(tagHeightPx / 2f);   // 半径 = 高度一半 → 胶囊
        return d;
    }

    private void applyProgressHost(@NonNull VideoHolder h, @NonNull Context ctx,
                                   @NonNull ShortViewConfig c) {
        ViewGroup.LayoutParams lp = h.progressHost.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            ((FrameLayout.LayoutParams) lp).height = dp2px(ctx, c.progressTouchHeightDp);
            h.progressHost.setLayoutParams(lp);
        }
        h.progressHost.setVisibility(c.showProgressBar ? View.VISIBLE : View.GONE);
        h.progressView.applyConfig(c);

        // 时长文字：样式/位置/显隐由 config 驱动，只在 bind / 换肤时设一次
        h.tvDuration.setTextColor(c.durationTextColor);
        h.tvDuration.setTextSize(TypedValue.COMPLEX_UNIT_SP, c.durationTextSizeSp);
        ViewGroup.LayoutParams raw = h.tvDuration.getLayoutParams();
        if (raw instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams dlp = (FrameLayout.LayoutParams) raw;
            dlp.bottomMargin = dp2px(ctx, c.progressTouchHeightDp + c.durationTextMarginDp);
            dlp.rightMargin = dp2px(ctx, c.durationTextEndMarginDp);
            h.tvDuration.setLayoutParams(dlp);
        }
        h.tvDuration.setVisibility(
                (c.showProgressBar && c.showDurationText) ? View.VISIBLE : View.GONE);
    }

    /** 封面模式：数值与 PlayerView.ARTWORK_DISPLAY_MODE_* 对齐 */
    private void applyArtworkMode(@NonNull VideoHolder h, @NonNull ShortViewConfig c) {
        int mode;
        if (!c.showCover || c.coverArtworkMode == ShortViewConfig.COVER_ARTWORK_OFF) {
            mode = PlayerView.ARTWORK_DISPLAY_MODE_OFF;
        } else if (c.coverArtworkMode == ShortViewConfig.COVER_ARTWORK_FIT) {
            mode = PlayerView.ARTWORK_DISPLAY_MODE_FIT;
        } else {
            mode = PlayerView.ARTWORK_DISPLAY_MODE_FILL;
        }
        h.playerView.setArtworkDisplayMode(mode);
    }

    // ==================== 封面：三路加载（保留 ImageLoader / LoadOption） ====================

    /**
     * 封面走 PlayerView 内置 artwork 层，没有平级 ImageView。
     *
     * 三路判定 / LoadOption 组装 / 异常兜底全部交给 TripleImageLoader。
     * 技术说明：
     *   PlayerView.setDefaultArtwork() 只吃 Drawable，而库的 load() 吃 ImageView。
     *   这里继续用【不挂到布局】的 CoverBridge（AppCompatImageView 子类，
     *   即 ImageView）作为加载目标，覆盖 setImageDrawable 把结果转成
     *   Drawable 注入 artwork。
     */
    private void loadCover(@NonNull VideoHolder h, @NonNull ShortVideo item) {
        Context ctx = h.itemView.getContext();
        Drawable placeholder = resolvePlaceholder(ctx);
        String token = item.getVideoId();

        // 空 url / 关闭封面：业务层自己设兜底 drawable 并 return。
        // 不交给库 —— 库的空 url 分支是 GONE 或 VISIBLE+setImageResource，
        // 面向普通 ImageView，与 artwork 层语义不同。
        if (!config.showCover || TextUtils.isEmpty(item.getCoverUrl())) {
            h.playerView.setDefaultArtwork(placeholder);
            log("封面跳过：showCover=" + config.showCover
                    + " coverUrl 为空=" + TextUtils.isEmpty(item.getCoverUrl())
                    + " videoId=" + token + "，使用兜底 drawable");
            return;
        }

        CoverBridge bridge = new CoverBridge(ctx);
        bridge.setCallback(d -> {
            int pos = h.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION || pos >= getCurrentList().size()) {
                log("封面回调丢弃：holder 已离窗，videoId=" + token);
                return;
            }
            ShortVideo cur = getItem(pos);
            if (cur == null || !TextUtils.equals(cur.getVideoId(), token)) {
                log("封面回调丢弃：holder 已复用给别的视频，期望 videoId=" + token
                        + " 实际=" + (cur == null ? "null" : cur.getVideoId()));
                return;
            }
            h.playerView.setDefaultArtwork(d);
            log("封面已注入 PlayerView artwork，pos=" + pos + " videoId=" + token);
        });

        try {
            // CoverBridge 是 ImageView 子类，可直接传；它未 attach，
            // getLayoutParams() 为 null，库里的 override 尺寸分支会安全跳过。
            // 带 position 的重载让库日志带上「位置=」。
            coverLoader.load(ctx, bridge, item.getCoverUrl(),
                    h.getBindingAdapterPosition());
            log("封面开始加载，videoId=" + token + " url=" + item.getCoverUrl());
        } catch (Exception e) {
            // 库内部三路已各自 try/catch；这里是兜底，保持原逻辑的清空语义
            logE("封面加载异常，回退兜底 drawable，videoId=" + token, e);
            h.playerView.setDefaultArtwork(placeholder);
        }
    }

    @Nullable
    private Drawable resolvePlaceholder(@NonNull Context ctx) {
        return config.coverPlaceholderRes != 0
                ? ctx.getDrawable(config.coverPlaceholderRes) : null;
    }

    /** 不 attach 到窗口的加载桥：把 ImageLoader 的 ImageView 结果转成 Drawable */
    private static final class CoverBridge extends AppCompatImageView {
        interface Callback {
            void onDrawable(@NonNull Drawable d);
        }

        @Nullable
        private Callback callback;

        CoverBridge(Context context) {
            super(context);
        }

        void setCallback(@Nullable Callback cb) {
            this.callback = cb;
        }

        @Override
        public void setImageDrawable(@Nullable Drawable drawable) {
            super.setImageDrawable(drawable);
            if (drawable != null && callback != null) {
                callback.onDrawable(drawable);
            }
        }
    }

    // ==================== 工具 ====================

    @Nullable
    private VideoHolder findHolder(int position) {
        if (recyclerView == null) return null;
        RecyclerView.ViewHolder vh = recyclerView.findViewHolderForAdapterPosition(position);
        return vh instanceof VideoHolder ? (VideoHolder) vh : null;
    }

    private int validPos(@NonNull VideoHolder h) {
        int p = h.getBindingAdapterPosition();
        return (p == RecyclerView.NO_POSITION || p >= getCurrentList().size()) ? -1 : p;
    }

    private static String briefConfig(@NonNull ShortViewConfig c) {
        return "右栏=" + c.showRightActions
                + " 左信息=" + c.showLeftInfo
                + " 进度条=" + c.showProgressBar
                + " 封面=" + c.showCover
                + " 间距=" + c.rightActionSpacingDp + "dp";
    }

    private static int dp2px(@NonNull Context ctx, int dp) {
        return Math.round(ctx.getResources().getDisplayMetrics().density * dp);
    }

    private static boolean isTrue(@Nullable String s) {
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    @NonNull
    private static String nvl(@Nullable String s) {
        return s == null ? "" : s;
    }

    // ==================== 进度条时长文字 ====================

    /** bind 时用服务端 duration（秒）先给出总时长，避免离屏页空白 / 残留旧值。 */
    private void applyDurationHint(@NonNull VideoHolder h, @NonNull ShortVideo item) {
        if (!config.showDurationText || !config.showProgressBar) return;
        long sec = item.getDurationLong();
        applyDurationText(h, 0L, sec > 0 ? sec * 1000L : 0L);
    }

    private void applyDurationText(@NonNull VideoHolder h, long positionMs, long durationMs) {
        ShortViewConfig c = config;
        if (!c.showDurationText || !c.showProgressBar) return;
        // 显隐只由 applyProgressHost() / hideOverlayUi() 管。
        // 这里绝不改可见性：200ms 轮询会把横屏自动隐藏态下已 GONE 的
        // 时长文字又点亮。只写文字内容即可。
        if (durationMs <= 0) {
            h.tvDuration.setText("--:--");           // 直播 / 时长未就绪
            return;
        }
        String total = formatDuration(durationMs);
        h.tvDuration.setText(c.durationShowCurrentTime
                ? formatDuration(positionMs) + " / " + total
                : total);
    }

    /** 毫秒 → mm:ss（≥1 小时为 h:mm:ss）；<=0 返回 --:--。 */
    @NonNull
    private static String formatDuration(long ms) {
        if (ms <= 0) return "--:--";
        long totalSec = ms / 1000L;
        long h = totalSec / 3600L;
        long m = (totalSec % 3600L) / 60L;
        long sec = totalSec % 60L;
        return h > 0
                ? String.format("%d:%02d:%02d", h, m, sec)
                : String.format("%02d:%02d", m, sec);
    }

    // ==================== ViewHolder ====================

    public static final class VideoHolder extends RecyclerView.ViewHolder {
        public final PlayerView playerView;
        public final View gradientTop;
        public final View gradientBottom;

        public final LinearLayout layoutRightActions;
        public final LinearLayout layoutAvatar;
        public final LinearLayout layoutLike;
        public final LinearLayout layoutComment;
        public final LinearLayout layoutFavorite;
        public final LinearLayout layoutShare;

        public final ImageView ivAvatar;
        public final ImageView ivLike;
        public final ImageView ivComment;
        public final ImageView ivFavorite;
        public final ImageView ivShare;

        public final TextView tvLikeCount;
        public final TextView tvCommentCount;
        public final TextView tvFavoriteCount;

        public final LinearLayout layoutLeftInfo;
        public final TextView tvAuthorName;
        public final TextView tvTitle;
        public final ChipGroup chipGroupTags;

        public final FrameLayout progressHost;
        public final VideoProgressView progressView;
        public final TextView tvDuration;

        VideoHolder(@NonNull View itemView) {
            super(itemView);
            playerView = itemView.findViewById(R.id.playerView);
            gradientTop = itemView.findViewById(R.id.gradientTop);
            gradientBottom = itemView.findViewById(R.id.gradientBottom);

            layoutRightActions = itemView.findViewById(R.id.layoutRightActions);
            layoutAvatar = itemView.findViewById(R.id.layoutAvatar);
            layoutLike = itemView.findViewById(R.id.layoutLike);
            layoutComment = itemView.findViewById(R.id.layoutComment);
            layoutFavorite = itemView.findViewById(R.id.layoutFavorite);
            layoutShare = itemView.findViewById(R.id.layoutShare);

            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            ivLike = itemView.findViewById(R.id.ivLike);
            ivComment = itemView.findViewById(R.id.ivComment);
            ivFavorite = itemView.findViewById(R.id.ivFavorite);
            ivShare = itemView.findViewById(R.id.ivShare);

            tvLikeCount = itemView.findViewById(R.id.tvLikeCount);
            tvCommentCount = itemView.findViewById(R.id.tvCommentCount);
            tvFavoriteCount = itemView.findViewById(R.id.tvFavoriteCount);

            layoutLeftInfo = itemView.findViewById(R.id.layoutLeftInfo);
            tvAuthorName = itemView.findViewById(R.id.tvAuthorName);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            chipGroupTags = itemView.findViewById(R.id.chipGroupTags);

            progressHost = itemView.findViewById(R.id.progressHost);
            tvDuration = itemView.findViewById(R.id.tvDuration);
            progressView = new VideoProgressView(itemView.getContext());
            progressHost.addView(progressView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
        }
    }
}