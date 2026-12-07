package com.example.pornhelper.category;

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
 * CategoryAdapter —— 分类卡片列表 Adapter（三合一融合版）
 * ============================================================

 * 封面加载优先级：AES → Cookie/Header → 普通
 * 外观：CategoryConfig 完全驱动
 * 鉴权：setter 注入，转发 TripleImageLoader

 * 对外 API 零增减：构造 / enableLog / disableLog / setAesKeyIv /
 * setCookiesHeaders / clearAuthParams / setListener / updateData /
 * onCreateViewHolder / onBindViewHolder / ViewHolder /
 * OnCategoryClickListener 全部保持原签名。
 *
 * @see CategoryConfig
 * @see Category
 */
public class CategoryAdapter extends ListAdapter<Category, CategoryAdapter.ViewHolder> {

    // ============================================================
    // DiffUtil（复用 Category 实体类已有方法）
    // ============================================================
    private static final DiffUtil.ItemCallback<Category> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Category>() {

                @Override
                public boolean areItemsTheSame(@NonNull Category oldItem, @NonNull Category newItem) {
                    String oldTitle = oldItem.getTitle();
                    String newTitle = newItem.getTitle();
                    if (!TextUtils.isEmpty(oldTitle) && !TextUtils.isEmpty(newTitle)) {
                        if (oldItem.getUrl() != null && newItem.getUrl() != null) {
                            return oldTitle.equals(newTitle) && oldItem.getUrl().equals(newItem.getUrl());
                        }
                        return oldTitle.equals(newTitle);
                    }
                    return oldItem.equals(newItem);
                }

                @Override
                public boolean areContentsTheSame(@NonNull Category oldItem, @NonNull Category newItem) {
                    return oldItem.isContentSame(newItem);
                }
            };

    /* ==================== 日志（实例级，与 CastAdapter 的 static 不同） ==================== */
    private final String DEFAULT_TAG = "CategoryAdapter";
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

    /* ==================== 三路加载器（替代原五个鉴权字段） ==================== */
    private final TripleImageLoader coverLoader = new TripleImageLoader();

    /* ==================== Config ==================== */
    @NonNull
    private final CategoryConfig config;

    @Nullable
    private OnCategoryClickListener listener;

    /* ==================== 构造 ==================== */

