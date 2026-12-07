package com.example.pornhelper.actor;

import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.example.pornhelper.R;
import com.example.pornhelper.dao.FavoriteActorDAO;
import com.example.pornhelper.helper.DebugLog;
import com.example.pornhelper.helper.TripleImageLoader;
import com.example.pornhelper.table.FavoriteActor;
import com.google.android.material.button.MaterialButton;
import com.varunest.sparkbutton.SparkButton;

import java.util.Map;

/**
 * ActorProfileView —— 演员卡片自定义控件（三合一合并版）。

 * 头像三路（AES > Cookie/Header > 普通）已统一交给 TripleImageLoader，
 * 与 ActorLiteAdapter 同口径：AES 明文不落盘、三路都用 Glide.with(imageView)
 * 生命周期锚点。url 为空时保持 VISIBLE + 占位图（详情页行为，由
 * Config.hideViewWhenUrlEmpty=false 保留），不改成列表页的 GONE。

 * 收藏状态来源：profile.getActorLite().isFavorite()（setData 传入）。
 */
public class ActorProfileView extends LinearLayout {

    // 日志
    private final String DEFAULT_TAG = "ActorProfileView";
    private DebugLog debugLog = new DebugLog(DEFAULT_TAG);
    private boolean enabled = false;

    public void enableLog(String tag) {
        enabled = true;
        // 原实现缺全局总闸：DebugLog 的设计要求先 enableLog() 才会输出
        DebugLog.enableLog();
        debugLog = new DebugLog((tag != null && !tag.trim().isEmpty()) ? tag : DEFAULT_TAG);
        FavoriteActorDAO.enableLog(tag);

        avatarLoader.enableLog(tag);
        avatarLoader.setLogCallback(new TripleImageLoader.LogCallback() {
            @Override public void d(String msg) { debugLog.d(msg); }
            @Override public void w(String msg) { debugLog.w(msg); }
            @Override public void e(String msg, Throwable t) { debugLog.e(msg, t); }
        });
    }

    public void disableLog() {
        enabled = false;
        // 原实现只关本 View 的 enabled，DAO 的 static 开关会一直开着
        FavoriteActorDAO.disableLog();
        avatarLoader.setLogCallback(null);
        avatarLoader.disableLog();
    }

    // 三路加载器（替代原来的 aesKey/aesIv/cookies/headers 四字段）
    private final TripleImageLoader avatarLoader = new TripleImageLoader();

    // UI 配置
    private ActorProfileConfig cfg;

    // 数据 & 状态
    private ActorProfile profile;
    private boolean currentFav;
    private boolean bioExpanded = false;
    /** 简介展开/折叠的高度动画；clearViews / setArrowExpanded 需要能取消它。 */
    private ValueAnimator heightAnimator;

    // 回调
    private OnFavoriteActionListener favListener;

    // 布局控件引用
    private LinearLayout mainLayout;
    private ImageView avatarImageView;
    private TextView nameTextView;
    private ImageView arrowImageView;
    private ViewGroup biographyLayout;
    private TextView biographyView;
    private LinearLayout infoContainer;

    private SparkButton sparkButton;
    private MaterialButton favoriteMaterialButton;

    // 构造

    public ActorProfileView(Context context) {
        this(context, null);
    }

