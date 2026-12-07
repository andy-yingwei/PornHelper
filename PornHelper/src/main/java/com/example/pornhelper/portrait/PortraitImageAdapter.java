package com.example.pornhelper.portrait;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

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
 * PortraitImageAdapter
 * ============================================================
 * 写真图片列表适配器（ListAdapter + DiffUtil），数据源为图片 URL 字符串列表。
 * 图片三路加载（AES > Cookie/Header > 普通）统一交给 TripleImageLoader，
 * 本类只持有实例、转发鉴权参数。

 * 功能覆盖：
 *   - 卡片背景色、圆角
 *   - 三路图片加载 + 卡片点击回调

 * 布局：R.layout.adapter_portrait_image
 * 日志：实例级 DebugLog + enabled 开关 + 三路日志经 callback 转发到同一 tag
 * ============================================================
 * 使用范例
 * ============================================================

 * 1. 普通模式（无鉴权）：
 * <pre>
 * List&lt;String&gt; urls = new ArrayList&lt;&gt;();
 * PortraitImageConfig config = PortraitImageConfig.defaultConfig(context);
 *
 * PortraitImageAdapter adapter = new PortraitImageAdapter(urls, config);
 * adapter.setOnItemClickListener((url, position) -&gt; {
 *     // 处理点击
 * });
 * recyclerView.setAdapter(adapter);
 *
 * // 更新数据
 * adapter.updateData(newUrls);
 * </pre>
 *
 * 2. AES 模式：
 * <pre>
 * adapter.setAesKeyIv("key", "iv");
 * adapter.updateData(newUrls);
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
 * adapter.enableLog("PortraitImage");
 * </pre>
 */
public class PortraitImageAdapter extends ListAdapter<String, PortraitImageAdapter.ViewHolder> {

    /* ==================== DiffUtil ==================== */
    private static final DiffUtil.ItemCallback<String> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<String>() {
                @Override
                public boolean areItemsTheSame(@NonNull String oldItem, @NonNull String newItem) {
                    return oldItem.equals(newItem);
                }

                @Override
                public boolean areContentsTheSame(@NonNull String oldItem, @NonNull String newItem) {
                    return oldItem.equals(newItem);
                }
            };

    /* ==================== 日志 ==================== */
    private static final String DEFAULT_TAG = "PortraitImageAdapter";
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        this.enabled = true;
        DebugLog.enableLog();
        String realTag = (tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG;
        debugLog = new DebugLog(realTag);
        // 三路日志与本类其它日志用同一个 tag；callback 已在构造里挂好
        imageLoader.enableLog(realTag);
    }

    public void disableLog() {
        this.enabled = false;
        // 公共类 logD/W/E 先判 logEnabled，关掉后不会再转发到 callback
        imageLoader.disableLog();
    }

    /* ==================== 三路加载器（替代原四个鉴权字段） ==================== */
    private final TripleImageLoader imageLoader = new TripleImageLoader();
    /** 已同步给 imageLoader 的 config 引用，避免每次 onBind 重建 Config。 */
    private PortraitImageConfig loaderConfigApplied;

    public void setAesKeyIv(String key, String iv) {
        imageLoader.setAesKeyIv(key, iv);
        notifyItemRangeChanged(0, getItemCount());
    }

    public void setCookiesHeaders(Map<String, String> cookies, Map<String, String> headers) {
        imageLoader.setCookiesHeaders(cookies, headers);
        notifyItemRangeChanged(0, getItemCount());
    }

    public void clearAuthParams() {
        imageLoader.clearAuthParams();
        notifyItemRangeChanged(0, getItemCount());
    }

    /* ==================== Config ==================== */
    private PortraitImageConfig config;

    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(String url, int position);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    /* ==================== 构造 ==================== */

    public PortraitImageAdapter(@Nullable List<String> list, @Nullable PortraitImageConfig config) {
        super(DIFF_CALLBACK);
        this.config = config;

        // callback 只挂一次：匿名类读的是实例字段 debugLog，换 tag 自动跟随；
        // 未开日志时公共类 logEnabled=false，不会有任何输出。
        imageLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { debugLog.d(msg); }
            @Override public void w(String msg) { debugLog.w(msg); }
            @Override public void e(String msg, Throwable t) { debugLog.e(msg, t); }
        });

        if (config != null) {
            imageLoader.setConfig(buildLoaderConfig());
            loaderConfigApplied = config;
        }
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    public PortraitImageAdapter(@Nullable List<String> list) {
        this(list, null);
    }

    /** PortraitImageConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(config.imagePlaceholder)
                .error(config.imageError)
                .roundRadiusDp(config.imageRoundRadius)
                // 与原 loadImage 顺序等价：空 url 时直接 return，不会走到这里
                .overrideHeightDp(config.imageHeight)
                // 原 loadImage 空 url 是 INVISIBLE（保留 View），不能 GONE；
                // 取 false 后在 onBind 补后处理把可见性/图片资源改回去
                .hideViewWhenUrlEmpty(false)
                .skipMemoryCache(config.skipMemoryCache)
                .diskCacheStrategy(config.diskCacheStrategy);
    }

    /* ==================== 数据更新 ==================== */
    public void updateData(@Nullable List<String> list) {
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
                .inflate(R.layout.adapter_portrait_image, parent, false);
        return new ViewHolder(view);
    }

    /* ==================== 绑定 ==================== */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context ctx = holder.itemView.getContext();
        String url = getItem(position);

        // config 延迟初始化（原逻辑保持），并同步给三路加载器
        if (config == null) {
            config = PortraitImageConfig.defaultConfig(ctx);
            if (enabled) debugLog.d("config 为 null，延迟初始化默认配置");
        }
        if (loaderConfigApplied != config) {
            imageLoader.setConfig(buildLoaderConfig());
            loaderConfigApplied = config;
        }

        /* ---- 卡片 ---- */
        holder.card.setCardBackgroundColor(config.backgroundColor);
        if (config.backgroundRadius > 0) {
            holder.card.setRadius(dp2px(ctx, config.backgroundRadius));
        }

        /* ---- 图片：三路判定 / 尺寸 / 异常兜底全在 TripleImageLoader ---- */
        imageLoader.load(ctx, holder.imageView, url, holder.getBindingAdapterPosition());

        /* ---- 空 url 严格对齐原 loadImage ----
         * 公共类 hide=false 会置 VISIBLE 并用 placeholder 作占位图；
         * 原 loadImage 是 INVISIBLE + config.imageError，这里两行补回。
         * config.imageError 经 Builder 的 (res == 0) 兜底后不可能为 0。 */
        if (TextUtils.isEmpty(url)) {
            holder.imageView.setVisibility(View.INVISIBLE);
            holder.imageView.setImageResource(config.imageError);
        }

        /* ---- 点击 ---- */
        holder.card.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            // [必修] 既防 -1，也防异步提交期间 pos >= 当前列表 size
            if (pos < 0 || pos >= getItemCount()) return;
            String item = getItem(pos);
            if (enabled) {
                debugLog.d(getClass().getSimpleName() + "点击了 位置=" + pos + "  url=" + item);
            }
            if (listener != null) {
                listener.onItemClick(item, pos);
            }
        });
    }

    /* ==================== ViewHolder ==================== */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        CardView card;
        ImageView imageView;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.item);
            imageView = itemView.findViewById(R.id.imageView);
        }
    }

    /* ==================== 工具 ==================== */
    private int dp2px(Context ctx, int dp) {
        return (int) (dp * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }
}
