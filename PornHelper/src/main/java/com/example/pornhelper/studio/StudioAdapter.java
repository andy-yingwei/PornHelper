package com.example.pornhelper.studio;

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
 * StudioAdapter（片商列表）
 * ============================================================
 * 用于展示 {@link Studio} 列表的 RecyclerView Adapter：
 *   - 封面图加载（普通 / AES 解密 / Cookie + Header 鉴权），统一交给
 *     {@link TripleImageLoader}
 *   - 收藏状态展示（favoriteView 位于 infoContainer 内，靠 "favorite" tag 排除）
 *   - 动态信息行（videoCount、rating、rank，TextView 复用/新建/隐藏）
 *   - 通过 {@link StudioConfig} 统一配置样式与行为
 *   - 基于 ListAdapter + DiffUtil 实现局部刷新
 * 封面加载优先级：AES > Cookie/Header > 普通；调用 clearAuthParams() 回退普通。
 * 使用范例：
 * <pre>
 * // 1. 准备数据（Studio 全参构造是 8 个参数，注意顺序）
 * List&lt;Studio&gt; list = new ArrayList&lt;&gt;();
 * list.add(new Studio("s001", "片商名称",
 *         "<a href="https://example.com/logo.jpg">...</a>", "120", "4.5", "TOP 10",
 *         false, "https://example.com/studio"));
 *
 * // 2. 创建 Adapter（StudioConfig 字段全 final，改配置请用 Builder + copyFrom）
 * StudioConfig config = new StudioConfig.Builder()
 *         .copyFrom(StudioConfig.defaultConfig(context))
 *         .coverHeight(220)
 *         .nameTextSize(16)
 *         .build();
 * StudioAdapter adapter = new StudioAdapter(list, config);
 *
 * // 3. 点击
 * adapter.setOnItemClickListener((item, position) -&gt; {
 *     android.util.Log.d("Studio", "点击了：" + item.getName());
 * });
 *
 * // 4. 绑定
 * recyclerView.setAdapter(adapter);
 *
 * // 5. 鉴权（互斥，setter 内会强制刷新列表）
 * adapter.setAesKeyIv("aes_key", "aes_iv");
 * Map&lt;String, String&gt; cookies = new HashMap&lt;&gt;();
 * Map&lt;String, String&gt; headers = new HashMap&lt;&gt;();
 * adapter.setCookiesHeaders(cookies, headers);
 * adapter.clearAuthParams();
 *
 * // 6. 数据 / 日志
 * adapter.updateData(newList);
 * adapter.enableLog("Studio");
 * </pre>
 *
 * @see Studio
 * @see StudioConfig
 */
public class StudioAdapter extends ListAdapter<Studio, StudioAdapter.ViewHolder> {

    /* ==================== DiffUtil ==================== */
    private static final DiffUtil.ItemCallback<Studio> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Studio>() {
                @Override
                public boolean areItemsTheSame(@NonNull Studio oldItem, @NonNull Studio newItem) {
                    String n1 = oldItem.getName();
                    String n2 = newItem.getName();
                    if (n1 != null && n2 != null) {
                        if (oldItem.getUrl() != null && newItem.getUrl() != null) {
                            return n1.equals(n2) && oldItem.getUrl().equals(newItem.getUrl());
                        }
                        return n1.equals(n2);
                    }
                    return oldItem == newItem;
                }

                @Override
                public boolean areContentsTheSame(@NonNull Studio oldItem, @NonNull Studio newItem) {
                    return oldItem.isContentSame(newItem);
                }
            };