    public ActorProfileView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        this.cfg = ActorProfileConfig.defaultConfig(context);
        syncLoaderConfig();
        initView();
    }

    // 初始化

    private void initView() {
        View root = LayoutInflater.from(getContext()).inflate(R.layout.view_actor_profile, this, true);

        mainLayout = root.findViewById(R.id.mainLayout);
        avatarImageView = root.findViewById(R.id.avatarImageView);
        nameTextView = root.findViewById(R.id.nameTextView);
        arrowImageView = root.findViewById(R.id.arrowImageView);
        biographyLayout = root.findViewById(R.id.biographyLayout);
        biographyView = root.findViewById(R.id.biographyView);
        infoContainer = root.findViewById(R.id.infoContainer);

        sparkButton = root.findViewById(R.id.sparkButton);
        favoriteMaterialButton = root.findViewById(R.id.favoriteMaterialButton);

        sparkButton.setEnabled(false);

        arrowImageView.setOnClickListener(v -> toggleBiography());
        favoriteMaterialButton.setOnClickListener(v -> onFavButtonClicked());
    }

    // Config

    public ActorProfileView setConfig(ActorProfileConfig c) {
        this.cfg = c == null ? ActorProfileConfig.defaultConfig(getContext()) : c;
        applyConfig();
        applyFavStyle(currentFav, false);
        syncArrow();
        // reloadAvatar() 内部会 syncLoaderConfig()，这里不重复调用
        reloadAvatar();
        return this;
    }

    public ActorProfileConfig getConfig() {
        return cfg;
    }

    private void syncLoaderConfig() {
        avatarLoader.setConfig(new TripleImageLoader.Config()
                .placeholder(cfg.avatarPlaceholder)
                .error(cfg.avatarError)
                .roundRadiusDp(cfg.avatarRadius)
                // avatarSize 由 applyConfig() 复用 lp 设置（宽高一致），这里留 0
                .overrideSizeDp(0)
                // 详情页：url 为空时显示占位图，不隐藏头像区
                .hideViewWhenUrlEmpty(false)
                .skipMemoryCache(cfg.skipMemoryCache)
                .diskCacheStrategy(cfg.diskCacheStrategy));
    }

    private void reloadAvatar() {
        syncLoaderConfig();
        if (profile != null && profile.getActorLite() != null) {
            avatarLoader.load(getContext(), avatarImageView,
                    profile.getActorLite().getAvatar());
        } else {
            avatarLoader.clear(avatarImageView);
            if (cfg.avatarPlaceholder != 0) {
                avatarImageView.setImageResource(cfg.avatarPlaceholder);
            }
        }
    }

    // 业务参数 setter（决定头像加载策略）

    public void setAesKeyIv(String aesKey, String aesIv) {
        avatarLoader.setAesKeyIv(aesKey, aesIv);
        reloadAvatar();
    }

    public void setCookiesHeaders(Map<String, String> cookies, Map<String, String> headers) {
        avatarLoader.setCookiesHeaders(cookies, headers);
        reloadAvatar();
    }

    public void clearAuthParams() {
        avatarLoader.clearAuthParams();
        reloadAvatar();
    }

    // 数据入口（对外主入口）

    public void setData(ActorProfile p) {
        this.profile = p;

        if (enabled) {
            debugLog.d(getClass().getSimpleName() + "绑定数据: " + (p != null ? p.toLogString() : "null"));
        }

        syncLoaderConfig();
        applyConfig();

        if (p == null || p.getActorLite() == null) {
            clearViews();
            return;
        }

        bindData();

        boolean fav = profile.getActorLite().isFavorite();
        if (enabled) {
            debugLog.d(getClass().getSimpleName() + "查询收藏状态 name="
                    + p.getActorLite().getName() + " 结果=" + fav);
        }
        applyFavStyle(fav, false);
        syncArrow();
    }

    private void clearViews() {
        avatarLoader.clear(avatarImageView);
        if (cfg.avatarPlaceholder != 0) {
            avatarImageView.setImageResource(cfg.avatarPlaceholder);
        }
        nameTextView.setText("");
        nameTextView.setVisibility(View.GONE);
        biographyView.setText("");
        // 先停掉可能仍在跑的简介高度动画：它的 updateListener 会继续改写
        // 已 GONE 的 lp.height，并把中间 px 值残留下来。
        cancelHeightAnimation();
        ViewGroup.LayoutParams bioLp = biographyLayout.getLayoutParams();
        if (bioLp != null) {
            bioLp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        }
        biographyLayout.requestLayout();
        arrowImageView.setVisibility(View.GONE);
        arrowImageView.setClickable(false);
        biographyLayout.setVisibility(View.GONE);
        bioExpanded = false;
        infoContainer.removeAllViews();
        applyFavStyle(false, false);
        syncArrow();
    }

    // 收藏按钮点击

    private void onFavButtonClicked() {
        if (profile == null) return;

        ActorLite lite = profile.getActorLite();
        if (lite == null) return;

        boolean willFav = !currentFav;

        if (enabled) {
            debugLog.d(getClass().getSimpleName() + " 收藏按钮被点击 name=" + lite.getName()
                    + " currentFav=" + currentFav + " willFav=" + willFav);
        }
        if (favListener != null) {
            favListener.onFavoriteClick(profile, willFav);
        }

        if (willFav) {
            // name 是删除依据（deleteByName），必须非空
            if (lite.getName() == null || lite.getName().trim().isEmpty()) {
                if (enabled) {
                    debugLog.w(getClass().getSimpleName() + " 收藏失败：name 为空");
                }
                return;
            }

            // url 为空时存空字符串，避免存 null
            String safeUrl = lite.getUrl() != null ? lite.getUrl() : "";

            FavoriteActor actor = new FavoriteActor();
            actor.setName(lite.getName().trim());
            actor.setUrl(safeUrl);

            if (lite.getActorId() != null && !lite.getActorId().isEmpty()) {
                actor.setActorId(lite.getActorId());
            }
            if (lite.getAvatar() != null && !lite.getAvatar().isEmpty()) {
                actor.setAvatar(lite.getAvatar());
            }
            if (lite.getRank() != null && !lite.getRank().isEmpty()) {
                actor.setRank(lite.getRank());
            }
            if (lite.getVideoCount() != null && !lite.getVideoCount().isEmpty()) {
                actor.setVideoCount(lite.getVideoCount());
            }
            if (lite.getViews() != null && !lite.getViews().isEmpty()) {
                actor.setViews(lite.getViews());
            }
            if (lite.getRating() != null && !lite.getRating().isEmpty()) {
                actor.setRating(lite.getRating());
            }

            FavoriteActorDAO.insertIfNameNotExists(actor);
            applyFavStyle(true, true);
        } else {
            // 取消收藏：name 为空时无法定位记录，直接跳过
            if (lite.getName() == null || lite.getName().trim().isEmpty()) {
                if (enabled) {
                    debugLog.w(getClass().getSimpleName() + " 取消收藏失败：name 为空");
                }
                return;
            }
            FavoriteActorDAO.deleteByName(lite.getName().trim());
            applyFavStyle(false, false);
        }
    }

    // 收藏样式

    private void applyFavStyle(boolean fav, boolean allowAnim) {
        currentFav = fav;
        favoriteMaterialButton.setText(fav ? cfg.favRemoveText : cfg.favAddText);
        favoriteMaterialButton.setTextColor(fav ? cfg.favTextColorActive : cfg.favTextColor);
        favoriteMaterialButton.setBackgroundColor(fav ? cfg.favBackgroundActive : cfg.favBackground);
        favoriteMaterialButton.setStrokeColor(
                android.content.res.ColorStateList.valueOf(fav ? cfg.favStrokeActive : cfg.favStroke)
        );
        favoriteMaterialButton.setStrokeWidth(dp(cfg.favStrokeWidth));
        favoriteMaterialButton.setCornerRadius(dp(cfg.favCornerRadius));
        favoriteMaterialButton.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, cfg.favTextSize);

        sparkButton.setChecked(fav);

        if (allowAnim && fav) {
            sparkButton.post(sparkButton::playAnimation);
        }
    }

    // 箭头：简介展开/折叠

    private void toggleBiography() {
        if (arrowImageView.getVisibility() != View.VISIBLE) return;

        bioExpanded = !bioExpanded;
        syncArrow();

        if (bioExpanded) {
            biographyLayout.setVisibility(View.VISIBLE);
            biographyView.measure(
                    View.MeasureSpec.makeMeasureSpec(getWidth(), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.UNSPECIFIED
            );

            int target = biographyView.getMeasuredHeight()
                    + biographyLayout.getPaddingTop()
                    + biographyLayout.getPaddingBottom();

            biographyLayout.getLayoutParams().height = 0;
            animateHeight(0, target, () ->
                    biographyLayout.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT);

        } else {
            int start = biographyLayout.getHeight();
            animateHeight(start, 0, () -> {
                biographyLayout.setVisibility(View.GONE);
                biographyLayout.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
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
        ValueAnimator a = ValueAnimator.ofInt(from, to);
        a.setDuration(250);
        a.addUpdateListener(anim -> {
            biographyLayout.getLayoutParams().height = (int) anim.getAnimatedValue();
            biographyLayout.requestLayout();
        });
        a.addListener(new AnimatorListenerAdapter() {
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
            // 从有色改成 0 时不清掉会残留旧 tint
            arrowImageView.clearColorFilter();
        }
    }

    public void setArrowExpanded(boolean expanded) {
        if (bioExpanded == expanded) return;
        // 直接展开/折叠（无动画）：先停掉可能残留的高度动画并复位高度，
        // 否则会卡在动画中途的 px 值上。
        cancelHeightAnimation();
        ViewGroup.LayoutParams lp = biographyLayout.getLayoutParams();
        if (lp != null) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        }
        biographyLayout.requestLayout();
        bioExpanded = expanded;
        syncArrow();
        biographyLayout.setVisibility(expanded ? View.VISIBLE : View.GONE);
    }

    // Config → View 映射

    private void applyConfig() {
        if (cfg == null) return;

        mainLayout.setBackgroundColor(cfg.background);

        int avatarPx = dp(cfg.avatarSize);
        ViewGroup.LayoutParams avatarLp = avatarImageView.getLayoutParams();
        if (avatarLp != null) {
            avatarLp.width = avatarPx;
            avatarLp.height = avatarPx;
            avatarImageView.setLayoutParams(avatarLp);
        }
        avatarImageView.setScaleType(ImageView.ScaleType.CENTER_CROP);

        nameTextView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, cfg.nameTextSize);
        nameTextView.setTextColor(cfg.nameTextColor);

        int arrowPx = dp(cfg.arrowSize);
        ViewGroup.LayoutParams arrowLp = arrowImageView.getLayoutParams();
        if (arrowLp != null) {
            arrowLp.width = arrowPx;
            arrowLp.height = arrowPx;
            arrowImageView.setLayoutParams(arrowLp);
        }

        biographyView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, cfg.infoTextSize);
        biographyView.setTextColor(cfg.infoTextColor);
    }

    // 数据绑定

    private void bindData() {
        if (profile == null || profile.getActorLite() == null) return;

        ActorLite lite = profile.getActorLite();

        // ---- 头像：三路判定 / 前置 View 处理 / 异常兜底全在 TripleImageLoader ----
        avatarLoader.load(getContext(), avatarImageView, lite.getAvatar());

        // ---- 名字 ----
        nameTextView.setText(lite.getName());
        nameTextView.setVisibility(View.VISIBLE);
        // ---- 简介 ----
        String bio = profile.getBiography();
        biographyView.setText(TextUtils.isEmpty(bio) ? "" : bio);

        boolean hasBio = has(bio);
        arrowImageView.setVisibility(hasBio ? View.VISIBLE : View.GONE);
        arrowImageView.setClickable(hasBio);

        if (!hasBio) {
            bioExpanded = false;
            biographyLayout.setVisibility(View.GONE);
        }

        // ---- info 行 ----
        infoContainer.removeAllViews();
        addInfo(lite.getVideoCount(), lite.getViews());
        addInfo(profile.getAge(), profile.getBirthday());
        addInfo(profile.getHeight(), profile.getWeight());
        addInfo(profile.getBust(), profile.getHips());
        addInfo(profile.getNationality(), profile.getBirthplace());
        addInfoSingle(profile.getTags());
    }

    // 信息行

    private void addInfo(String left, String right) {
        String l = has(left) ? left.trim() : "";
        String r = has(right) ? right.trim() : "";
        if (l.isEmpty() && r.isEmpty()) return;

        TextView tv = new TextView(getContext());
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, cfg.infoTextSize);
        tv.setTextColor(cfg.infoTextColor);
        tv.setGravity(android.view.Gravity.START);
        tv.setText(l.isEmpty() ? r : (r.isEmpty() ? l : l + "        " + r));
        infoContainer.addView(tv);
    }

    private void addInfoSingle(String text) {
        if (!has(text)) return;
        TextView tv = new TextView(getContext());
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, cfg.infoTextSize);
        tv.setTextColor(cfg.infoTextColor);
        tv.setText(text);
        infoContainer.addView(tv);
    }

    // 工具

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private boolean has(String s) {
        return s != null && !s.trim().isEmpty();
    }

    // 回调

    public void setOnFavoriteActionListener(OnFavoriteActionListener l) {
        this.favListener = l;
    }

    public interface OnFavoriteActionListener {
        void onFavoriteClick(ActorProfile profile, boolean willFav);
    }

    // 对外辅助

    public ActorProfile getCurrentData() {
        return profile;
    }

    public SparkButton getSparkButton() {
        return sparkButton;
    }

    public MaterialButton getFavoriteMaterialButton() {
        return favoriteMaterialButton;
    }
}