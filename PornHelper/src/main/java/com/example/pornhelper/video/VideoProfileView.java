package com.example.pornhelper.video;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pornhelper.R;
import com.example.pornhelper.cast.Cast;
import com.example.pornhelper.cast.CastAdapter;
import com.example.pornhelper.cast.CastConfig;
import com.example.pornhelper.magnet.MagnetAdapter;
import com.example.pornhelper.playSource.PlaySourceAdapter;
import com.example.pornhelper.tag.TagAdapter;
import com.example.pornhelper.dao.FavoriteVideoDAO;
import com.example.pornhelper.helper.DebugLog;
import com.example.pornhelper.helper.TripleImageLoader;
import com.example.pornhelper.magnet.Magnet;
import com.example.pornhelper.playSource.PlaySource;
import com.example.pornhelper.tag.Tag;
import com.example.pornhelper.table.FavoriteVideo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ============================================================
 * VideoProfileView
 * ============================================================
 * Video 详情页自定义控件，负责展示视频封面、标题、简介、
 * 演职员、标签、播放源、磁力列表，以及收藏/下载交互。
 *
 * <p><b>布局文件：</b>{@code res/layout/view_video_profile.xml}</p>
 *
 * <p><b>封面加载策略（优先级从高到低，统一交给 TripleImageLoader）：</b></p>
 * <ol>
 *   <li>AES 解密：通过 {@link #setAesKeyIv(String, String)} 设置 key/iv</li>
 *   <li>Cookie/Header 鉴权：通过 {@link #setCookiesHeaders(Map, Map)} 设置</li>
 *   <li>普通加载：不设置上述参数时走普通加载</li>
 * </ol>
 *
 * <p><b>演员头像加载：</b>使用 {@link CastAdapter}，鉴权参数通过 setter 注入。</p>
 *
 * <p><b>状态规则：</b></p>
 * <ul>
 *   <li>收藏状态 {@code currentFav} 由 {@link #applyFavoriteStyle(boolean)} 维护，
 *       {@link #bindData()} 从 {@code VideoLite.isFavorite()} 初始化，
 *       {@link #onFavoriteClicked()} 通过 DAO 持久化后更新 UI</li>
 *   <li>简介展开/折叠：有内容才显示箭头，使用高度动画</li>
 *   <li>下载列表：点击下载按钮展开/折叠磁力列表</li>
 *   <li>{@link #setConfig(VideoProfileConfig)} 只刷新外观，不刷新业务状态</li>
 *   <li>网络鉴权参数通过 setter 注入，与 Config 完全解耦</li>
 * </ul>
 *
 * <p><b>完整示例：</b></p>
 * <pre>
 * VideoProfileView profileView = new VideoProfileView(context);
 *
 * profileView.setConfig(
 *     new VideoProfileConfig.Builder()
 *         .copyFrom(VideoProfileConfig.defaultConfig(context))
 *         .coverHeight(240)
 *         .favoriteIconColor(0xFFFF4081)
 *         .build()
 * );
 *
 * // profileView.setAesKeyIv("key", "iv");
 * // profileView.setCookiesHeaders(cookies, headers);
 *
 * profileView.setCastAdapter(castAdapter);
 * profileView.setTagAdapter(tagAdapter);
 * profileView.setPlaySourceAdapter(playSourceAdapter);
 * profileView.setMagnetAdapter(magnetAdapter);
 *
 * profileView.setListener(new VideoProfileView.VideoProfileListener() {
 *     {@literal @}Override
 *     public void onCastClick(Cast cast, int pos) { }
 *     {@literal @}Override
 *     public void onTagClick(Tag tag, int pos) { }
 *     {@literal @}Override
 *     public void onPlaySourceClick(PlaySource source, int pos) { }
 *     {@literal @}Override
 *     public void onMagnetClick(Magnet magnet, int pos) { }
 *     {@literal @}Override
 *     public void onFavoriteClick(VideoProfile p, boolean willFav) { }
 *     {@literal @}Override
 *     public void onDownloadClick(VideoProfile p, boolean willShow) { }
 * });
 *
 * profileView.setData(videoProfile);
 * </pre>
 */
public class VideoProfileView extends LinearLayout {

    // ============================================================
    // 日志
    // ============================================================
    private static final String DEFAULT_TAG = "VideoProfileView";
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        this.enabled = true;
        // 全局总闸：DebugLog.d/w/e 内部先判 logEnabled，不开则本类
        // 及转发给 5 个子组件的日志全部静默
        DebugLog.enableLog();
        String realTag = (tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG;
        debugLog = new DebugLog(realTag);
        coverLoader.enableLog(realTag);
        FavoriteVideoDAO.enableLog(realTag);
        if (castAdapter != null) CastAdapter.enableLog(realTag);
        if (tagAdapter != null) TagAdapter.enableLog(realTag);
        if (playSourceAdapter != null) PlaySourceAdapter.enableLog(realTag);
        if (magnetAdapter != null) MagnetAdapter.enableLog(realTag);
    }

    public void disableLog() {
        this.enabled = false;
        // 公共类 logD/W/E 先判 logEnabled，关掉后不会再转发到 callback
        coverLoader.disableLog();
        // DAO 是 static 文件级开关，enableLog 转发过就在这里对称关掉
        FavoriteVideoDAO.disableLog();
    }

    // ============================================================
    // 业务参数（不在 Config 中，通过 setter 注入，默认全 null）
    // [保留] 除封面判定外，还要透传给 setCastAdapter / ensureAdapters
    // ============================================================
    private String aesKey;
    private String aesIv;
    private Map<String, String> cookies;
    private Map<String, String> headers;

    public void setAesKeyIv(String key, String iv) {
        this.aesKey = key;
        this.aesIv = iv;
        this.cookies = null;
        this.headers = null;
        coverLoader.setAesKeyIv(key, iv);
        if (castAdapter != null) {
            castAdapter.setAesKeyIv(key, iv);
        }
        reloadCover();
    }

    public void setCookiesHeaders(Map<String, String> cookies, Map<String, String> headers) {
        this.cookies = cookies;
        this.headers = headers;
        this.aesKey = null;
        this.aesIv = null;
        coverLoader.setCookiesHeaders(cookies, headers);
        if (castAdapter != null) {
            castAdapter.setCookiesHeaders(cookies, headers);
        }
        reloadCover();
    }

    public void clearAuthParams() {
        this.aesKey = null;
        this.aesIv = null;
        this.cookies = null;
        this.headers = null;
        coverLoader.clearAuthParams();
        if (castAdapter != null) {
            castAdapter.clearAuthParams();
        }
        reloadCover();
    }

    // ============================================================
    // 三路加载器
    // ============================================================
    private final TripleImageLoader coverLoader = new TripleImageLoader();
    /** 已同步给 coverLoader 的 cfg 引用，避免每次 applyConfig 重建 Config。 */
    private VideoProfileConfig loaderConfigApplied;

    /** 简介展开/折叠的高度动画；setData(null) / setArrowExpanded 需要能取消它。 */
    private android.animation.ValueAnimator heightAnimator;

    /** 运行时切换鉴权 / Config 后重新加载封面，否则 UI 不会变。 */
    private void reloadCover() {
        coverLoader.load(getContext(), coverView,
                profile != null && profile.getVideoLite() != null
                        ? profile.getVideoLite().getCover() : null);
    }

    /** VideoProfileConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(cfg.coverPlaceholder)
                .error(cfg.coverError)
                .roundRadiusDp(cfg.coverRadius)
                // 封面尺寸由 applyConfig() 统一设 MATCH_PARENT + 高度，这里留 0
                .overrideHeightDp(0)
                // 详情页：url 为空时保留 VISIBLE + 占位图，与原 loadCover 一致
                .hideViewWhenUrlEmpty(false)
                .skipMemoryCache(cfg.skipMemoryCache)
                .diskCacheStrategy(cfg.diskCacheStrategy);
    }

    // ============================================================
    // UI 配置（纯外观，不含任何网络参数）
    // ============================================================
    private VideoProfileConfig cfg;

    // ============================================================
    // 数据 & 状态
    // ============================================================
    private VideoProfile profile;
    private boolean currentFav = false;
    private boolean bioExpanded = false;
    private boolean downloadGroupOpen = false;

    private VideoProfileListener listener;

    // ============================================================
    // 子 Adapter
    // ============================================================
    private CastAdapter castAdapter;
    private TagAdapter tagAdapter;
    private PlaySourceAdapter playSourceAdapter;
    private MagnetAdapter magnetAdapter;

    // ============================================================
    // 列数
    // ============================================================
    private int castSpan = 4;
    private int tagSpan = 4;
    private int playSourceSpan = 4;
    private int magnetSpan = 1;

    // ============================================================
    // UI 组件（严格对齐 view_video_profile.xml）
    // ============================================================
    private LinearLayout mainLayout;
    private TextView titleView;
    private ImageView arrowImageView;
    private AppCompatImageButton favoriteButton;
    private AppCompatImageButton downloadButton;
    private ImageView coverView;

    private ViewGroup castGroup;
    private RecyclerView castRecyclerView;
    private ViewGroup tagsGroup;
    private RecyclerView tagsRecyclerView;
    private ViewGroup playSourceGroup;
    private RecyclerView playSourceRecyclerView;

    private ViewGroup biographyGroup;
    private TextView biographyView;

    private ViewGroup downloadLaGroup;
    private RecyclerView downloadRecyclerView;

    // ============================================================
    // 构造
    // ============================================================
    public VideoProfileView(Context context) {
        this(context, null);
    }

    public VideoProfileView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        this.cfg = VideoProfileConfig.defaultConfig(context);
        initView();
        applyConfig();
        applyAllLayout();
    }

    // ============================================================
    // 初始化
    // ============================================================
    private void initView() {
        setOrientation(VERTICAL);
        View root = LayoutInflater.from(getContext()).inflate(R.layout.view_video_profile, this, true);

        mainLayout = root.findViewById(R.id.mainLayout);
        titleView = root.findViewById(R.id.titleView);
        arrowImageView = root.findViewById(R.id.arrowImageView);
        favoriteButton = root.findViewById(R.id.favoriteButton);
        downloadButton = root.findViewById(R.id.downloadButton);
        coverView = root.findViewById(R.id.coverView);

        castGroup = root.findViewById(R.id.castGroup);
        castRecyclerView = root.findViewById(R.id.castRecyclerView);
        tagsGroup = root.findViewById(R.id.tagsGroup);
        tagsRecyclerView = root.findViewById(R.id.tagsRecyclerView);
        playSourceGroup = root.findViewById(R.id.playSourceGroup);
        playSourceRecyclerView = root.findViewById(R.id.playSourceRecyclerView);

        biographyGroup = root.findViewById(R.id.biographyGroup);
        biographyView = root.findViewById(R.id.biographyView);

        downloadLaGroup = root.findViewById(R.id.downloadLaGroup);
        downloadRecyclerView = root.findViewById(R.id.downloadRecyclerView);

        // 标题跑马灯
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        titleView.setMarqueeRepeatLimit(-1);
        titleView.setHorizontallyScrolling(true);
        titleView.setSelected(true);

        // callback 只挂一次：匿名类读的是实例字段 debugLog，换 tag 自动跟随；
        // 未开日志时公共类 logEnabled=false，不会有任何输出。
        coverLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { debugLog.d(msg); }
            @Override public void w(String msg) { debugLog.w(msg); }
            @Override public void e(String msg, Throwable t) { debugLog.e(msg, t); }
        });

        arrowImageView.setOnClickListener(v -> toggleBiography());
        favoriteButton.setOnClickListener(v -> onFavoriteClicked());
        downloadButton.setOnClickListener(v -> onDownloadClicked());
    }

    // ============================================================
    // Config
    // ============================================================
    public VideoProfileView setConfig(VideoProfileConfig c) {
        this.cfg = c == null ? VideoProfileConfig.defaultConfig(getContext()) : c;
        applyConfig();
        syncArrow();
        reloadCover();
        return this;
    }

    public VideoProfileConfig getConfig() {
        return cfg;
    }

    // ============================================================
    // Span 设置
    // ============================================================
    public void setCastSpan(int span) {
        this.castSpan = span > 0 ? span : 4;
        applyCastLayout();
    }

    public void setTagSpan(int span) {
        this.tagSpan = span > 0 ? span : 4;
        applyTagLayout();
    }

    public void setPlaySourceSpan(int span) {
        this.playSourceSpan = span > 0 ? span : 4;
        applyPlaySourceLayout();
    }

    public void setMagnetSpan(int span) {
        this.magnetSpan = span > 0 ? span : 1;
        applyMagnetLayout();
    }

    private void applyAllLayout() {
        applyCastLayout();
        applyTagLayout();
        applyPlaySourceLayout();
        applyMagnetLayout();
    }

    private void applyCastLayout() {
        if (castRecyclerView == null) return;
        castRecyclerView.setLayoutManager(new GridLayoutManager(getContext(), castSpan));
        castRecyclerView.setNestedScrollingEnabled(false);
        if (enabled) debugLog.d("CastRecyclerView 列数=" + castSpan);
    }

    private void applyTagLayout() {
        if (tagsRecyclerView == null) return;
        tagsRecyclerView.setLayoutManager(new GridLayoutManager(getContext(), tagSpan));
        tagsRecyclerView.setNestedScrollingEnabled(false);
        if (enabled) debugLog.d("TagsRecyclerView 列数=" + tagSpan);
    }

    private void applyPlaySourceLayout() {
        if (playSourceRecyclerView == null) return;
        playSourceRecyclerView.setLayoutManager(new GridLayoutManager(getContext(), playSourceSpan));
        playSourceRecyclerView.setNestedScrollingEnabled(false);
        if (enabled) debugLog.d("PlaySourceRecyclerView 列数=" + playSourceSpan);
    }

    private void applyMagnetLayout() {
        if (downloadRecyclerView == null) return;
        downloadRecyclerView.setLayoutManager(new GridLayoutManager(getContext(), magnetSpan));
        downloadRecyclerView.setNestedScrollingEnabled(false);
        if (enabled) debugLog.d("DownloadRecyclerView 列数=" + magnetSpan);
    }

    // ============================================================
    // 外部直接设置 Adapter（推荐 / 主路径）
    // ============================================================
    public void setCastAdapter(CastAdapter a) {
        this.castAdapter = a;
        if (castRecyclerView != null) castRecyclerView.setAdapter(a);
        // 注入时同步鉴权参数（OR 判定与主封面三路一致）
        if (a != null) {
            if (!TextUtils.isEmpty(aesKey) && !TextUtils.isEmpty(aesIv)) {
                a.setAesKeyIv(aesKey, aesIv);
            } else if ((cookies != null && !cookies.isEmpty())
                    || (headers != null && !headers.isEmpty())) {
                a.setCookiesHeaders(cookies, headers);
            }
        }
        bindCastListener();
    }

    public VideoProfileView setTagAdapter(TagAdapter a) {
        this.tagAdapter = a;
        if (tagsRecyclerView != null) tagsRecyclerView.setAdapter(a);
        bindTagListener();
        return this;
    }

    public VideoProfileView setPlaySourceAdapter(PlaySourceAdapter a) {
        this.playSourceAdapter = a;
        if (playSourceRecyclerView != null) playSourceRecyclerView.setAdapter(a);
        bindPlaySourceListener();
        return this;
    }

    public VideoProfileView setMagnetAdapter(MagnetAdapter a) {
        this.magnetAdapter = a;
        if (downloadRecyclerView != null) downloadRecyclerView.setAdapter(a);
        bindMagnetListener();
        return this;
    }

    // ============================================================
    // 自动填充（兜底路径） 确保 Adapter 存在
    // ============================================================
    private void ensureAdapters() {
        if (castAdapter == null) {
            CastConfig castConfig = new CastConfig.Builder()
                    .copyFrom(CastConfig.defaultConfig())
                    .avatarSize(40)
                    .avatarRadius(15)
                    .nameTextSize(12)
                    .nameTextColor(0xFF938F99)
                    .strokeColor(0xFF938F99)
                    .strokeWidth(1)
                    .build();

            castAdapter = new CastAdapter(castConfig);

            // 透传鉴权参数（OR 判定与主封面三路一致）
            if (!TextUtils.isEmpty(aesKey) && !TextUtils.isEmpty(aesIv)) {
                castAdapter.setAesKeyIv(aesKey, aesIv);
            } else if ((cookies != null && !cookies.isEmpty())
                    || (headers != null && !headers.isEmpty())) {
                castAdapter.setCookiesHeaders(cookies, headers);
            }

            castRecyclerView.setAdapter(castAdapter);
            bindCastListener();
        }
        if (tagAdapter == null) {
            tagAdapter = new TagAdapter(new ArrayList<>(), null);
            tagsRecyclerView.setAdapter(tagAdapter);
            bindTagListener();
        }
        if (playSourceAdapter == null) {
            playSourceAdapter = new PlaySourceAdapter(new ArrayList<>(), null);
            playSourceRecyclerView.setAdapter(playSourceAdapter);
            bindPlaySourceListener();
        }
        if (magnetAdapter == null) {
            magnetAdapter = new MagnetAdapter(new ArrayList<>(), null);
            downloadRecyclerView.setAdapter(magnetAdapter);
            bindMagnetListener();
        }
    }

    // ============================================================
    // 监听绑定
    // ============================================================
    private void bindCastListener() {
        if (castAdapter == null) return;
        castAdapter.setListener((cast, pos) -> {
            if (enabled) debugLog.d(getClass().getSimpleName() + "点击了CastAdapter 位置=" + pos + "  数据=" + cast.toLogString());
            if (listener != null) listener.onCastClick(cast, pos);
        });
    }

    private void bindTagListener() {
        if (tagAdapter == null) return;
        tagAdapter.setListener((tag, pos) -> {
            if (enabled) debugLog.d(getClass().getSimpleName() + "点击了TagAdapter 位置=" + pos + "  数据=" + tag.toLogString());
            if (listener != null) listener.onTagClick(tag, pos);
        });
    }

    private void bindPlaySourceListener() {
        if (playSourceAdapter == null) return;
        playSourceAdapter.setListener((playSource, pos) -> {
            if (enabled) debugLog.d(getClass().getSimpleName() + " PlaySourceAdapter点击了 位置=" + pos + " 数据=" + playSource.toLogString());
            if (listener != null) listener.onPlaySourceClick(playSource, pos);
        });
    }

    private void bindMagnetListener() {
        if (magnetAdapter == null) return;
        magnetAdapter.setListener((magnet, pos) -> {
            if (enabled) debugLog.d(getClass().getSimpleName() + " MagnetAdapter点击了 位置=" + pos + " 数据=" + magnet.toLogString());
            if (listener != null) listener.onMagnetClick(magnet, pos);
        });
    }

    // ============================================================
    // 监听接口
    // ============================================================
    public interface VideoProfileListener {
        void onCastClick(Cast cast, int pos);
        void onTagClick(Tag tag, int pos);
        void onPlaySourceClick(PlaySource playSource, int pos);
        void onMagnetClick(Magnet magnet, int pos);
        void onFavoriteClick(VideoProfile p, boolean willFav);
        void onDownloadClick(VideoProfile p, boolean willShow);
    }

    public VideoProfileView setListener(VideoProfileListener l) {
        this.listener = l;
        return this;
    }

    // ============================================================
    // 数据入口
    // ============================================================
    public void setData(VideoProfile p) {
        this.profile = p;

        if (enabled) {
            debugLog.d(getClass().getSimpleName() + " 绑定数据: " + (p != null ? p.toLogString() : "null"));
        }

        if (p == null) {
            // [必修] 先停掉可能仍在跑的简介高度动画：它的 updateListener
            // 会继续改写已 GONE 的 lp.height，并把中间 px 值残留下来。
            cancelHeightAnimation();
            ViewGroup.LayoutParams bioLp = biographyGroup.getLayoutParams();
            if (bioLp != null) {
                bioLp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            }
            biographyGroup.requestLayout();
            bioExpanded = false;

            titleView.setText("");
            // clear 旧请求 + 保持 VISIBLE + 占位图（公共类带 0 保护）
            coverLoader.load(getContext(), coverView, null);
            applyFavoriteStyle(false);
            setGroupVisible(castGroup, false);
            setGroupVisible(tagsGroup, false);
            setGroupVisible(playSourceGroup, false);
            downloadButton.setVisibility(View.GONE);
            downloadLaGroup.setVisibility(View.GONE);
            biographyView.setText("");
            biographyGroup.setVisibility(View.GONE);
            arrowImageView.setVisibility(View.GONE);
            syncArrow();
            return;
        }

        applyConfig();
        bindData();
        syncArrow();
    }

    // ============================================================
    // 数据绑定
    // ============================================================
    private void bindData() {
        // [冗余] videoTitle 原来是个 private 字段，全文只在赋值后立刻
        // setText 用到，改成局部变量。
        String videoTitle = profile.getVideoLite() != null ? profile.getVideoLite().getTitle() : "";
        titleView.setText(videoTitle);
        titleView.setSelected(true);

        loadCover(profile.getVideoLite());

        // [必修] 原实现直接 profile.getVideoLite().isFavorite()，
        // 而上一行 loadCover 明确允许 videoLite == null → 必崩。
        applyFavoriteStyle(profile.getVideoLite() != null && profile.getVideoLite().isFavorite());
        ensureAdapters();

        if (nullOrEmpty(profile.getCastList())) {
            setGroupVisible(castGroup, false);
        } else {
            List<Cast> castList = profile.getCastList();
            castAdapter.submitList(castList != null ? new ArrayList<>(castList) : null);
            setGroupVisible(castGroup, true);
        }

        if (nullOrEmpty(profile.getTagList())) {
            setGroupVisible(tagsGroup, false);
        } else {
            tagAdapter.updateData(profile.getTagList());
            setGroupVisible(tagsGroup, true);
        }

        if (nullOrEmpty(profile.getPlaySourceList())) {
            setGroupVisible(playSourceGroup, false);
        } else {
            playSourceAdapter.updateData(profile.getPlaySourceList());
            setGroupVisible(playSourceGroup, true);
        }

        boolean hasMagnet = !nullOrEmpty(profile.getMagnetList());
        downloadButton.setVisibility(hasMagnet ? View.VISIBLE : View.GONE);
        if (hasMagnet) {
            magnetAdapter.updateData(profile.getMagnetList());
        }
        downloadGroupOpen = false;
        downloadLaGroup.setVisibility(View.GONE);

        String bio = profile.getSummary();
        biographyView.setText(has(bio) ? bio : "");
        arrowImageView.setVisibility(has(bio) ? View.VISIBLE : View.GONE);
        bioExpanded = false;
        biographyGroup.setVisibility(View.GONE);
    }

    // ============================================================
    // 封面加载（三路判定 / 空 url / 异常兜底全在 TripleImageLoader）
    // ============================================================
    private void loadCover(VideoLite videoLite) {
        // videoLite == null 与 url 为空都交给公共类的空 url 分支：
        // clear 请求 + 保持 VISIBLE + 占位图（hideViewWhenUrlEmpty=false），
        // 与原 loadCover 的两处 setImageResource(cfg.coverPlaceholder) 等价。
        coverLoader.load(getContext(), coverView,
                videoLite != null ? videoLite.getCover() : null);
    }

    // ============================================================
    // 收藏
    // ============================================================
    private void onFavoriteClicked() {
        if (profile == null) {
            return;
        }

        VideoLite lite = profile.getVideoLite();
        if (lite == null) {
            return;
        }

        boolean willFav = !currentFav;

        if (enabled) {
            debugLog.d(getClass().getSimpleName() + " 收藏按钮被点击 title=" + lite.getTitle()
                    + " currentFav=" + currentFav + " willFav=" + willFav);
        }

        // title 为空直接拦截，不执行任何数据库操作
        String title = lite.getTitle();
        if (title == null || title.trim().isEmpty()) {
            if (enabled) {
                debugLog.w(getClass().getSimpleName() + " 收藏拦截：title 为空，不执行操作 willFav=" + willFav);
            }
            return;
        }

        if (listener != null) {
            listener.onFavoriteClick(profile, willFav);
        }

        if (willFav) {
            FavoriteVideo v = new FavoriteVideo();
            v.setTitle(title.trim());

            String url = lite.getUrl();
            v.setUrl(url != null ? url.trim() : "");

            String videoId = lite.getVideoId();
            v.setVideoId(videoId != null ? videoId.trim() : "");

            if (lite.getCover() != null && !lite.getCover().isEmpty()) {
                v.setCover(lite.getCover());
            }
            if (lite.getDuration() != null && !lite.getDuration().isEmpty()) {
                v.setDuration(lite.getDuration());
            }
            if (lite.getViews() != null && !lite.getViews().isEmpty()) {
                v.setViews(lite.getViews());
            }
            if (lite.getSource() != null && !lite.getSource().isEmpty()) {
                v.setSource(lite.getSource());
            }
            if (lite.getRating() != null && !lite.getRating().isEmpty()) {
                v.setRating(lite.getRating());
            }

            FavoriteVideoDAO.insertIfTitleNotExists(v);
            applyFavoriteStyle(true);

        } else {
            FavoriteVideoDAO.deleteByTitle(title.trim());
            applyFavoriteStyle(false);
        }
    }

    private void applyFavoriteStyle(boolean fav) {
        currentFav = fav;
        if (favoriteButton == null) return;
        favoriteButton.setImageResource(
                fav ? cfg.favoriteIconSelected : cfg.favoriteIconUnselected
        );
        int tintColor = fav
                ? cfg.favoriteIconColor
                : (cfg.favoriteIconColor & 0x00FFFFFF) | 0x4D000000;
        favoriteButton.setColorFilter(tintColor);
        resizeImageButton(favoriteButton);
    }

    // ============================================================
    // 下载
    // ============================================================
    private void onDownloadClicked() {
        if (profile == null) return;
        downloadGroupOpen = !downloadGroupOpen;
        downloadLaGroup.setVisibility(downloadGroupOpen ? View.VISIBLE : View.GONE);
        if (listener != null) listener.onDownloadClick(profile, downloadGroupOpen);
    }

    // ============================================================
    // 简介箭头 / 高度动画
    // ============================================================
    private void toggleBiography() {
        if (arrowImageView.getVisibility() != View.VISIBLE) return;
        bioExpanded = !bioExpanded;
        syncArrow();

        if (bioExpanded) {
            biographyGroup.setVisibility(View.VISIBLE);
            biographyView.measure(
                    View.MeasureSpec.makeMeasureSpec(getWidth(), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.UNSPECIFIED
            );
            int target = biographyView.getMeasuredHeight()
                    + biographyGroup.getPaddingTop()
                    + biographyGroup.getPaddingBottom();
            biographyGroup.getLayoutParams().height = 0;
            animateHeight(0, target, () -> {
                // [修复] 原来写死 target px，内容变化时不会自适应；
                // 统一复位 WRAP_CONTENT（与 ActorProfileView 一致）
                biographyGroup.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                biographyGroup.requestLayout();
            });
        } else {
            int start = biographyGroup.getHeight();
            animateHeight(start, 0, () -> {
                biographyGroup.setVisibility(View.GONE);
                biographyGroup.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                biographyGroup.requestLayout();
            });
        }
    }

    /** 取消正在跑的高度动画；不复位 lp.height，由调用方决定复位到什么值。 */
    private void cancelHeightAnimation() {
        if (heightAnimator != null) {
            heightAnimator.cancel();
            heightAnimator = null;
        }
    }

    private void animateHeight(int from, int to, Runnable onEnd) {
        cancelHeightAnimation();
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofInt(from, to);
        a.setDuration(250);
        a.addUpdateListener(anim -> {
            biographyGroup.getLayoutParams().height = (int) anim.getAnimatedValue();
            biographyGroup.requestLayout();
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            // Animator.cancel() 会先调 onAnimationCancel 再调 onAnimationEnd，
            // 用这个标志避免旧动画的 onEnd（设 WRAP_CONTENT / GONE）被误执行。
            private boolean cancelled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
                if (heightAnimator == animation) heightAnimator = null;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (heightAnimator == animation) heightAnimator = null;
                if (!cancelled) onEnd.run();
            }
        });
        heightAnimator = a;
        a.start();
    }

    private void syncArrow() {
        if (arrowImageView == null) return;
        arrowImageView.setImageResource(
                bioExpanded ? cfg.arrowExpanded : cfg.arrowCollapsed
        );
        if (cfg.arrowColor != 0) {
            arrowImageView.setColorFilter(cfg.arrowColor);
        } else {
            // [修复] 从有色改成 0 时不清掉会残留旧 tint
            arrowImageView.clearColorFilter();
        }
    }

    public void setArrowExpanded(boolean expanded) {
        if (bioExpanded == expanded) return;
        // [修复] 直接展开/折叠（无动画）：先停掉可能残留的高度动画并复位
        // 高度，否则会卡在动画中途的 px 值上。
        cancelHeightAnimation();
        ViewGroup.LayoutParams lp = biographyGroup.getLayoutParams();
        if (lp != null) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        }
        biographyGroup.requestLayout();
        bioExpanded = expanded;
        syncArrow();
        biographyGroup.setVisibility(expanded ? View.VISIBLE : View.GONE);
    }

    // ============================================================
    // Config → View 映射
    // ============================================================
    private void applyConfig() {
        if (cfg == null) return;

        // cfg 可能在 setConfig() 里被替换，同步给加载器（引用去重）
        if (loaderConfigApplied != cfg) {
            coverLoader.setConfig(buildLoaderConfig());
            loaderConfigApplied = cfg;
        }

        if (mainLayout != null) mainLayout.setBackgroundColor(cfg.backgroundColor);

        if (titleView != null) {
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, cfg.titleTextSize);
            titleView.setTextColor(cfg.titleTextColor);
        }

        if (arrowImageView != null) {
            int px = dp(cfg.arrowSize);
            ViewGroup.LayoutParams lp = arrowImageView.getLayoutParams();
            if (lp != null) {
                lp.width = px;
                lp.height = px;
                arrowImageView.setLayoutParams(lp);
            }
        }

        if (coverView != null) {
            ViewGroup.LayoutParams lp = coverView.getLayoutParams();
            if (lp != null) {
                lp.width = MATCH_PARENT;
                lp.height = dp(cfg.coverHeight);
                coverView.setLayoutParams(lp);
            }
            coverView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        }

        if (favoriteButton != null) {
            // [修复] 原来无条件设「未选中图标 + 70% 透明 tint」，会覆盖
            // currentFav=true 的状态；setConfig 只应刷新外观、不刷新业务状态。
            applyFavoriteStyle(currentFav);
        }
        applyIconButtonUI(downloadButton, cfg.downloadIcon, cfg.downloadIconColor);

        if (biographyView != null) {
            biographyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, cfg.biographyTextSize);
            biographyView.setTextColor(cfg.biographyTextColor);
        }
    }

    private void applyIconButtonUI(AppCompatImageButton btn, int iconRes, int tint) {
        if (btn == null) return;
        btn.setImageResource(iconRes);
        btn.setColorFilter(tint);
        btn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        btn.setBackgroundResource(android.R.color.transparent);
        resizeImageButton(btn);
    }

    private void resizeImageButton(AppCompatImageButton btn) {
        if (btn == null) return;
        int px = dp(cfg.iconButtonSize);
        ViewGroup.LayoutParams lp = btn.getLayoutParams();
        if (lp == null) {
            lp = new LinearLayout.LayoutParams(px, px);
        } else {
            lp.width = px;
            lp.height = px;
        }
        btn.setLayoutParams(lp);
    }

    // ============================================================
    // 工具方法
    // ============================================================
    private void setGroupVisible(ViewGroup g, boolean v) {
        if (g != null) g.setVisibility(v ? View.VISIBLE : View.GONE);
    }

    private boolean has(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private boolean nullOrEmpty(List<?> l) {
        return l == null || l.isEmpty();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
