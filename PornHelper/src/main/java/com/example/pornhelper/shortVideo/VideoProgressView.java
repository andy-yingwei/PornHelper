package com.example.pornhelper.shortVideo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * 短视频极简进度条。

 * 只做两件事：
 *   1) 画：track / buffered / played 三条线 + 可选 thumb，全部读 ShortViewConfig；
 *   2) 发：onScrubStart / onScrub / onScrubEnd 三个事件。

 * 明确不做（避免状态双头）：
 *   · 不持有 ExoPlayer、不调用 seekTo、不启轮询
 *   · 不按 videoId 缓存进度，不认识 RecyclerView / ViewPager2 / Adapter
 *   · 不决定翻页手势；仅在 scrub 期间沿 parent 链 requestDisallowInterceptTouchEvent，
 *     作为 ViewPager2.setUserInputEnabled(false) 之外的双保险

 * 视觉线高（progressHeightDp，默认 3dp）与触摸区高度
 * （progressTouchHeightDp，默认 36dp，由 progressHost 的 LayoutParams 提供）彻底解耦。
 */
public final class VideoProgressView extends View {

    /** 拖动事件。progress 取值 0~100 */
    public interface OnScrubListener {
        void onScrubStart();
        void onScrub(int progress);
        void onScrubEnd(int progress);
    }

    @NonNull
    private ShortViewConfig config;
    @Nullable
    private OnScrubListener scrubListener;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    /** 0~100 */
    private int progress = 0;
    private int buffered = 0;
    private boolean scrubbing = false;

    // 由 applyConfig 预计算的 px 值，onDraw 不重复算
    private float lineHeightPx;
    private float thumbRadiusPx;
    private float scrubThumbRadiusPx;
    private float touchHeightPx;

    public VideoProgressView(Context context) {
        super(context);
        init();
    }

    public VideoProgressView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public VideoProgressView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        config = ShortViewConfig.getDefault();
        applyConfig(config);
    }

    /** 换肤入口：Adapter.setConfig() 时对每个存活 holder 调一次 */
    public void applyConfig(@NonNull ShortViewConfig newConfig) {
        this.config = newConfig;
        float d = getResources().getDisplayMetrics().density;
        lineHeightPx = Math.max(1f, config.progressHeightDp * d);
        thumbRadiusPx = Math.max(0f, config.progressThumbRadiusDp * d);
        scrubThumbRadiusPx = Math.max(0f, config.progressScrubThumbRadiusDp * d);
        touchHeightPx = Math.max(lineHeightPx, config.progressTouchHeightDp * d);
        invalidate();
    }

    public void setOnScrubListener(@Nullable OnScrubListener listener) {
        this.scrubListener = listener;
    }

    /**
     * 轮询主入口。scrubbing 期间忽略外部写回，防止手指位置被旧进度覆盖（双保险；
     * Controller 侧同样会在 isScrubbing 时跳过）。
     */
    public void update(int progressPercent, int bufferedPercent) {
        if (scrubbing) return;
        this.progress = clamp(progressPercent);
        this.buffered = clamp(bufferedPercent);
        invalidate();
    }

    /** seekTo 之后立即回填，避免松手瞬间回跳一帧 */
    public void setProgress(int percent) {
        if (scrubbing) return;
        this.progress = clamp(percent);
        invalidate();
    }

    public void setBuffered(int percent) {
        this.buffered = clamp(percent);
        invalidate();
    }

    public int getProgressPercent() {
        return progress;
    }

    public boolean isScrubbing() {
        return scrubbing;
    }

    // ==================== 测量 ====================

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec);
        int h;
        int mode = MeasureSpec.getMode(heightMeasureSpec);
        int size = MeasureSpec.getSize(heightMeasureSpec);
        if (mode == MeasureSpec.EXACTLY) {
            h = size;                       // 正常情况：progressHost 给 MATCH_PARENT
        } else if (mode == MeasureSpec.AT_MOST) {
            h = (int) Math.min(size, touchHeightPx);
        } else {
            h = (int) touchHeightPx;
        }
        setMeasuredDimension(w, h);
    }

    // ==================== 绘制 ====================

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        float left = getPaddingLeft();
        float right = getWidth() - getPaddingRight();
        float usable = right - left;
        if (usable <= 0) return;

        // 拖动时线轻微加粗，给出即时反馈
        float lineH = scrubbing ? lineHeightPx * 1.6f : lineHeightPx;
        float cy = getHeight() / 2f;
        float top = cy - lineH / 2f;
        float bottom = cy + lineH / 2f;
        float radius = lineH / 2f;

        // 1) 未播放细线（整段）
        paint.setColor(config.progressTrackColor);
        rect.set(left, top, right, bottom);
        canvas.drawRoundRect(rect, radius, radius, paint);

        // 2) 缓冲线
        float bufferedX = left + usable * buffered / 100f;
        if (bufferedX > left) {
            paint.setColor(config.progressBufferedColor);
            rect.set(left, top, bufferedX, bottom);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }

        // 3) 已播放线
        float playedX = left + usable * progress / 100f;
        if (playedX > left) {
            paint.setColor(config.progressColor);
            rect.set(left, top, playedX, bottom);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }

        // 4) thumb：静止半径可能为 0（不显示），拖动时放大
        float thumbR = scrubbing ? scrubThumbRadiusPx : thumbRadiusPx;
        if (thumbR > 0f) {
            float cx = Math.min(Math.max(playedX, left + thumbR), right - thumbR);
            paint.setColor(config.progressColor);
            canvas.drawCircle(cx, cy, thumbR, paint);
        }
    }

    // ==================== 触摸 ====================

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled() || !config.showProgressBar) {
            return false;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // 沿 parent 链传到 ViewPager2 内部的 RecyclerView，
                // 保证整段 scrub 手势不会翻页（Controller 那边还会再关一次 userInput）
                getParent().requestDisallowInterceptTouchEvent(true);
                scrubbing = true;
                progress = progressFromX(event.getX());
                invalidate();
                if (scrubListener != null) {
                    scrubListener.onScrubStart();
                    scrubListener.onScrub(progress);
                }
                return true;               // 必须 true，否则收不到 MOVE / UP

            case MotionEvent.ACTION_MOVE:
                progress = progressFromX(event.getX());
                invalidate();
                if (scrubListener != null) {
                    scrubListener.onScrub(progress);
                }
                return true;

            case MotionEvent.ACTION_UP:
                progress = progressFromX(event.getX());
                finishScrub();
                performClick();
                if (scrubListener != null) {
                    scrubListener.onScrubEnd(progress);
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                finishScrub();
                if (scrubListener != null) {
                    scrubListener.onScrubEnd(progress);
                }
                return true;

            default:
                return super.onTouchEvent(event);
        }
    }

    private void finishScrub() {
        scrubbing = false;
        invalidate();
        getParent().requestDisallowInterceptTouchEvent(false);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private int progressFromX(float x) {
        float left = getPaddingLeft();
        float usable = getWidth() - getPaddingRight() - left;
        if (usable <= 0) return 0;
        return clamp((int) ((x - left) / usable * 100f));
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : (Math.min(v, 100));
    }
}
