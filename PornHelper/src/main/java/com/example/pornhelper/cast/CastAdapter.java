package com.example.pornhelper.cast;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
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

import java.util.Map;

/**
 * CastAdapter —— 演员/角色横向列表 Adapter。

 * 对外 API 零增减：构造 / enableLog / disableLog / setAesKeyIv /
 * setCookiesHeaders / clearAuthParams / setListener / setListener 接口 /
 * ViewHolder / OnCastClickListener 全部保持原签名。
 */
public class CastAdapter extends ListAdapter<Cast, CastAdapter.ViewHolder> {

    // ============================================================
    // DiffUtil（复用 Cast 实体类已有方法）
    // ============================================================
    private static final DiffUtil.ItemCallback<Cast> DIFF_CALLBACK = new DiffUtil.ItemCallback<Cast>() {

        @Override
        public boolean areItemsTheSame(@NonNull Cast oldItem, @NonNull Cast newItem) {
            String oldUrl = oldItem.getUrl();
            String newUrl = newItem.getUrl();
            if (!TextUtils.isEmpty(oldUrl) && !TextUtils.isEmpty(newUrl)) {
                return oldUrl.equals(newUrl);
            }
            return oldItem.equals(newItem);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Cast oldItem, @NonNull Cast newItem) {
            return oldItem.isContentSame(newItem);
        }
    };

    // ============================================================
    // 日志（保持 static 对外签名不变）
    // ============================================================
    private static final String DEFAULT_TAG = "CastAdapter";
    private static DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private static boolean enabled = false;

    public static void enableLog(@Nullable String tag) {
        enabled = true;
        // 原实现缺全局总闸：DebugLog 的 d/w/e 都先判 static logEnabled
        DebugLog.enableLog();
        debugLog = new DebugLog((tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG);
    }

    public static void disableLog() {
        enabled = false;
    }

    // ============================================================
    // 三路加载器（替代原 aesKey/aesIv/cookies/headers/aesOption 五字段）
    // ============================================================
    private final TripleImageLoader avatarLoader = new TripleImageLoader();

    // ============================================================
    // UI 配置
    // ============================================================
    @NonNull
    private final CastConfig config;

    // ============================================================
    // 点击监听
    // ============================================================
    @Nullable
    private OnCastClickListener listener;

    // ============================================================
    // 构造
    // ============================================================

    public CastAdapter(@NonNull CastConfig config) {
        super(DIFF_CALLBACK);
        this.config = config;
        avatarLoader.setConfig(buildLoaderConfig());

        // callback 只挂一次；是否真正输出由 syncLoaderLog() 控制加载器的
        // logEnabled，DebugLog 自身的全局闸再由 debugLog.d/w/e 兜一层。
        avatarLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { debugLog.d(msg); }
            @Override public void w(String msg) { debugLog.w(msg); }
            @Override public void e(String msg, Throwable t) { debugLog.e(msg, t); }
        });
        syncLoaderLog();
    }

    /** 把 static 日志开关同步到实例加载器；enableLog/disableLog 是 static。 */
    private void syncLoaderLog() {
        if (enabled) {
            avatarLoader.enableLog(DEFAULT_TAG);
        } else {
            avatarLoader.disableLog();
        }
    }

    /** CastConfig → 公共加载器的轻量 Config；不含业务类依赖。 */
    private TripleImageLoader.Config buildLoaderConfig() {
        return new TripleImageLoader.Config()
                .placeholder(config.avatarPlaceholder)
                .error(config.avatarError)
                .roundRadiusDp(config.avatarRadius)
                // avatarSize 是宽高一致，由 onBind 复用 lp 设置，这里留 0
                .overrideSizeDp(0)
                // 列表页：url 为空时 GONE，与原 loadAvatar 一致
                .hideViewWhenUrlEmpty(true)
                .skipMemoryCache(config.skipMemoryCache)
                .diskCacheStrategy(config.diskCacheStrategy);
    }

    // ============================================================
    // 鉴权参数 setter（互斥设计，转发给 TripleImageLoader 并强制刷新）
    // ============================================================

    public void setAesKeyIv(@Nullable String aesKey, @Nullable String aesIv) {
        avatarLoader.setAesKeyIv(aesKey, aesIv);
        notifyItemRangeChanged(0, getItemCount());
    }

    public void setCookiesHeaders(@Nullable Map<String, String> cookies,
                                  @Nullable Map<String, String> headers) {
        avatarLoader.setCookiesHeaders(cookies, headers);
        notifyItemRangeChanged(0, getItemCount());
    }

    /** 清除所有鉴权，回退普通模式 */
    public void clearAuthParams() {
        avatarLoader.clearAuthParams();
        notifyItemRangeChanged(0, getItemCount());
    }

    // ============================================================
    // 点击监听
    // ============================================================

    public void setListener(@Nullable OnCastClickListener listener) {
        this.listener = listener;
    }

    // ============================================================
    // ListAdapter
    // ============================================================

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.adapter_cast, parent, false);
        ViewHolder holder = new ViewHolder(itemView);
        // config 是 final 不可变，药丸背景只需建一次（原来每次 bind 都新建）
        applyPillBackground(parent.getContext(), holder);
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        syncLoaderLog();

        Cast cast = getItem(position);
        if (cast == null) return;

        Context ctx = holder.itemView.getContext();

        // ---- 容器外观 ----
        CardView cardView = (CardView) holder.itemView;
        cardView.setCardBackgroundColor(config.background);
        cardView.setRadius(dp2px(ctx, config.backgroundRadius));

        // ---- 头像尺寸（复用已有 LayoutParams，保住 XML 其它属性）----
        int avatarPx = dp2px(ctx, config.avatarSize);
        ViewGroup.LayoutParams lp = holder.avatarView.getLayoutParams();
        lp.width = avatarPx;
        lp.height = avatarPx;
        holder.avatarView.setLayoutParams(lp);
        holder.avatarView.setScaleType(ImageView.ScaleType.CENTER_CROP);

        // ---- 头像：三路判定 / 空 url / 异常兜底全在 TripleImageLoader ----
        avatarLoader.load(ctx, holder.avatarView, cast.getAvatar(),
                holder.getBindingAdapterPosition());

        // ---- 文字 ----
        holder.castView.setText(cast.getName());
        holder.castView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, config.nameTextSize);
        holder.castView.setTextColor(config.nameTextColor);

        // ---- 点击 ----
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    // 取当前列表对象，不用 lambda 捕获的旧 cast
                    listener.onClick(getItem(pos), pos);
                }
            }
        });
    }

    // ============================================================
    // 药丸背景：完全由 CastConfig 驱动（只在 onCreateViewHolder 调一次）
    // ============================================================

    private void applyPillBackground(@NonNull Context ctx, @NonNull ViewHolder holder) {
        GradientDrawable pill = new GradientDrawable();
        pill.setShape(GradientDrawable.RECTANGLE);
        pill.setColor(Color.TRANSPARENT); // 内部透明
        pill.setCornerRadius(dp2px(ctx, 999)); // 药丸圆角
        pill.setStroke(dp2px(ctx, config.strokeWidth), config.strokeColor); // 描边
        holder.castView.setBackground(pill);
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
        final ImageView avatarView;
        final TextView castView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            avatarView = itemView.findViewById(R.id.avatarView);
            castView = itemView.findViewById(R.id.castView);
        }
    }

    // ============================================================
    // 点击接口
    // ============================================================

    public interface OnCastClickListener {
        void onClick(@NonNull Cast cast, int position);
    }
}
