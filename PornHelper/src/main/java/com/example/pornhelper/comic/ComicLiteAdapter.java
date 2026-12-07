package com.example.pornhelper.comic;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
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

/**
 * ============================================================
 * ComicLiteAdapter
 * ============================================================

 * ComicLite 列表适配器（ListAdapter + DiffUtil）
 * 支持卡片样式、封面加载（普通 / AES / Cookie-Header 三路分支）、
 * 标题显示、信息条（status / latestChapter / rating / views）、点击回调。

 * 信息条只显示 4 个字段，按此顺序：
 *   连载状态 → 最新章节 → 评分 → 人气
 * author / chapterCount / tags / updateDate 不在列表页显示，随对象传递给详情页。

 * 鉴权参数运行时互斥切换：
 *   setAesKeyIv() → AES；setCookiesHeaders() → Cookie/Header；
 *   clearAuthParams() → 普通。

 * 布局：R.layout.adapter_comic_lite

 * ============================================================
 * 对外 API 零增减：两个构造 / enableLog / disableLog / setAesKeyIv /
 * setCookiesHeaders / clearAuthParams / setOnItemClickListener /
 * updateData / setWithCover / isWithCover / ViewHolder /
 * OnItemClickListener 全部保持原签名。

 * 使用范例：
 * <pre>
 * ComicLiteConfig config = ComicLiteConfig.defaultConfig(context);
 * ComicLiteAdapter adapter = new ComicLiteAdapter(list, config);
 * adapter.setOnItemClickListener((item, position) -> { });
 * recyclerView.setAdapter(adapter);
 *
 * adapter.setAesKeyIv("key", "iv");   // 切 AES
 * adapter.setCookiesHeaders(cookies, headers);  // 切 Cookie/Header
 * adapter.clearAuthParams();          // 回退普通
 * adapter.enableLog("ComicLite");
 * adapter.updateData(newList);
 * </pre>
 *
 * @date 2026-11-27
 * ============================================================
 */
public class ComicLiteAdapter extends ListAdapter<ComicLite, ComicLiteAdapter.ViewHolder> {

    /* ==================== DiffUtil ==================== */
    private static final DiffUtil.ItemCallback<ComicLite> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<ComicLite>() {
                @Override
                public boolean areItemsTheSame(@NonNull ComicLite oldItem, @NonNull ComicLite newItem) {
                    String c1 = oldItem.getComicId();
                    String c2 = newItem.getComicId();
                    if (c1 != null && c2 != null) {
                        if (oldItem.getUrl() != null && newItem.getUrl() != null) {
                            return c1.equals(c2) && oldItem.getUrl().equals(newItem.getUrl());
                        }
                        return c1.equals(c2);
                    }
                    return oldItem == newItem;
                }

                @Override
                public boolean areContentsTheSame(@NonNull ComicLite oldItem, @NonNull ComicLite newItem) {
                    return oldItem.isContentSame(newItem);
                }
            };

    /* ==================== 日志 ==================== */
    private static final String DEFAULT_TAG = "ComicLiteAdapter";
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        this.enabled = true;
        DebugLog.enableLog();
        String realTag = (tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG;
        debugLog = new DebugLog(realTag);
        // 三路日志与加载器共用同一个 tag；callback 已在构造里挂好
        coverLoader.enableLog(realTag);
    }

    public void disableLog() {
        this.enabled = false;
        // 必须一并关闭加载器：callback 非空时 logD/W/E 不看本类的 enabled
        coverLoader.disableLog();
    }

    /* ==================== 三路加载器（替代原四个鉴权字段） ==================== */
    private final TripleImageLoader coverLoader = new TripleImageLoader();
    /** 已同步给 coverLoader 的 config 引用，避免每次 onBind 重建 Config。 */
    private ComicLiteConfig loaderConfigApplied;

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
    private ComicLiteConfig config;

    private boolean withCover = true;

    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(ComicLite item, int position);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    /* ==================== 构造 ==================== */

