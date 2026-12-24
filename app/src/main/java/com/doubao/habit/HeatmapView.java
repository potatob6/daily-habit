package com.doubao.habit;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

/**
 * GitHub 提交热力图样式的大网格：一列一周、一行一天，每格只区分"打过卡/没打卡"，
 * 不做颜色深浅梯度。自己 Canvas 绘制，500 个格子也没有 View 开销。
 */
public class HeatmapView extends View {

    private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private final Set<String> done = new HashSet<>();
    private LocalDate first, last;    // 展示区间（含）
    private LocalDate gridStart;      // 对齐到周一的起始日
    private int cols;

    private final float cell, gap, labelH;
    private final int colorOn, colorOff, colorLabel;

    public HeatmapView(Context c) {
        this(c, null);
    }

    public HeatmapView(Context c, AttributeSet a) {
        super(c, a);
        TypedArray ta = c.obtainStyledAttributes(new int[]{R.attr.accent, R.attr.cellPlain, R.attr.textFaint});
        colorOn = ta.getColor(0, 0xFF4ADE80);
        colorOff = ta.getColor(1, 0xFFE5E7EB);
        colorLabel = ta.getColor(2, 0xFF9CA3AF);
        ta.recycle();

        float d = getResources().getDisplayMetrics().density;
        cell = 13 * d;
        gap = 3 * d;
        labelH = 15 * d;
        labelPaint.setTextSize(9 * d);
        labelPaint.setColor(colorLabel);
    }

    /** doneDays 用 yyyy-MM-dd 字符串；展示 lastDay 往前 count 天。 */
    public void setData(Set<String> doneDays, LocalDate lastDay, int count) {
        done.clear();
        done.addAll(doneDays);
        last = lastDay;
        first = lastDay.minusDays(count - 1L);

        LocalDate gs = first;
        while (gs.getDayOfWeek() != DayOfWeek.MONDAY) gs = gs.minusDays(1);
        gridStart = gs;

        int spanDays = (int) ChronoUnit.DAYS.between(gridStart, last);
        cols = spanDays / 7 + 1;
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        float colW = cell + gap;
        int w = Math.round(Math.max(1, cols) * colW);
        int h = Math.round(labelH + 7 * colW);
        setMeasuredDimension(resolveSize(w, widthSpec), resolveSize(h, heightSpec));
    }

    /** 月份标签按当前语言渲染：中文「1月」、英文「Jan」。 */
    private String monthLabel(LocalDate d) {
        return d.format(Ui.fmt(getContext(), R.string.pattern_month_abbr));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (cols <= 0 || first == null) return;
        float colW = cell + gap;
        float radius = cell * 0.26f;

        // 月份标签：某列里出现"1 号"就在该列顶上写月份
        for (int c = 0; c < cols; c++) {
            LocalDate weekStart = gridStart.plusDays(7L * c);
            for (int k = 0; k < 7; k++) {
                LocalDate d = weekStart.plusDays(k);
                if (d.isBefore(first) || d.isAfter(last)) continue;
                if (d.getDayOfMonth() == 1) {
                    canvas.drawText(monthLabel(d), c * colW,
                            labelH - 4 * getResources().getDisplayMetrics().density, labelPaint);
                    break;
                }
            }
        }

        // 格子
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < 7; r++) {
                LocalDate d = gridStart.plusDays(7L * c + r);
                if (d.isBefore(first) || d.isAfter(last)) continue;
                float x = c * colW;
                float y = labelH + r * colW;
                rect.set(x, y, x + cell, y + cell);
                cellPaint.setColor(done.contains(d.toString()) ? colorOn : colorOff);
                canvas.drawRoundRect(rect, radius, radius, cellPaint);
            }
        }
    }
}
