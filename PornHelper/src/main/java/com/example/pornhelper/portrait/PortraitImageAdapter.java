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
 * PortraitImageAdapter
 * ============================================================

 * 写真图片列表适配器（ListAdapter + DiffUtil）
 * 数据源为图片 URL 字符串列表，按 url 判同
 * 支持卡片样式、图片加载（普通 / AES / Cookie-Header 三路分支）、
 * 点击回调

 * 功能覆盖：
 *   - 卡片背景色、圆角
 *   - 图片加载三路分支（AES > Cookie/Header > 普通）
 *   - 点击回调（OnItemClickListener）

 * 鉴权参数运行时互斥切换：
 *   - setAesKeyIv()        → AES 模式
 *   - setCookiesHeaders()  → Cookie/Header 模式
 *   - clearAuthParams()    → 普通模式

 * 布局：
 *   - R.layout.adapter_portrait_image

 * 日志：
 *   - 实例级 DebugLog + enabled 开关
 *   - 格式对齐 PortraitLiteAdapter

 * ============================================================
 * 使用范例
 * ============================================================

 * 1. 普通模式（无鉴权）：
 * <pre>
 * List<String> urls = new ArrayList<>();
 * PortraitImageConfig config = PortraitImageConfig.defaultConfig(context);
 *
 * PortraitImageAdapter adapter = new PortraitImageAdapter(urls, config);
 * adapter.setOnItemClickListener((url, position) -> {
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
 * Map<String, String> cookies = new HashMap<>();
 * Map<String, String> headers = new HashMap<>();
 * adapter.setCookiesHeaders(cookies, headers);
 * </pre>
 *
 * 4. 启用日志：
 * <pre>
 * adapter.enableLog("PortraitImage");
 * </pre>
 *
 * @date 2026-11-27
 * ============================================================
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
    private final String DEFAULT_TAG = "PortraitImageAdapter";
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
        this.debugLog = new DebugLog(DEFAULT_TAG);
        submitList(list == null ? new ArrayList<>() : new ArrayList<>(list));
    }

    public PortraitImageAdapter(@Nullable List<String> list) {
        this(list, null);
    }

    /* ==================== 数据更新 ==================== */
    public void updateData(@Nullable List<String> list) {
        int size = (list != null) ? list.size() : 0;
        if (enabled) debugLog.d(getClass().getSimpleName() + "更新数据 listSize=" + size);

        List<String> newList;
        if (list == null || list.isEmpty()) {
            newList = new ArrayList<>();
        } else {
            newList = new ArrayList<>(list);
        }

        submitList(newList, () -> {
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

        // config 延迟初始化
        if (config == null) {
            config = PortraitImageConfig.defaultConfig(ctx);
            if (enabled) debugLog.d("config 为 null，延迟初始化默认配置");
        }

        /* ---- 卡片 ---- */
        holder.card.setCardBackgroundColor(config.backgroundColor);
        if (config.backgroundRadius > 0) {
            holder.card.setRadius(dp2px(ctx, config.backgroundRadius));
        }

        /* ---- 图片 ---- */
        loadImage(holder, url, ctx);

        /* ---- 点击 ---- */
        holder.card.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos < 0) return;
            String item = getItem(pos);
            if (enabled) {
                debugLog.d(getClass().getSimpleName() + "点击了 位置=" + pos + "  url=" + item);
            }
            if (listener != null) {
                listener.onItemClick(item, pos);
            }
        });
    }

    /* ==================== 图片加载（三路分支） ==================== */
    private void loadImage(@NonNull ViewHolder holder, String url, Context ctx) {
        if (TextUtils.isEmpty(url)) {
            holder.imageView.setVisibility(View.INVISIBLE);
            holder.imageView.setImageResource(config.imageError);
            if (enabled) {
                debugLog.w(getClass().getSimpleName() + " 加载图片跳过(url无效) 位置="
                        + holder.getBindingAdapterPosition());
            }
            return;
        }

        holder.imageView.setVisibility(View.VISIBLE);

        if (config.imageHeight > 0) {
            ViewGroup.LayoutParams lp = holder.imageView.getLayoutParams();
            lp.height = dp2px(ctx, config.imageHeight);
            holder.imageView.setLayoutParams(lp);
        }

        /* ===== 1. AES ===== */
        if (!TextUtils.isEmpty(aesKey) && !TextUtils.isEmpty(aesIv)) {

            if (enabled) debugLog.d(getClass().getSimpleName() + " 图片加载模式: AES");
            try {
                LoadOption option = new LoadOption()
                        .forList()
                        .placeholder(config.imagePlaceholder)
                        .error(config.imageError)
                        .round(config.imageRoundRadius);
                option.skipMemoryCache(config.skipMemoryCache);
                option.diskCacheStrategy(config.diskCacheStrategy);

                ImageLoader.with(ctx).loadAesBitmap(
                        url, holder.imageView, option,
                        AesOption.create(aesKey, aesIv));
            } catch (Exception e) {
                if (enabled) debugLog.e(getClass().getSimpleName() + " AES加载图片错误", e);
                holder.imageView.setImageResource(config.imageError);
            }

            /* ===== 2. Cookie / Header（cookies 或 headers 有其一即可）===== */
        } else if ((cookies != null && !cookies.isEmpty()) || (headers != null && !headers.isEmpty())) {

            if (enabled) debugLog.d(getClass().getSimpleName() + " 图片加载模式: Cookie/Header");

            try {
                LoadOption option = new LoadOption()
                        .forList()
                        .placeholder(config.imagePlaceholder)
                        .error(config.imageError)
                        .round(config.imageRoundRadius);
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

                ImageLoader.with(ctx).load(url, holder.imageView, option);
            } catch (Exception e) {
                if (enabled) debugLog.e(getClass().getSimpleName() + " Cookie/Header加载图片错误", e);
                holder.imageView.setImageResource(config.imageError);
            }

            /* ===== 3. 普通 ===== */
        } else {

            if (enabled) debugLog.d(getClass().getSimpleName() + " 图片加载模式: 普通");
            try {
                RequestOptions options = new RequestOptions().transform(new CenterCrop());
                if (config.imageRoundRadius > 0) {
                    options = options.transform(
                            new CenterCrop(),
                            new RoundedCorners(dp2px(ctx, config.imageRoundRadius)));
                }

                Glide.with(ctx)
                        .load(url)
                        .apply(options)
                        .placeholder(config.imagePlaceholder)
                        .error(config.imageError)
                        .skipMemoryCache(config.skipMemoryCache)
                        .diskCacheStrategy(config.diskCacheStrategy)
                        .into(holder.imageView);
            } catch (Exception e) {
                if (enabled) debugLog.e(getClass().getSimpleName() + " 普通加载图片错误", e);
                holder.imageView.setImageResource(config.imageError);
            }
        }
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