    public ComicLiteAdapter(@Nullable List<ComicLite> list, @Nullable ComicLiteConfig config) {
        super(DIFF_CALLBACK);
        this.config = config;

        // callback 只挂一次，匿名类读的是实例字段 debugLog，
        // enableLog 换 tag 后自动跟随。
        coverLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { debugLog.d(msg); }
            @Override public void w(String msg) { debugLog.w(msg); }
            @Override public void e(String msg, Throwable t) { debugLog.e(msg, t); }
        });

        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    public ComicLiteAdapter(@Nullable List<ComicLite> list) {
        this(list, null);
    }

    /** ComicLiteConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(config.coverPlaceholder)
                .error(config.coverError)
                .roundRadiusDp(config.coverRoundRadius)
                // 与原 loadCover 顺序等价：url 空时直接 return，不会走到这里
                .overrideHeightDp(config.coverHeight)
                // 漫画列表：url 为空时 GONE，与原 loadCover 一致
                .hideViewWhenUrlEmpty(true)
                .skipMemoryCache(config.skipMemoryCache)
                .diskCacheStrategy(config.diskCacheStrategy);
    }

    /* ==================== 数据更新 ==================== */
    public void updateData(@Nullable List<ComicLite> list) {
        int size = (list != null) ? list.size() : 0;
        if (enabled) debugLog.d(getClass().getSimpleName() + "更新数据 listSize=" + size);

        // [R5] 原 if/else 两支都 new ArrayList，收敛成一行
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list), () -> {
        });
    }

    /* ==================== 无封面开关 ==================== */
    public void setWithCover(boolean withCover) {
        if (this.withCover == withCover) return;
        this.withCover = withCover;
        notifyItemRangeChanged(0, getItemCount());
    }

    public boolean isWithCover() {
        return withCover;
    }

    /* ==================== ViewHolder 创建 ==================== */
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.adapter_comic_lite, parent, false);
        return new ViewHolder(view);
    }

    /* ==================== 绑定 ==================== */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context ctx = holder.itemView.getContext();
        ComicLite item = getItem(position);

        // config 延迟初始化（原逻辑保持），并同步给三路加载器
        if (config == null) {
            config = ComicLiteConfig.defaultConfig(ctx);
            if (enabled) debugLog.d("config 为 null，延迟初始化默认配置");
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
        if (withCover) {
            coverLoader.load(ctx, holder.coverView, item.getCover(),
                    holder.getBindingAdapterPosition());
        } else {
            // 清请求再隐藏：holder 复用时避免旧请求残留 / 旧图闪现
            coverLoader.clear(holder.coverView);
            holder.coverView.setVisibility(View.GONE);
        }

        /* ---- 信息区 ---- */
        // [R7] 保留 XML 的 center_vertical，同时补上水平居中
        holder.infoContainer.setGravity(Gravity.CENTER);
        bindInfoContainer(holder.infoContainer, ctx, item);

        /* ---- 点击 ---- */
        holder.card.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos < 0) return;
            if (enabled) {
                debugLog.d(getClass().getSimpleName() + "点击了 位置=" + pos
                        + "  数据=" + item.toLogString());
            }
            if (listener != null) {
                // 与迁移前一致：回调取当前列表对象，不用 lambda 捕获的旧 item
                listener.onItemClick(getItem(pos), pos);
            }
        });
    }

    /* ==================== 信息区（动态 TextView） ==================== */
    private void bindInfoContainer(LinearLayout container, Context ctx, ComicLite item) {
        // 只显示 4 个字段，有值才加入
        // 顺序：连载状态 → 最新章节 → 评分 → 人气
        // author / chapterCount / tags / updateDate 不在列表页显示
        List<String> infoList = new ArrayList<>();
        if (!TextUtils.isEmpty(item.getStatus())) infoList.add(item.getStatus());
        if (!TextUtils.isEmpty(item.getLatestChapter())) infoList.add(item.getLatestChapter());
        if (!TextUtils.isEmpty(item.getRating())) infoList.add(item.getRating());
        if (!TextUtils.isEmpty(item.getViews())) infoList.add(item.getViews());

        // 第一步：收集已有的动态 TextView
        List<TextView> existingTextViews = new ArrayList<>();
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (child instanceof TextView) {
                existingTextViews.add((TextView) child);
            }
        }

        // 第二步：复用已有 TextView
        int reuseCount = Math.min(existingTextViews.size(), infoList.size());
        for (int i = 0; i < reuseCount; i++) {
            TextView tv = existingTextViews.get(i);
            tv.setText(infoList.get(i));
            tv.setTextColor(config.infoTextColor);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.infoTextSize);
            tv.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tv.getLayoutParams();
            if (lp != null) {
                lp.gravity = Gravity.CENTER_VERTICAL;
            }
            tv.setVisibility(View.VISIBLE);
        }

        // 第三步：不够就新建
        for (int i = reuseCount; i < infoList.size(); i++) {
            TextView tv = createInfoTextView(ctx, container);
            tv.setText(infoList.get(i));
            tv.setTextColor(config.infoTextColor);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.infoTextSize);
        }

        // 第四步：多余的 TextView 隐藏
        for (int i = infoList.size(); i < existingTextViews.size(); i++) {
            existingTextViews.get(i).setVisibility(View.GONE);
        }
    }

    private TextView createInfoTextView(Context ctx, LinearLayout container) {
        TextView tv = new TextView(ctx);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp2px(ctx, 8));
        lp.gravity = Gravity.CENTER_VERTICAL;
        tv.setLayoutParams(lp);
        tv.setMaxLines(1);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        container.addView(tv);
        return tv;
    }

    /* ==================== ViewHolder ==================== */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        CardView card;
        ImageView coverView;
        TextView titleView;
        LinearLayout infoContainer;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.item);
            coverView = itemView.findViewById(R.id.coverView);
            titleView = itemView.findViewById(R.id.titleView);
            infoContainer = itemView.findViewById(R.id.infoContainer);
        }
    }

    /* ==================== 工具 ==================== */
    private int dp2px(Context ctx, int dp) {
        return (int) (dp * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }
}