    /* ==================== 日志 ==================== */
    private static final String DEFAULT_TAG = "StudioAdapter";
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
        // 必须一并关闭加载器：公共类 callback 非空时 logD/W/E 不看本类 enabled
        coverLoader.disableLog();
    }

    /* ==================== favorite刷新参数 ==================== */

    private String pendingName;
    private String pendingUrl;

    /* ==================== 三路加载器（替代原四个鉴权字段） ==================== */
    private final TripleImageLoader coverLoader = new TripleImageLoader();
    /** 已同步给 coverLoader 的 config 引用，避免每次 onBind 重建 Config。 */
    private StudioConfig loaderConfigApplied;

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
    private StudioConfig config;

    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(Studio item, int position);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    /* ==================== 构造 ==================== */

    public StudioAdapter(@Nullable List<Studio> list, @Nullable StudioConfig config) {
        super(DIFF_CALLBACK);
        this.config = config;

        // callback 只挂一次，匿名类读的是实例字段 debugLog，
        // enableLog 换 tag 后自动跟随；logEnabled 关闭后公共类不会再转发。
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

    public StudioAdapter(@Nullable List<Studio> list) {
        this(list, null);
    }

    /** StudioConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(config.coverPlaceholder)
                .error(config.coverError)
                .roundRadiusDp(config.coverRoundRadius)
                // 与原 loadCover 顺序等价：url 空时直接 return，不会走到这里
                .overrideHeightDp(config.coverHeight)
                // 片商列表：url 为空时 GONE，与原 loadCover 一致
                .hideViewWhenUrlEmpty(true)
                .skipMemoryCache(config.skipMemoryCache)
                .diskCacheStrategy(config.diskCacheStrategy);
    }

    /* ==================== 数据更新 ==================== */
    public void updateData(@Nullable List<Studio> list) {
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
                .inflate(R.layout.adapter_film_studio, parent, false);

        ViewHolder holder = new ViewHolder(view);
        // 标记收藏图标，让 bindInfoContainer 跳过它
        holder.favoriteView.setTag("favorite");

        return holder;
    }

    /* ==================== 绑定 ==================== */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context ctx = holder.itemView.getContext();
        Studio item = getItem(position);

        // config 延迟初始化（原逻辑保持），并同步给三路加载器
        if (config == null) {
            config = StudioConfig.defaultConfig(ctx);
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

        /* ---- 名称 ---- */
        holder.nameView.setText(item.getName());
        holder.nameView.setTextColor(config.nameTextColor);
        holder.nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.nameTextSize);

        /* ---- 封面：三路判定 / 空 url / 尺寸 / 异常兜底全在 TripleImageLoader ---- */
        coverLoader.load(ctx, holder.coverView, item.getLogo(),
                holder.getBindingAdapterPosition());

        /* ---- 信息区（收藏图标 + 动态信息行 统一在这里管理） ---- */
        holder.infoContainer.setGravity(android.view.Gravity.CENTER);
        bindInfoContainer(holder.infoContainer, ctx, item);

        /* ---- 点击 ---- */
        holder.card.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos < 0) return;
            if (enabled) {
                debugLog.d(getClass().getSimpleName() + "点击了 位置=" + pos
                        + "  数据=" + item.toLogString());
            }
            // 只记锚点，不持有对象
            pendingName = item.getName();
            pendingUrl = item.getUrl();
            if (listener != null) {
                listener.onItemClick(getItem(pos), pos);
            }
        });
    }

    /* ==================== 信息区（收藏图标 + 动态 TextView） ==================== */
    private void bindInfoContainer(LinearLayout container, Context ctx, Studio item) {
        List<String> infoList = new ArrayList<>();

        if (!TextUtils.isEmpty(item.getVideoCount())) infoList.add(item.getVideoCount());
        if (!TextUtils.isEmpty(item.getRating())) infoList.add(item.getRating());
        if (!TextUtils.isEmpty(item.getRank())) infoList.add(item.getRank());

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
            tv.setGravity(android.view.Gravity.CENTER_VERTICAL);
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

    /* ==================== 更新收藏图标 ==================== */
    /**
     * 从详情页返回后调用：翻转/同步收藏状态
     * @param newFavorite 查库后的真实收藏状态
     */
    public void applyFavorite(boolean newFavorite) {
        if (pendingName == null && pendingUrl == null) return;

        List<Studio> list = new ArrayList<>(getCurrentList());
        int target = -1;
        for (int i = 0; i < list.size(); i++) {
            Studio o = list.get(i);
            boolean nameSame = pendingName != null && pendingName.equals(o.getName());
            boolean urlSame = pendingUrl == null || Objects.equals(pendingUrl, o.getUrl());
            if (nameSame && urlSame) { target = i; break; }
        }

        if (target < 0) {
            if (enabled) debugLog.d("没有发现需要修改的条目，跳过");
            clearPending();
            return;
        }

        Studio old = list.get(target);
        Studio fresh = new Studio(old.getStudioId(), old.getName(),
                old.getLogo(), old.getVideoCount(), old.getRating(),
                old.getRank(), newFavorite, old.getUrl()
        );
        list.set(target, fresh);
        updateData(list);

        if (enabled) debugLog.d("更新位置=" + target + " fav=" + newFavorite);
        clearPending();
    }

    private void clearPending() {
        pendingName = null;
        pendingUrl = null;
    }

    /* ==================== ViewHolder ==================== */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        CardView card;
        ImageView coverView;
        ImageView favoriteView;
        TextView nameView;
        LinearLayout infoContainer;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.item);
            coverView = itemView.findViewById(R.id.coverView);
            favoriteView = itemView.findViewById(R.id.favoriteView);
            nameView = itemView.findViewById(R.id.nameView);
            infoContainer = itemView.findViewById(R.id.infoContainer);
        }
    }

    /* ==================== 工具 ==================== */
    private int dp2px(Context ctx, int dp) {
        return (int) (dp * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }
}