    public CategoryAdapter(@Nullable List<Category> list, CategoryConfig config) {
        super(DIFF_CALLBACK);

        // ---- config 兜底 ----
        // [修正] 原条件含 enabled，但构造期 enabled 恒为 false，warn 永不打印；
        //        改由 DebugLog 全局总闸决定是否输出。
        if (config == null && DebugLog.isLogEnabled()) {
            debugLog.w("CategoryConfig is null, using defaultConfig()");
        }
        this.config = config != null ? config : CategoryConfig.defaultConfig();

        coverLoader.setConfig(buildLoaderConfig());
        // callback 只挂一次，匿名类读的是实例字段 debugLog，enableLog 换 tag 后自动跟随
        coverLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { debugLog.d(msg); }
            @Override public void w(String msg) { debugLog.w(msg); }
            @Override public void e(String msg, Throwable t) { debugLog.e(msg, t); }
        });

        // ---- 数据兜底 ----
        if (list != null) {
            submitList(new ArrayList<>(list));
        } else {
            submitList(new ArrayList<>());
            if (DebugLog.isLogEnabled()) {
                debugLog.w("Category list is null, init empty list");
            }
        }
    }

    /** CategoryConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(config.coverPlaceholder)
                .error(config.coverError)
                .roundRadiusDp(config.coverRoundRadius)
                // coverHeight 由 onBind 复用 lp 设置，这里留 0
                .overrideHeightDp(0)
                // 分类卡片：coverUrl 为空时 GONE，与原 loadCover 一致
                .hideViewWhenUrlEmpty(true)
                .skipMemoryCache(config.skipMemoryCache)
                .diskCacheStrategy(config.diskCacheStrategy);
    }

    // ============================================================
    // 鉴权参数 setter（互斥设计 · 转发 TripleImageLoader 并强制刷新）
    // ============================================================

    /** 设置 AES 解密参数，自动清除 Cookie/Header */
    public void setAesKeyIv(@Nullable String aesKey, @Nullable String aesIv) {
        coverLoader.setAesKeyIv(aesKey, aesIv);
        if (enabled && DebugLog.isLogEnabled()) {
            debugLog.d("setAesKeyIv: AES已设置，cookies/headers已清空");
        }
        notifyItemRangeChanged(0, getItemCount());
    }

    /** 设置 Cookie + Header，自动清除 AES */
    public void setCookiesHeaders(@Nullable Map<String, String> cookies,
                                  @Nullable Map<String, String> headers) {
        coverLoader.setCookiesHeaders(cookies, headers);
        if (enabled && DebugLog.isLogEnabled()) {
            debugLog.d("setCookiesHeaders: Cookie/Header已设置，AES已清空");
        }
        notifyItemRangeChanged(0, getItemCount());
    }

    /** 清除所有鉴权，回退普通模式 */
    public void clearAuthParams() {
        coverLoader.clearAuthParams();
        if (enabled && DebugLog.isLogEnabled()) {
            debugLog.d("clearAuthParams: 所有鉴权参数已清除，回退普通模式");
        }
        notifyItemRangeChanged(0, getItemCount());
    }

    // ============================================================
    // 点击监听
    // ============================================================

    public void setListener(@Nullable OnCategoryClickListener listener) {
        this.listener = listener;
    }

    /**
     * 更新全部数据。通过 submitList 提交新列表，
     * DiffUtil 自动计算差异并局部刷新，无需手动调用 notifyDataSetChanged。
     */
    public void updateData(@Nullable List<Category> list) {
        if (enabled) {
            int size = (list != null) ? list.size() : 0;
            debugLog.d(getClass().getSimpleName() + "更新数据 listSize=" + size);
        }
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    /* ==================== ViewHolder 创建 ==================== */

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.adapter_category, parent, false);
        return new ViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Category category = getItem(position);
        if (category == null) return;

        Context ctx = holder.itemView.getContext();

        // ---- 容器外观 ----
        holder.cardView.setCardBackgroundColor(config.backgroundColor);
        holder.cardView.setRadius(dp2px(ctx, config.backgroundRadius));

        // ---- 标题 ----
        holder.titleView.setText(category.getTitle());
        holder.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.titleTextSize);
        holder.titleView.setTextColor(config.titleTextColor);

        // ---- 封面尺寸（复用已有 LayoutParams，保住 XML 其它属性）----
        if (config.coverHeight > 0) {
            ViewGroup.LayoutParams lp = holder.coverView.getLayoutParams();
            lp.height = dp2px(ctx, config.coverHeight);
            holder.coverView.setLayoutParams(lp);
        }

        // ---- 封面：三路判定 / 空 url / 异常兜底全在 TripleImageLoader ----
        coverLoader.load(ctx, holder.coverView, category.getCover(),
                holder.getBindingAdapterPosition());

        // ---- 信息行动态拼接 ----
        buildInfo(ctx, holder, category);

        // ---- 点击 ----
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    // 取当前列表对象，不用 lambda 捕获的旧 category
                    listener.onClick(getItem(pos), pos);
                }
            }
        });
    }

    // ============================================================
    // 信息行动态拼接（videoCount + rating）
    // ============================================================

    private void buildInfo(@NonNull Context ctx, @NonNull ViewHolder holder,
                           @NonNull Category category) {
        List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(category.getVideoCount())) parts.add(category.getVideoCount());
        if (!TextUtils.isEmpty(category.getRating())) parts.add(category.getRating());

        for (int i = 0; i < parts.size(); i++) {
            TextView tv;
            if (i < holder.infoContainer.getChildCount()) {
                tv = (TextView) holder.infoContainer.getChildAt(i);
            } else {
                tv = new TextView(ctx);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                tv.setLayoutParams(lp);
                tv.setGravity(Gravity.CENTER);
                tv.setMaxLines(1);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                holder.infoContainer.addView(tv);
            }
            tv.setText(parts.get(i));
            tv.setTextColor(config.infoTextColor);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.infoTextSize);
            tv.setVisibility(View.VISIBLE);
        }

        for (int i = parts.size(); i < holder.infoContainer.getChildCount(); i++) {
            holder.infoContainer.getChildAt(i).setVisibility(View.GONE);
        }

        holder.infoContainer.setVisibility(parts.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // ============================================================
    // 工具
    // ============================================================

    private int dp2px(@NonNull Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    // ============================================================
    // ViewHolder
    // ============================================================

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final CardView cardView;
        final ImageView coverView;
        final TextView titleView;
        final LinearLayout infoContainer;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardView = itemView.findViewById(R.id.item);
            coverView = itemView.findViewById(R.id.coverView);
            titleView = itemView.findViewById(R.id.titleView);
            infoContainer = itemView.findViewById(R.id.infoContainer);
        }
    }

    // ============================================================
    // 点击接口
    // ============================================================

    public interface OnCategoryClickListener {
        void onClick(@NonNull Category category, int position);
    }
}