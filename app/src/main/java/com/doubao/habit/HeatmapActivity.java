package com.doubao.habit;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;

/**
 * 打卡热力图：最近 500 天，一列一周、一行一天的网格，只区分打卡/未打卡。
 * 进入方式：在「全部记录」页向上滑（与详情页→全部记录同一套手势与转场）；
 * 退出方式：向下滑或点左上角返回。
 */
public class HeatmapActivity extends Activity {

    public static final String EXTRA_ID = "habit_id";
    private static final int DAYS = 500;
    private static final LocalDate EPOCH = LocalDate.of(1970, 1, 1);

    private Db db;
    private int appliedTheme;
    private String appliedLang;
    private long habitId;
    private Db.Habit habit;

    private View content;
    private SwipeDismissLayout swipeRoot;
    private HeatmapView heatmap;
    private HorizontalScrollView hsv;
    private TextView tvHabitName, tvStat, tvLongest, tvLongestAll;

    private float releaseVelocity;
    private int maxDrag;

    private int px(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private int c(int attr) {
        return Ui.col(this, attr);
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Ui.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Ui.apply(this);
        super.onCreate(savedInstanceState);
        appliedTheme = Ui.themeRes(this);
        appliedLang = Ui.lang(this);
        setContentView(R.layout.activity_heatmap);

        db = Db.get(this);
        habitId = getIntent().getLongExtra(EXTRA_ID, -1L);

        content = findViewById(R.id.content);
        swipeRoot = findViewById(R.id.swipeRoot);
        heatmap = findViewById(R.id.heatmap);
        hsv = findViewById(R.id.hsvHeatmap);
        tvHabitName = findViewById(R.id.tvHabitName);
        tvStat = findViewById(R.id.tvStat);
        tvLongest = findViewById(R.id.tvLongest);
        tvLongestAll = findViewById(R.id.tvLongestAll);
        maxDrag = Math.round(getResources().getDisplayMetrics().heightPixels * 0.52f);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        swipeRoot.setListener(new SwipeDismissLayout.Listener() {
            @Override
            public void onDrag(float dyTotal) {
                float d = Math.max(0f, dyTotal);
                if (d > maxDrag) d = maxDrag + (d - maxDrag) * 0.35f;
                content.setTranslationY(d);
                content.setAlpha(1f - d / (float) maxDrag * 0.35f);
            }

            @Override
            public void onReleased(float dyTotal, float velocityY) {
                boolean go = dyTotal > maxDrag * 0.32f || velocityY > 1100f;
                if (go) {
                    releaseVelocity = velocityY;
                    finish();
                } else {
                    content.animate().translationY(0f).alpha(1f)
                            .setDuration(Ui.springDur(velocityY, Math.abs(dyTotal))).start();
                }
            }
        });

        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!appliedLang.equals(Ui.lang(this))) {
            recreate();
            return;
        }
        if (Ui.themeRes(this) != appliedTheme) {
            recreate();
            return;
        }
        if (content != null) {
            content.animate().cancel();
            content.setTranslationY(0f);
            content.setAlpha(1f);
        }
        releaseVelocity = 0f;
        if (db != null && habit != null) build();
    }

    @Override
    public void finish() {
        super.finish();
        int h = getResources().getDisplayMetrics().heightPixels;
        int out = releaseVelocity > 0f
                ? Ui.speedAnim(this, "down_out_", releaseVelocity, h)
                : R.anim.slide_down_out;
        releaseVelocity = 0f;
        overridePendingTransition(R.anim.stay, out);
    }

    /** 把 {起始日, 结束日} 渲染成「N 天 · 起始于 YYYY年M月D日」。 */
    private String runText(LocalDate[] best) {
        if (best == null) return getString(R.string.heat_run_none);
        long len = ChronoUnit.DAYS.between(best[0], best[1]) + 1;
        return getString(R.string.heat_run, len,
                best[0].format(Ui.fmt(this, R.string.pattern_ymd)));
    }

    /**
     * 在 [from, to] 区间内找最长的一段连续打卡，返回 {起始日, 结束日}；区间内没有记录返回 null。
     * 只按日期连续性判断，不涉及年份边界：一段连续的打卡即便跨年是同一段。
     */
    private LocalDate[] longestRun(Set<String> days, LocalDate from, LocalDate to) {
        java.util.List<LocalDate> list = new java.util.ArrayList<>();
        for (String s : days) {
            LocalDate d = LocalDate.parse(s);
            if (!d.isBefore(from) && !d.isAfter(to)) list.add(d);
        }
        if (list.isEmpty()) return null;
        java.util.Collections.sort(list);

        LocalDate bestStart = null, bestEnd = null;
        LocalDate runStart = list.get(0), prev = list.get(0);
        for (int i = 1; i < list.size(); i++) {
            LocalDate d = list.get(i);
            if (ChronoUnit.DAYS.between(prev, d) == 1) {
                prev = d;
            } else {
                if (isBetter(runStart, prev, bestStart, bestEnd)) {
                    bestStart = runStart;
                    bestEnd = prev;
                }
                runStart = d;
                prev = d;
            }
        }
        if (isBetter(runStart, prev, bestStart, bestEnd)) {
            bestStart = runStart;
            bestEnd = prev;
        }
        return new LocalDate[]{bestStart, bestEnd};
    }

    private boolean isBetter(LocalDate s, LocalDate e, LocalDate bs, LocalDate be) {
        if (bs == null) return true;
        return ChronoUnit.DAYS.between(s, e) > ChronoUnit.DAYS.between(bs, be);
    }

    private void build() {
        habit = db.habit(habitId);
        if (habit == null) {
            finish();
            return;
        }
        tvHabitName.setText(habit.name);

        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(DAYS - 1L);
        Set<String> days = db.days(habitId);

        int done = 0;
        for (String s : days) {
            LocalDate d = LocalDate.parse(s);
            if (!d.isBefore(start) && !d.isAfter(today)) done++;
        }
        int pct = Math.round(done * 100f / DAYS);
        long span = ChronoUnit.DAYS.between(start, today) + 1;
        tvStat.setText(getString(R.string.heat_stat, span, done, pct));

        // 口径一：与网格同区间，只在这 500 天里找（纯滑动窗口，与年份无关，可跨年）
        tvLongest.setText(getString(R.string.heat_longest_window, runText(longestRun(days, start, today))));

        // 口径二：有史以来全部记录里的最长连续（可能早于这 500 天）
        tvLongestAll.setText(getString(R.string.heat_longest_all, runText(longestRun(days, EPOCH, today))));

        heatmap.setData(days, today, DAYS);
        // 最新的日期在最右边，进场直接对齐到右端
        hsv.post(() -> hsv.fullScroll(View.FOCUS_RIGHT));
    }
}
