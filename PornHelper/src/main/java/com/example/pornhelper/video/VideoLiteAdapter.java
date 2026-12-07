package com.example.pornhelper.video;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pornhelper.R;
import com.example.pornhelper.helper.DebugLog;
import com.example.pornhelper.helper.TripleImageLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * ============================================================
 * VideoLiteAdapter —— 视频精简列表 Adapter
 * ============================================================
 * 封面三路加载（AES > Cookie/Header > 普通）统一交给 TripleImageLoader，
 * 本类只持有实例、转发鉴权参数。
 * 使用范例：
 * <pre>
 * // 1. 准备数据（VideoLite 全参构造是 11 个参数，注意顺序）
 * List&lt;VideoLite&gt; list = new ArrayList&lt;&gt;();
 * list.add(new VideoLite(
 *         "v001", "示例标题", "https://example.com/cover.jpg",
 *         "10:30", "1.2万", "300", "4.5", "某片商", "2025-12-01",
 *         false, "https://example.com/video"));
 *
 * // 2. 配置（字段全 final，改配置请用 Builder + copyFrom）
 * VideoLiteConfig config = new VideoLiteConfig.Builder()
 *         .copyFrom(VideoLiteConfig.defaultConfig(context))
 *         .coverHeight(180)
 *         .titleTextSize(16)
 *         .build();
 *
 * // 3. 创建 Adapter
 * VideoLiteAdapter adapter = new VideoLiteAdapter(list, config);
 * adapter.setOnItemClickListener((item, position) -&gt; {
 *     // 处理点击
 * });
 * recyclerView.setAdapter(adapter);
 *
 * // 4. 鉴权（互斥，setter 内会强制刷新）
 * adapter.setAesKeyIv("aes_key", "aes_iv");
 * adapter.setCookiesHeaders(cookies, headers);
 * adapter.clearAuthParams();
 *
 * // 5. 数据 / 日志
 * adapter.updateData(newList);
 * adapter.enableLog("VideoLiteAdapter");
 * </pre>
 */
public class VideoLiteAdapter extends ListAdapter<VideoLite, VideoLiteAdapter.ViewHolder> {

    private static final DiffUtil.ItemCallback<VideoLite> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<VideoLite>() {
                @Override
                public boolean areItemsTheSame(@NonNull VideoLite oldItem, @NonNull VideoLite newItem) {
                    if (oldItem.getTitle() != null && newItem.getTitle() != null) {
                        if (oldItem.getUrl() != null && newItem.getUrl() != null) {
                            return oldItem.getTitle().equals(newItem.getTitle())
                                    && oldItem.getUrl().equals(newItem.getUrl());
                        }
                        return oldItem.getTitle().equals(newItem.getTitle());
                    }
                    return oldItem == newItem;
                }

                @Override
                public boolean areContentsTheSame(@NonNull VideoLite oldItem, @NonNull VideoLite newItem) {
                    return oldItem.isContentSame(newItem);
                }
            };

    /* ==================== 日志 ==================== */
    private static final String DEFAULT_TAG = "VideoLiteAdapter";
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        this.enabled = true;
        DebugLog.enableLog();
        String realTag = (tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG;
        debugLog = new DebugLog(realTag);
        // 三路日志与本类其它日志用同一个 tag；callback 已在构造里挂好
        coverLoader.enableLog(realTag);
    }

    public void disableLog() {
        this.enabled = false;
        // 公共类 logD/W/E 先判 logEnabled，关掉后不会再转发到 callback
        coverLoader.disableLog();
    }

    /* ==================== favorite刷新参数 ==================== */
    private String pendingTitle;
    private String pendingUrl;

    /* ==================== 三路加载器（替代原四个鉴权字段） ==================== */
    private final TripleImageLoader coverLoader = new TripleImageLoader();
    /** 已同步给 coverLoader 的 config 引用，避免每次 onBind 重建 Config。 */
    private VideoLiteConfig loaderConfigApplied;

    public void setAesKeyIv(String key, String iv) {
        coverLoader.setAesKeyIv(key, iv);
        notifyItemRangeChanged(0, getItemCount());
    }

    public void setCookiesHeaders(Map<String, String> cookies, Map<String, String> headers) {
        coverLoader.setCookiesHeaders(cookies, headers);
        notifyItemRangeChanged(0, getItemCount());
    }

    public void clearAuthParams() {
        coverLoader.clearAuthParams();
        notifyItemRangeChanged(0, getItemCount());
    }

    /* ==================== Config ==================== */
    private VideoLiteConfig config;

    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(VideoLite item, int position);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    /* ==================== 构造 ==================== */

