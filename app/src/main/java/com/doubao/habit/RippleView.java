package com.doubao.habit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * 背景涟漪：从大按钮圆心向外扩散的单圈同心圆，边扩大边淡出，每 CYCLE 毫秒一圈。
 *
 * 该 View 铺满整屏（放在页面最底层），所以圆可以一直扩到屏幕四角，
 * 不会被按钮或卡片的小方框裁掉；圆心与起始半径由外部按按钮位置换算后传入。
 * 系统关闭动画（Animator 时长缩放为 0）时自动不画，省电。
 */
public class RippleView extends View {

    private static final long CYCLE = 7000L;       // 一圈的完整周期：7 秒一次
    private static final float START_ALPHA = 0.30f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator anim;
    private float phase;                 // 0..1 循环进度
    private int color = 0xFF4ADE80;

    private float cx = -1f, cy = -1f;    // 圆心（View 坐标），未设置时取自身中心
    private float startRadius = -1f;     // 起始半径（px），未设置时取 min(w,h)/2

    public RippleView(Context c) {
        this(c, null);
    }

    public RippleView(Context c, AttributeSet a) {
        super(c, a);
        paint.setStyle(Paint.Style.STROKE);
        TypedArray ta = c.obtainStyledAttributes(new int[]{R.attr.accent});
        color = ta.getColor(0, color);
        ta.recycle();
    }

    /** 换主题色后重设颜色。 */
    public void setColor(int color) {
        this.color = color;
        invalidate();
    }

    /** 设置圆心（本 View 坐标系内的像素坐标）。 */
    public void setCenter(float x, float y) {
        this.cx = x;
        this.cy = y;
        invalidate();
    }

    /** 设置起始半径（一般是按钮半径，让涟漪从按钮边缘起步）。 */
    public void setStartRadius(float r) {
        this.startRadius = r;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) start();
        else stop();
    }

    private void start() {
        if (!isShown() || !ValueAnimator.areAnimatorsEnabled()) return;
        if (anim != null && anim.isRunning()) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(CYCLE);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    private void stop() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        if (getWidth() == 0 || getHeight() == 0) return;

        float x = cx >= 0 ? cx : getWidth() / 2f;
        float y = cy >= 0 ? cy : getHeight() / 2f;
        float r0 = startRadius > 0 ? startRadius : Math.min(getWidth(), getHeight()) / 4f;

        // 扩到离圆心最远的那个角之外，保证四角都铺满
        float maxR = 0f;
        for (float px : new float[]{0f, getWidth()}) {
            for (float py : new float[]{0f, getHeight()}) {
                float d = (float) Math.hypot(px - x, py - y);
                if (d > maxR) maxR = d;
            }
        }
        maxR = maxR * 1.06f;

        float t = phase;
        if (t <= 0f || t >= 1f) return;

        float ease = 1f - (1f - t) * (1f - t);          // 先快后慢，像水波扩散
        float r = r0 + (maxR - r0) * ease;
        float fadeIn = Math.min(1f, t / 0.08f);          // 起步 8% 内淡入，避免按钮边缘"跳"出
        float alpha = START_ALPHA * fadeIn * (1f - t * t); // 中段保持，末段淡出

        paint.setColor(color);
        paint.setAlpha((int) (alpha * 255));
        paint.setStrokeWidth(getResources().getDisplayMetrics().density * 1.6f);
        canvas.drawCircle(x, y, r, paint);
    }
}
