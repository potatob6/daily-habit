package com.doubao.habit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 打卡成功时的彩旗庆祝动画：从指定点向上扇形炸开一堆小纸片，
 * 受重力下落、自身旋转、并做 3D 翻转（横向缩放模拟），最后淡出。
 * 纯 Canvas 绘制，无第三方库、无图片资源。
 */
public class ConfettiView extends View {

    private static final float DURATION = 1.9f;    // 总时长（秒）
    private static final float FADE_START = 1.2f;  // 开始淡出的时间点
    private static final int COUNT = 110;          // 纸片数量

    private static class Piece {
        float ox, oy, vx, vy;
        float w, h, rot0, vr;
        float flipSpeed, flipPhase;
        float wobbleAmp, wobbleFreq, wobblePhase;
        int color;
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private long startNs;
    private boolean running;
    private float gravity;

    public ConfettiView(Context context) {
        this(context, null);
    }

    public ConfettiView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setStyle(Paint.Style.FILL);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    /** 在 (x, y)（本 View 坐标系）处炸开一束彩旗。 */
    public void burst(float x, float y, int[] colors) {
        if (colors == null || colors.length == 0) return;
        float d = getResources().getDisplayMetrics().density;
        gravity = 1500f * d;

        pieces.clear();
        for (int i = 0; i < COUNT; i++) {
            Piece p = new Piece();
            double angle = -Math.PI / 2 + (rnd.nextDouble() - 0.5) * Math.PI * 1.2; // 朝上的扇形
            float speed = (420f + rnd.nextFloat() * 980f) * d;
            p.ox = x;
            p.oy = y;
            p.vx = (float) Math.cos(angle) * speed;
            p.vy = (float) Math.sin(angle) * speed;
            p.w = (5f + rnd.nextFloat() * 4f) * d;
            p.h = (10f + rnd.nextFloat() * 10f) * d;
            p.rot0 = rnd.nextFloat() * 360f;
            p.vr = (rnd.nextFloat() - 0.5f) * 900f;
            p.flipSpeed = 4f + rnd.nextFloat() * 9f;
            p.flipPhase = rnd.nextFloat() * 6.2832f;
            p.wobbleAmp = (16f + rnd.nextFloat() * 55f) * d;
            p.wobbleFreq = 1.4f + rnd.nextFloat() * 3.2f;
            p.wobblePhase = rnd.nextFloat() * 6.2832f;
            p.color = colors[rnd.nextInt(colors.length)];
            pieces.add(p);
        }
        startNs = 0;
        running = true;
        setVisibility(VISIBLE);
        invalidate();
    }

    public void cancel() {
        running = false;
        setVisibility(INVISIBLE);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!running || pieces.isEmpty()) return;

        long now = System.nanoTime();
        if (startNs == 0) startNs = now;
        float t = (now - startNs) / 1_000_000_000f;
        if (t > DURATION) {
            running = false;
            setVisibility(INVISIBLE);
            return;
        }

        float alpha = 1f;
        if (t > FADE_START) alpha = 1f - (t - FADE_START) / (DURATION - FADE_START);
        int a = (int) (Math.max(0f, Math.min(1f, alpha)) * 255);

        int bottom = getHeight() + (int) (40 * getResources().getDisplayMetrics().density);

        for (Piece p : pieces) {
            float x = p.ox + p.vx * t
                    + p.wobbleAmp * (float) Math.sin(p.wobbleFreq * t * 2f + p.wobblePhase);
            float y = p.oy + p.vy * t + 0.5f * gravity * t * t;
            if (y > bottom) continue;

            float scaleX = (float) Math.cos(p.flipSpeed * t + p.flipPhase);
            if (Math.abs(scaleX) < 0.06f) scaleX = scaleX >= 0 ? 0.06f : -0.06f;

            paint.setColor(p.color);
            paint.setAlpha(a);

            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(p.rot0 + p.vr * t);
            canvas.scale(scaleX, 1f);
            canvas.drawRect(-p.w / 2f, -p.h / 2f, p.w / 2f, p.h / 2f, paint);
            canvas.restore();
        }

        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        super.onDetachedFromWindow();
    }
}