    public VideoLiteAdapter(@Nullable List<VideoLite> list, @Nullable VideoLiteConfig config) {
        super(DIFF_CALLBACK);
        this.config = config;

        // callback 只挂一次：匿名类读的是实例字段 debugLog，换 tag 自动跟随；
        // 未开日志时公共类 logEnabled=false，不会有任何输出。
        coverLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { debugLog.d(msg); }
            @Override public void w(String msg) { debugLog.w(msg); }
            @Override public void e(String msg, Throwable t) { debugLog.e(msg, t); }
        });

        if (config != null) {
            coverLoader.setConfig(buildLoaderConfig());
            loaderConfigApplied = config;
        }
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    public VideoLiteAdapter(@Nullable List<VideoLite> list) {
        this(list, null);
    }

    /** VideoLiteConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(config.coverPlaceholder)
                .error(config.coverError)
                .roundRadiusDp(config.coverRoundRadius)
                // 与原 loadCover 顺序等价：url 空时直接 return，不会走到这里
                .overrideHeightDp(config.coverHeight)
                // 列表页：url 为空时 GONE，与原 loadCover 一致
                .hideViewWhenUrlEmpty(true)
                .skipMemoryCache(config.skipMemoryCache)
                .diskCacheStrategy(config.diskCacheStrategy);
    }

    /* ==================== 数据更新 ==================== */
    public void updateData(@Nullable List<VideoLite> list) {
        int size = (list != null) ? list.size() : 0;
        if (enabled) debugLog.d(getClass().getSimpleName() + "更新数据 listSize=" + size);

        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list), () -> {
        });
    }

    /* ==================== ViewHolder 创建 ==================== */
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.adapter_video_lite, parent, false);

        ViewHolder holder = new ViewHolder(view);
        // 标记收藏图标，让 bindInfoContainer 跳过它
        holder.favoriteView.setTag("favorite");

        return holder;
    }

    /* ==================== 绑定 ==================== */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context ctx = holder.itemView.getContext();
        VideoLite item = getItem(position);

        // config 延迟初始化（原逻辑保持），并同步给三路加载器
        if (config == null) {
            config = VideoLiteConfig.defaultConfig(ctx);
        }
        if (loaderConfigApplied != config) {
            coverLoader.setConfig(buildLoaderConfig());
            loaderConfigApplied = config;
        }

        if (item == null) return;

        /* ---- 卡片 ---- */
        holder.card.setCardBackgroundColor(config.backgroundColor);
        if (config.backgroundRadius > 0) {
            holder.card.setRadius(dp2px(ctx, config.backgroundRadius));
        }

        /* ---- 标题 ---- */
        holder.titleView.setText(item.getTitle());
        holder.titleView.setTextColor(config.titleTextColor);
        holder.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.titleTextSize);

        /* ---- 封面：三路判定 / 空 url / 尺寸 / 异常兜底全在 TripleImageLoader ---- */
        coverLoader.load(ctx, holder.coverView, item.getCover(),
                holder.getBindingAdapterPosition());

        /* ---- 信息区（收藏图标 + 动态信息行 统一在这里管理） ---- */
        // [XML 到位后确认] adapter_video_lite.xml 的 infoContainer 有
        // android:gravity="center_vertical"，原 CENTER_HORIZONTAL 会单方面
        // 覆盖掉垂直居中；改成 CENTER，两个方向都保留（与前几批同款）。
        holder.infoContainer.setGravity(android.view.Gravity.CENTER);
        bindInfoContainer(holder.infoContainer, ctx, item);

        /* ---- 点击 ---- */
        holder.card.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            // [必修] 既防 -1，也防异步提交期间 pos >= 当前列表 size
            if (pos < 0 || pos >= getItemCount()) return;
            if (enabled) debugLog.d(getClass().getSimpleName() + "点击了 位置=" + pos + "  数据=" + item.toLogString());
            // 只记锚点，不持有对象
            pendingTitle = item.getTitle();
            pendingUrl = item.getUrl();
            if (listener != null) {
                listener.onItemClick(getItem(pos), pos);
            }
        });
    }

    /* ==================== 信息区（收藏图标 + 动态 TextView） ==================== */
    private void bindInfoContainer(LinearLayout container, Context ctx, VideoLite item) {
        List<String> infoList = new ArrayList<>();

        if (!TextUtils.isEmpty(item.getDuration())) infoList.add(item.getDuration());
        if (!TextUtils.isEmpty(item.getViews())) infoList.add(item.getViews());
        if (!TextUtils.isEmpty(item.getFavorites())) infoList.add(item.getFavorites());
        if (!TextUtils.isEmpty(item.getRating())) infoList.add(item.getRating());
        if (!TextUtils.isEmpty(item.getReleaseDate())) infoList.add(item.getReleaseDate());

        // 第一步：处理收藏图标显隐（在 infoContainer 内的带 "favorite" tag 的 View）
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child.getTag() != null && "favorite".equals(child.getTag())) {
                if (item.isFavorite()) {
                    child.setVisibility(View.VISIBLE);
                    if (config != null) {
                        ((ImageView) child).setImageResource(config.favoriteIcon);
                        if (config.favoriteIconSize > 0) {
                            ViewGroup.LayoutParams lp = child.getLayoutParams();
                            lp.width = dp2px(ctx, config.favoriteIconSize);
                            lp.height = dp2px(ctx, config.favoriteIconSize);
                            child.setLayoutParams(lp);
                        }
                    }
                } else {
                    child.setVisibility(View.GONE);
                }
                break;
            }
        }

        // 第二步：收集已有的动态 TextView（排除 favoriteView）
        List<TextView> existingTextViews = new ArrayList<>();
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child.getTag() != null && "favorite".equals(child.getTag())) continue;
            if (child instanceof TextView) {
                existingTextViews.add((TextView) child);
            }
        }

        // 第三步：复用已有 TextView
        int reuseCount = Math.min(existingTextViews.size(), infoList.size());
        for (int i = 0; i < reuseCount; i++) {
            TextView tv = existingTextViews.get(i);
            tv.setText(infoList.get(i));
            tv.setTextColor(config.infoTextColor);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.infoTextSize);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tv.getLayoutParams();
            if (lp != null) {
                lp.gravity = android.view.Gravity.CENTER_VERTICAL;
            }
            tv.setVisibility(View.VISIBLE);
        }

        // 第四步：不够就新建
        for (int i = reuseCount; i < infoList.size(); i++) {
            TextView tv = createInfoTextView(ctx, container);
            tv.setText(infoList.get(i));
            tv.setTextColor(config.infoTextColor);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.infoTextSize);
        }

        // 第五步：多余的 TextView 隐藏
        for (int i = infoList.size(); i < existingTextViews.size(); i++) {
            existingTextViews.get(i).setVisibility(View.GONE);
        }
    }

    private TextView createInfoTextView(Context ctx, LinearLayout container) {
        TextView tv = new TextView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp2px(ctx, 8));
        lp.gravity = android.view.Gravity.CENTER_VERTICAL;
        tv.setLayoutParams(lp);
        tv.setMaxLines(1);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        container.addView(tv);
        return tv;
    }

    /* ==================== 更新收藏图标 ==================== */
    /**
     * 从详情页返回后调用：翻转/同步收藏状态
     * @param newFavorite 查库后的真实收藏状态
     */
    public void applyFavorite(boolean newFavorite) {
        if (pendingTitle == null && pendingUrl == null) return;

        List<VideoLite> list = new ArrayList<>(getCurrentList());
        int target = -1;
        for (int i = 0; i < list.size(); i++) {
            VideoLite o = list.get(i);
            boolean titleSame = pendingTitle != null && pendingTitle.equals(o.getTitle());
            boolean urlSame = pendingUrl == null || Objects.equals(pendingUrl, o.getUrl());
            if (titleSame && urlSame) { target = i; break; }
        }

        if (target < 0) {
            if (enabled) debugLog.d("没有发现需要修改的条目，跳过");
            clearPending();
            return;
        }

        VideoLite old = list.get(target);
        VideoLite fresh = new VideoLite(old.getVideoId(), old.getTitle(), old.getCover(),
                old.getDuration(), old.getViews(), old.getFavorites(), old.getRating(),
                old.getSource(), old.getReleaseDate(), newFavorite, old.getUrl()
        );
        list.set(target, fresh);
        updateData(list);

        if (enabled) debugLog.d("更新位置=" + target + " fav=" + newFavorite);
        clearPending();
    }

    private void clearPending() {
        pendingTitle = null;
        pendingUrl = null;
    }

    /* ==================== ViewHolder ==================== */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        CardView card;
        ImageView coverView;
        ImageView favoriteView;
        TextView titleView;
        LinearLayout infoContainer;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.item);
            coverView = itemView.findViewById(R.id.coverView);
            favoriteView = itemView.findViewById(R.id.favoriteView);
            titleView = itemView.findViewById(R.id.titleView);
            infoContainer = itemView.findViewById(R.id.infoContainer);
        }
    }

    /* ==================== 工具 ==================== */
    private int dp2px(Context ctx, int dp) {
        return (int) (dp * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }
}

