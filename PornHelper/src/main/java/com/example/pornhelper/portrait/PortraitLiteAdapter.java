package com.example.pornhelper.portrait;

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

/**
 * ============================================================
 * PortraitLiteAdapter
 * ============================================================
 * PortraitLite 列表适配器（ListAdapter + DiffUtil）。
 * 封面三路加载（AES > Cookie/Header > 普通）统一交给 TripleImageLoader，
 * 本类只持有实例、转发鉴权参数。

 * 功能覆盖：
 *   - 卡片背景色、圆角
 *   - 三路封面加载 + 无封面开关
 *   - 标题文字样式
 *   - 信息条动态管理（TextView 复用/新建/隐藏）
 *   - 点击回调（OnItemClickListener）

 * 布局：R.layout.adapter_portrait_lite
 * 日志：实例级 DebugLog + enabled 开关 + 三路日志经 callback 转发到同一 tag

 * ============================================================
 * 使用范例
 * ============================================================

 * 1. 普通模式（无鉴权）：
 * <pre>
 * List&lt;PortraitLite&gt; list = new ArrayList&lt;&gt;();
 * PortraitLiteConfig config = PortraitLiteConfig.defaultConfig(context);
 *
 * PortraitLiteAdapter adapter = new PortraitLiteAdapter(list, config);
 * adapter.setOnItemClickListener((item, position) -&gt; {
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
 * adapter.enableLog("PortraitLite");
 * </pre>
 */
public class PortraitLiteAdapter extends ListAdapter<PortraitLite, PortraitLiteAdapter.ViewHolder> {

    /* ==================== DiffUtil ==================== */
    private static final DiffUtil.ItemCallback<PortraitLite> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<PortraitLite>() {
                @Override
                public boolean areItemsTheSame(@NonNull PortraitLite oldItem, @NonNull PortraitLite newItem) {
                    String p1 = oldItem.getPortraitId();
                    String p2 = newItem.getPortraitId();
                    if (p1 != null && p2 != null) {
                        if (oldItem.getUrl() != null && newItem.getUrl() != null) {
                            return p1.equals(p2) && oldItem.getUrl().equals(newItem.getUrl());
                        }
                        return p1.equals(p2);
                    }
                    return oldItem == newItem;
                }

                @Override
                public boolean areContentsTheSame(@NonNull PortraitLite oldItem, @NonNull PortraitLite newItem) {
                    return oldItem.isContentSame(newItem);
                }
            };

    /* ==================== 日志 ==================== */
    private static final String DEFAULT_TAG = "PortraitLiteAdapter";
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

    /* ==================== 三路加载器（替代原四个鉴权字段） ==================== */
    private final TripleImageLoader coverLoader = new TripleImageLoader();
    /** 已同步给 coverLoader 的 config 引用，避免每次 onBind 重建 Config。 */
    private PortraitLiteConfig loaderConfigApplied;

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
    private PortraitLiteConfig config;

    private boolean withCover = true;

    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(PortraitLite item, int position);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    /* ==================== 构造 ==================== */

    public PortraitLiteAdapter(@Nullable List<PortraitLite> list, @Nullable PortraitLiteConfig config) {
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

    public PortraitLiteAdapter(@Nullable List<PortraitLite> list) {
        this(list, null);
    }

    /** PortraitLiteConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(config.coverPlaceholder)
                .error(config.coverError)
                .roundRadiusDp(config.coverRoundRadius)
                // 与原 loadCover 顺序等价：空 url 时直接 return，不会走到这里
                .overrideHeightDp(config.coverHeight)
                // 列表页：url 为空时 GONE，与原 loadCover 一致
                .hideViewWhenUrlEmpty(true)
                .skipMemoryCache(config.skipMemoryCache)
                .diskCacheStrategy(config.diskCacheStrategy);
    }

    /* ==================== 数据更新 ==================== */
    public void updateData(@Nullable List<PortraitLite> list) {
        int size = (list != null) ? list.size() : 0;
        if (enabled) debugLog.d(getClass().getSimpleName() + "更新数据 listSize=" + size);

        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list), () -> {
        });
    }

    /* ==================== 无封面开关 ==================== */
    public void setWithCover(boolean withCover) {
        if (this.withCover == withCover) return;
        this.withCover = withCover;
        // 原来只改字段不刷新，DiffUtil 不会重新 onBind，运行时切换不生效
        notifyItemRangeChanged(0, getItemCount());
    }

    /* ==================== ViewHolder 创建 ==================== */
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.adapter_portrait_lite, parent, false);
        return new ViewHolder(view);
    }

    /* ==================== 绑定 ==================== */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context ctx = holder.itemView.getContext();
        PortraitLite item = getItem(position);

        // config 延迟初始化（原逻辑保持），并同步给三路加载器
        if (config == null) {
            config = PortraitLiteConfig.defaultConfig(ctx);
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
        // adapter_portrait_lite.xml 的 infoContainer 有
        // android:gravity="center_vertical"，原来的 CENTER_HORIZONTAL
        // 会单方面覆盖掉垂直居中，改成 CENTER 两个方向都保留。
        holder.infoContainer.setGravity(android.view.Gravity.CENTER);
        bindInfoContainer(holder.infoContainer, ctx, item);

        /* ---- 点击 ---- */
        holder.card.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            // [必修] 既防 -1，也防异步提交期间 pos >= 当前列表 size
            if (pos < 0 || pos >= getItemCount()) return;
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
    private void bindInfoContainer(LinearLayout container, Context ctx, PortraitLite item) {
        // 字段有值才加入，顺序：机构 → 日期 → 张数 → 评分 → 观看量
        List<String> infoList = new ArrayList<>();
        if (!TextUtils.isEmpty(item.getStudio())) infoList.add(item.getStudio());
        if (!TextUtils.isEmpty(item.getDate())) infoList.add(item.getDate());
        if (!TextUtils.isEmpty(item.getNumber())) infoList.add(item.getNumber());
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
            tv.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tv.getLayoutParams();
            if (lp != null) {
                lp.gravity = android.view.Gravity.CENTER_VERTICAL;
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
        tv.setGravity(android.view.Gravity.CENTER_VERTICAL);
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

