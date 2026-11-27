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

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.request.RequestOptions;
import com.example.glidehelper.AesOption;
import com.example.glidehelper.ImageLoader;
import com.example.glidehelper.LoadOption;
import com.example.pornhelper.R;
import com.example.pornhelper.helper.DebugLog;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ============================================================
 * ComicLiteAdapter
 * ============================================================

 * ComicLite 列表适配器（ListAdapter + DiffUtil）
 * 支持卡片样式、封面加载（普通 / AES / Cookie-Header 三路分支）、
 * 标题显示、信息条（status / latestChapter / rating / views）、
 * 点击回调

 * 信息条只显示 4 个字段，按此顺序：
 *   连载状态 → 最新章节 → 评分 → 人气
 * author / chapterCount / tags / updateDate 不在列表页显示，
 * 随对象传递给详情页

 * 功能覆盖：
 *   - 卡片背景色、圆角
 *   - 封面加载三路分支（AES > Cookie/Header > 普通）
 *   - 标题文字样式
 *   - 信息条动态管理（TextView 复用/新建/隐藏）
 *   - 点击回调（OnItemClickListener）

 * 鉴权参数运行时互斥切换：
 *   - setAesKeyIv()        → AES 模式
 *   - setCookiesHeaders()  → Cookie/Header 模式
 *   - clearAuthParams()    → 普通模式

 * 布局：
 *   - R.layout.adapter_comic_lite

 * 日志：
 *   - 实例级 DebugLog + enabled 开关
 *   - 格式对齐 PortraitLiteAdapter

 * ============================================================
 * 使用范例
 * ============================================================

 * 1. 普通模式（无鉴权）：
 * <pre>
 * List<ComicLite> list = new ArrayList<>();
 * ComicLiteConfig config = ComicLiteConfig.defaultConfig(context);
 *
 * ComicLiteAdapter adapter = new ComicLiteAdapter(list, config);
 * adapter.setOnItemClickListener((item, position) -> {
 *     // 处理点击
 * });
 * recyclerView.setAdapter(adapter);
 *
 * // 更新数据
 * adapter.updateData(newList);
 * </pre>
 *
 * 2. AES 模式：
 * <pre>
 * adapter.setAesKeyIv("key", "iv");
 * adapter.updateData(newList);
 * </pre>
 *
 * 3. Cookie/Header 模式：
 * <pre>
 * Map&lt;String, String&gt; cookies = new HashMap&lt;&gt;();
 * Map&lt;String, String&gt; headers = new HashMap&lt;&gt;();
 * adapter.setCookiesHeaders(cookies, headers);
 * </pre>
 *
 * 4. 启用日志：
 * <pre>
 * adapter.enableLog("ComicLite");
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
    private final String DEFAULT_TAG = "ComicLiteAdapter";
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        this.enabled = true;
        DebugLog.enableLog();
        debugLog = new DebugLog((tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG);
    }

    public void disableLog() {
        this.enabled = false;
    }

    /* ==================== 鉴权参数 ==================== */
    private String aesKey;
    private String aesIv;
    private Map<String, String> cookies;
    private Map<String, String> headers;

    public void setAesKeyIv(String key, String iv) {
        this.aesKey = key;
        this.aesIv = iv;
        this.cookies = null;
        this.headers = null;
    }

    public void setCookiesHeaders(Map<String, String> cookies, Map<String, String> headers) {
        this.cookies = cookies;
        this.headers = headers;
        this.aesKey = null;
        this.aesIv = null;
    }

    public void clearAuthParams() {
        this.aesKey = null;
        this.aesIv = null;
        this.cookies = null;
        this.headers = null;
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
        this.debugLog = new DebugLog(DEFAULT_TAG);
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    public ComicLiteAdapter(@Nullable List<ComicLite> list) {
        this(list, null);
    }

    /* ==================== 数据更新 ==================== */
    public void updateData(@Nullable List<ComicLite> list) {
        int size = (list != null) ? list.size() : 0;
        if (enabled) debugLog.d(getClass().getSimpleName() + "更新数据 listSize=" + size);

        List<ComicLite> newList;
        if (list == null || list.isEmpty()) {
            newList = new ArrayList<>();
        } else {
            newList = new ArrayList<>(list);
        }

        submitList(newList, () -> {
        });
    }

    /* ==================== 无封面开关 ==================== */
    public void setWithCover(boolean withCover) {
        this.withCover = withCover;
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

        // config 延迟初始化
        if (config == null) {
            config = ComicLiteConfig.defaultConfig(ctx);
            if (enabled) debugLog.d("config 为 null，延迟初始化默认配置");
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

        /* ---- 封面 ---- */
        if (withCover) {
            loadCover(holder, item, ctx);
        } else {
            holder.coverView.setVisibility(View.GONE);
        }

        /* ---- 信息区 ---- */
        holder.infoContainer.setGravity(Gravity.CENTER_HORIZONTAL);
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

    /* ==================== 封面加载（三路分支） ==================== */
    private void loadCover(@NonNull ViewHolder holder, ComicLite item, Context ctx) {
        String coverUrl = item.getCover();

        if (TextUtils.isEmpty(coverUrl)) {
            holder.coverView.setVisibility(View.GONE);
            if (enabled) {
                debugLog.w(getClass().getSimpleName() + " 加载封面跳过(url无效) 位置="
                        + holder.getBindingAdapterPosition());
            }
            return;
        }

        holder.coverView.setVisibility(View.VISIBLE);

        if (config.coverHeight > 0) {
            ViewGroup.LayoutParams lp = holder.coverView.getLayoutParams();
            lp.height = dp2px(ctx, config.coverHeight);
            holder.coverView.setLayoutParams(lp);
        }

        /* ===== 1. AES ===== */
        if (!TextUtils.isEmpty(aesKey) && !TextUtils.isEmpty(aesIv)) {

            if (enabled) debugLog.d(getClass().getSimpleName() + " 封面加载模式: AES");
            try {
                LoadOption option = new LoadOption()
                        .forList()
                        .placeholder(config.coverPlaceholder)
                        .error(config.coverError)
                        .round(config.coverRoundRadius);
                option.skipMemoryCache(config.skipMemoryCache);
                option.diskCacheStrategy(config.diskCacheStrategy);

                ImageLoader.with(ctx).loadAesBitmap(
                        coverUrl, holder.coverView, option,
                        AesOption.create(aesKey, aesIv));
            } catch (Exception e) {
                if (enabled) debugLog.e(getClass().getSimpleName() + " AES加载封面错误", e);
                holder.coverView.setImageResource(config.coverError);
            }

            /* ===== 2. Cookie / Header（cookies 或 headers 有其一即可）===== */
        } else if ((cookies != null && !cookies.isEmpty()) || (headers != null && !headers.isEmpty())) {

            if (enabled) debugLog.d(getClass().getSimpleName() + " 封面加载模式: Cookie/Header");

            try {
                LoadOption option = new LoadOption()
                        .forList()
                        .placeholder(config.coverPlaceholder)
                        .error(config.coverError)
                        .round(config.coverRoundRadius);
                option.skipMemoryCache(config.skipMemoryCache);
                option.diskCacheStrategy(config.diskCacheStrategy);

                if (cookies != null && !cookies.isEmpty()) {
                    option.addCookies(cookies);
                    if (enabled) debugLog.d("  添加 cookies: " + cookies.size() + " 条");
                }

                if (headers != null && !headers.isEmpty()) {
                    option.addHeaders(headers);
                    if (enabled) debugLog.d("  添加 headers: " + headers.size() + " 条");
                }

                ImageLoader.with(ctx).load(coverUrl, holder.coverView, option);
            } catch (Exception e) {
                if (enabled) debugLog.e(getClass().getSimpleName() + " Cookie/Header加载封面错误", e);
                holder.coverView.setImageResource(config.coverError);
            }

            /* ===== 3. 普通 ===== */
        } else {

            if (enabled) debugLog.d(getClass().getSimpleName() + " 封面加载模式: 普通");
            try {
                RequestOptions options = new RequestOptions().transform(new CenterCrop());
                if (config.coverRoundRadius > 0) {
                    options = options.transform(
                            new CenterCrop(),
                            new RoundedCorners(dp2px(ctx, config.coverRoundRadius)));
                }

                Glide.with(ctx)
                        .load(coverUrl)
                        .apply(options)
                        .placeholder(config.coverPlaceholder)
                        .error(config.coverError)
                        .skipMemoryCache(config.skipMemoryCache)
                        .diskCacheStrategy(config.diskCacheStrategy)
                        .into(holder.coverView);
            } catch (Exception e) {
                if (enabled) debugLog.e(getClass().getSimpleName() + " 普通加载封面错误", e);
                holder.coverView.setImageResource(config.coverError);
            }
        }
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
