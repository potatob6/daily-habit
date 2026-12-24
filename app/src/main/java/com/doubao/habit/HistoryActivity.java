package com.doubao.habit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/** 全部记录：月历 / 全年格子图 / 逐日列表，任意一天都能补卡。 */
public class HistoryActivity extends Activity {

    public static final String EXTRA_ID = "habit_id";

    private static final int MODE_MONTH = 0;
    private static final int MODE_YEAR = 1;
    private static final int MODE_LIST = 2;

    private static final int LIST_LIMIT = 800; // 逐日列表最多铺 800 天，更早的用月历看
    private static final int LIST_PAGE = 50;   // 每次先铺 50 行，滑到底再加 50

    private Db db;
    private int appliedTheme;
    private String appliedLang;
    private long habitId;
    private Db.Habit habit;

    private YearMonth ym;
    private int viewMode = MODE_MONTH;

    private DateTimeFormatter md, week, my, yearFmt, ymd, monthAbbr;

    private LinearLayout calBox, yearBox, listBox;
    private ScrollView yearScroll, listScroll;
    private GridLayout grid;
    private TextView tvHabitName, tvSummary, tvMonth, tvMonthStat, tvPageTip,
            segCalendar, segYear, segList, btnNextMonth;
    private View spBottom;
    private View content;
    private SwipeNavLayout swipeRoot;
    private int maxDrag;
    private int upDrag;
    private float releaseVelocity;   // 松手速度，决定退场动画时长

    private LocalDate listToday, listStart, listCursor;   // 逐日列表：今天 / 最早 / 下一行待渲染的日期
    private YearMonth listLastYm;                          // 上一行所属月份，用于插月份小标题
    private int listTotal, listRowsWanted;                 // 总天数 / 已展开到第几行
    private boolean listLoading, listTruncated;

    private int c(int attr) {
        return Ui.col(this, attr);
    }

    private int px(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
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
        setContentView(R.layout.activity_history);

        md = Ui.fmt(this, R.string.pattern_md);
        week = Ui.fmt(this, R.string.pattern_week);
        my = Ui.fmt(this, R.string.pattern_my);
        yearFmt = Ui.fmt(this, R.string.pattern_y);
        ymd = Ui.fmt(this, R.string.pattern_ymd);
        monthAbbr = Ui.fmt(this, R.string.pattern_month_abbr);

        db = Db.get(this);
        habitId = getIntent().getLongExtra(EXTRA_ID, -1);
        habit = db.habit(habitId);
        if (habit == null) {
            java.util.List<Db.Habit> all = db.habits();
            habit = all.isEmpty() ? null : all.get(0);
        }
        if (habit == null) {
            Toast.makeText(this, R.string.hist_no_habits, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        habitId = habit.id;
        ym = YearMonth.now();

        calBox = findViewById(R.id.calBox);
        yearBox = findViewById(R.id.yearBox);
        yearScroll = findViewById(R.id.yearScroll);
        listBox = findViewById(R.id.listBox);
        listScroll = findViewById(R.id.listScroll);
        listScroll.setOnScrollChangeListener((v, sx, sy, osx, osy) -> {
            if (viewMode != MODE_LIST || listCursor == null) return;
            View child = listScroll.getChildAt(0);
            if (child == null) return;
            int remain = child.getBottom() - (listScroll.getScrollY() + listScroll.getHeight());
            if (remain <= px(160)) loadMoreListRows();   // 快到底了就再铺 50 行
        });
        grid = findViewById(R.id.gridDays);
        tvHabitName = findViewById(R.id.tvHabitName);
        tvSummary = findViewById(R.id.tvSummary);
        tvMonth = findViewById(R.id.tvMonth);
        tvMonthStat = findViewById(R.id.tvMonthStat);
        tvPageTip = findViewById(R.id.tvPageTip);
        segCalendar = findViewById(R.id.segCalendar);
        segYear = findViewById(R.id.segYear);
        segList = findViewById(R.id.segList);
        btnNextMonth = findViewById(R.id.btnNextMonth);
        spBottom = findViewById(R.id.spBottom);

        content = findViewById(R.id.content);
        swipeRoot = (SwipeNavLayout) findViewById(R.id.swipeRoot);
        maxDrag = Math.round(getResources().getDisplayMetrics().heightPixels * 0.52f);
        upDrag = Math.round(getResources().getDisplayMetrics().heightPixels * 0.30f);

        // 上下双向：向下 = 回详情页，向上 = 进打卡热力图
        swipeRoot.setListener(new SwipeNavLayout.Listener() {
            @Override
            public void onDrag(float dyTotal) {
                float limit = dyTotal < 0 ? upDrag : maxDrag;            // 向上阈值比向下小一点
                float d = dyTotal;
                if (Math.abs(d) > limit) {
                    d = (d < 0 ? -limit : limit) + (d - (d < 0 ? -limit : limit)) * 0.35f;  // 越界阻尼
                }
                content.setTranslationY(d);
                content.setAlpha(1f - Math.abs(d) / limit * 0.35f);
            }

            @Override
            public void onReleased(float dyTotal, float velocityY) {
                if (dyTotal < 0) {
                    boolean go = dyTotal < -upDrag * 0.3f || velocityY < -900f;
                    if (go) openHeatmap(velocityY);
                    else springBack(dyTotal, velocityY);
                } else {
                    boolean go = dyTotal > maxDrag * 0.32f || velocityY > 1100f;
                    if (go) {
                        releaseVelocity = velocityY;
                        finish();
                    } else {
                        springBack(dyTotal, velocityY);
                    }
                }
            }

            private void springBack(float dyTotal, float velocityY) {
                content.animate().translationY(0f).alpha(1f)
                        .setDuration(Ui.springDur(velocityY, Math.abs(dyTotal))).start();
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnToday).setOnClickListener(v -> {
            ym = YearMonth.now();
            setMode(MODE_MONTH);
        });
        findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            ym = ym.minusMonths(1);
            build();
        });
        btnNextMonth.setOnClickListener(v -> {
            if (ym.isBefore(YearMonth.now())) {
                ym = ym.plusMonths(1);
                build();
            }
        });
        // 长按 ‹ › 直接整年翻页；点年月打开选择器
        findViewById(R.id.btnPrevMonth).setOnLongClickListener(v -> {
            jumpYear(-1);
            return true;
        });
        btnNextMonth.setOnLongClickListener(v -> {
            jumpYear(1);
            return true;
        });
        tvMonth.setOnClickListener(v -> showYearMonthPicker());

        segCalendar.setOnClickListener(v -> setMode(MODE_MONTH));
        segYear.setOnClickListener(v -> setMode(MODE_YEAR));
        segList.setOnClickListener(v -> setMode(MODE_LIST));

        setMode(MODE_MONTH);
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

    /** 上滑到位：进入打卡热力图，页面从下往上滑入（时长按手速算）。 */
    private void openHeatmap(float velocityY) {
        Intent i = new Intent(this, HeatmapActivity.class);
        i.putExtra(HeatmapActivity.EXTRA_ID, habitId);
        startActivity(i);
        int h = getResources().getDisplayMetrics().heightPixels;
        overridePendingTransition(Ui.speedAnim(this, "up_in_", velocityY, h), R.anim.stay);
    }

    private void styleSeg(TextView v, boolean on) {
        v.setBackgroundResource(on ? R.drawable.bg_seg_on : R.drawable.bg_seg_off);
        v.setTextColor(on ? c(R.attr.onAccent) : c(R.attr.segText));
        v.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private void setMode(int mode) {
        viewMode = mode;
        calBox.setVisibility(mode == MODE_MONTH ? View.VISIBLE : View.GONE);
        yearScroll.setVisibility(mode == MODE_YEAR ? View.VISIBLE : View.GONE);
        listScroll.setVisibility(mode == MODE_LIST ? View.VISIBLE : View.GONE);
        spBottom.setVisibility(mode == MODE_MONTH ? View.VISIBLE : View.GONE);
        styleSeg(segCalendar, mode == MODE_MONTH);
        styleSeg(segYear, mode == MODE_YEAR);
        styleSeg(segList, mode == MODE_LIST);
        build();
    }

    private void build() {
        habit = db.habit(habitId);
        if (habit == null) {
            finish();
            return;
        }
        tvHabitName.setText(habit.name);
        updateSummary();

        if (viewMode == MODE_YEAR) buildYear();
        else if (viewMode == MODE_LIST) buildList();
        else buildCalendar();
    }

    private void updateSummary() {
        LocalDate first = db.firstDay(habitId);
        String firstText = first == null
                ? getString(R.string.hist_summary_none)
                : getString(R.string.hist_summary_first, first.format(ymd));
        tvSummary.setText(getString(R.string.hist_summary, db.total(habitId), db.streak(habitId), firstText));
    }

    // ---------------- 月历 ----------------

    private void buildCalendar() {
        LocalDate today = LocalDate.now();
        YearMonth now = YearMonth.now();

        tvMonth.setText(getString(R.string.hist_month_title, ym.format(my)));
        tvMonthStat.setText(getString(R.string.hist_month_stat,
                db.countBetween(habitId, ym.atDay(1), ym.atEndOfMonth())));
        boolean canNext = ym.isBefore(now);
        btnNextMonth.setAlpha(canNext ? 1f : 0.3f);
        tvPageTip.setText(R.string.hist_tip_month);

        grid.removeAllViews();

        LocalDate first = ym.atDay(1);
        int offset = first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
        if (offset < 0) offset += 7;
        for (int i = 0; i < offset; i++) grid.addView(blankCell());

        int len = ym.lengthOfMonth();
        for (int d = 1; d <= len; d++) {
            grid.addView(dayCell(ym.atDay(d), today));
        }
        int total = offset + len;
        int tail = (7 - total % 7) % 7;
        for (int i = 0; i < tail; i++) grid.addView(blankCell());
    }

    private View blankCell() {
        TextView tv = new TextView(this);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = px(42);
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(px(1), px(2), px(1), px(2));
        tv.setLayoutParams(lp);
        return tv;
    }

    private View dayCell(final LocalDate day, LocalDate today) {
        TextView tv = new TextView(this);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = px(42);
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(px(1), px(2), px(1), px(2));
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(14);
        tv.setText(String.valueOf(day.getDayOfMonth()));

        boolean done = db.isDone(habitId, day);
        boolean future = day.isAfter(today);

        if (done) {
            tv.setBackgroundResource(R.drawable.bg_day_done);
            tv.setTextColor(c(R.attr.onAccent));
            tv.setTypeface(Typeface.DEFAULT_BOLD);
        } else if (day.equals(today)) {
            tv.setBackgroundResource(R.drawable.bg_day_today);
            tv.setTextColor(c(R.attr.accentDeep));
            tv.setTypeface(Typeface.DEFAULT_BOLD);
        } else if (future) {
            tv.setTextColor(c(R.attr.textDisabled));
        } else {
            tv.setBackgroundResource(R.drawable.bg_day_plain);
            tv.setTextColor(c(R.attr.textMain));
        }

        if (future) {
            tv.setAlpha(0.7f);
            tv.setOnClickListener(v -> Toast.makeText(this, R.string.hist_future_day, Toast.LENGTH_SHORT).show());
            return tv;
        }

        tv.setOnClickListener(v -> {
            boolean nowDone = db.toggle(habitId, day);
            Toast.makeText(this, nowDone
                            ? getString(R.string.hist_day_checked, day.format(md))
                            : getString(R.string.hist_day_undone, day.format(md)),
                    Toast.LENGTH_SHORT).show();
            build();
        });
        return tv;
    }

    // ---------------- 全年格子图 ----------------

    private void buildYear() {
        final int year = ym.getYear();
        final LocalDate today = LocalDate.now();
        final YearMonth now = YearMonth.now();
        yearBox.removeAllViews();

        LocalDate ys = LocalDate.of(year, 1, 1);
        LocalDate ye = LocalDate.of(year, 12, 31);
        int done = db.countBetween(habitId, ys, ye);
        int yearDays = ys.isLeapYear() ? 366 : 365;
        int pct = Math.round(done * 100f / yearDays);

        // 顶部：‹ 2026年 ›
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView prevY = new TextView(this);
        prevY.setText("‹");
        prevY.setTextSize(20);
        prevY.setTextColor(c(R.attr.accentDeep));
        prevY.setGravity(Gravity.CENTER);
        prevY.setLayoutParams(new LinearLayout.LayoutParams(px(44), px(40)));

        TextView title = new TextView(this);
        title.setText(getString(R.string.hist_month_title, ys.format(yearFmt)));
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(c(R.attr.textMain));
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, px(40), 1f));
        title.setClickable(true);

        TextView nextY = new TextView(this);
        nextY.setText("›");
        nextY.setTextSize(20);
        nextY.setTextColor(c(R.attr.accentDeep));
        nextY.setGravity(Gravity.CENTER);
        nextY.setLayoutParams(new LinearLayout.LayoutParams(px(44), px(40)));
        nextY.setAlpha(year < now.getYear() ? 1f : 0.3f);

        head.addView(prevY);
        head.addView(title);
        head.addView(nextY);
        yearBox.addView(head);

        TextView sum = new TextView(this);
        sum.setText(getString(R.string.hist_year_sum, done, yearDays, pct));
        sum.setTextSize(12);
        sum.setTextColor(c(R.attr.textSub));
        sum.setGravity(Gravity.CENTER);
        sum.setPadding(0, 0, 0, px(2));
        yearBox.addView(sum);

        // 该年份范围内的最长连续（未来日期不参与）
        LocalDate runEnd = ye.isAfter(today) ? today : ye;
        LocalDate[] best = longestRun(ys, runEnd);
        TextView sum2 = new TextView(this);
        sum2.setText(best == null
                ? getString(R.string.hist_year_longest_none)
                : getString(R.string.hist_year_longest,
                java.time.temporal.ChronoUnit.DAYS.between(best[0], best[1]) + 1,
                best[0].format(md)));
        sum2.setTextSize(12);
        sum2.setTextColor(c(R.attr.textSub));
        sum2.setGravity(Gravity.CENTER);
        sum2.setPadding(0, 0, 0, px(6));
        yearBox.addView(sum2);

        // 12 个月的小格子，一眼看全年
        GridLayout months = new GridLayout(this);
        months.setColumnCount(3);
        months.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        for (int m = 1; m <= 12; m++) {
            months.addView(monthBlock(year, m, today));
        }
        yearBox.addView(months);

        // 图例
        LinearLayout legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.setGravity(Gravity.CENTER);
        legend.setPadding(0, px(10), 0, px(4));
        legend.addView(legendItem(false));
        legend.addView(legendItem(true));
        yearBox.addView(legend);

        final int fYear = year;
        prevY.setOnClickListener(v -> {
            ym = YearMonth.of(fYear - 1, ym.getMonthValue());
            build();
        });
        nextY.setOnClickListener(v -> {
            if (fYear < now.getYear()) {
                ym = YearMonth.of(fYear + 1, ym.getMonthValue());
                build();
            }
        });
        title.setOnClickListener(v -> showYearMonthPicker());

        tvPageTip.setText(R.string.hist_tip_year);
    }

    /**
     * 在 [from, to] 区间里找最长的一段连续打卡，返回 {起始日, 结束日}；
     * 一天都没有则返回 null。只查一次数据库，日期字符串按 ISO（yyyy-MM-dd）比对。
     */
    private LocalDate[] longestRun(LocalDate from, LocalDate to) {
        java.util.Set<String> set = db.days(habitId);
        LocalDate bestStart = null, bestEnd = null, runStart = null;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (set.contains(DateTimeFormatter.ISO_LOCAL_DATE.format(d))) {
                if (runStart == null) runStart = d;
                if (bestStart == null
                        || java.time.temporal.ChronoUnit.DAYS.between(runStart, d)
                        > java.time.temporal.ChronoUnit.DAYS.between(bestStart, bestEnd)) {
                    bestStart = runStart;
                    bestEnd = d;
                }
            } else {
                runStart = null;
            }
        }
        return bestStart == null ? null : new LocalDate[]{bestStart, bestEnd};
    }

    private View monthBlock(final int year, final int m, LocalDate today) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(px(4), px(6), px(4), px(4));
        box.setLayoutParams(lp);

        TextView label = new TextView(this);
        label.setText(LocalDate.of(year, m, 1).format(monthAbbr));
        label.setTextSize(10);
        label.setTextColor(c(R.attr.textFaint));
        label.setPadding(px(2), 0, 0, px(3));
        box.addView(label);

        GridLayout g = new GridLayout(this);
        g.setColumnCount(7);

        LocalDate first = LocalDate.of(year, m, 1);
        int offset = first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
        if (offset < 0) offset += 7;
        for (int i = 0; i < offset; i++) {
            TextView blank = new TextView(this);
            g.addView(blank, miniLp());
        }
        int len = YearMonth.of(year, m).lengthOfMonth();
        for (int d = 1; d <= len; d++) {
            g.addView(miniCell(LocalDate.of(year, m, d), today), miniLp());
        }
        int totalCells = offset + len;
        for (int i = 0; i < (7 - totalCells % 7) % 7; i++) {
            TextView blank = new TextView(this);
            g.addView(blank, miniLp());
        }
        box.addView(g);

        final YearMonth target = YearMonth.of(year, m);
        box.setOnClickListener(v -> {
            ym = target;
            setMode(MODE_MONTH);
        });
        return box;
    }

    private GridLayout.LayoutParams miniLp() {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        int size = px(10);
        lp.width = size;
        lp.height = size;
        lp.setMargins(px(1), px(1), px(1), px(1));
        return lp;
    }

    private View miniCell(final LocalDate day, LocalDate today) {
        TextView tv = new TextView(this);
        boolean done = db.isDone(habitId, day);
        boolean future = day.isAfter(today);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        if (done) {
            bg.setColor(c(R.attr.accent));
        } else if (day.equals(today)) {
            bg.setColor(c(R.attr.accentSoft));
            bg.setStroke(px(1), c(R.attr.accent));
        } else if (future) {
            bg.setColor(c(R.attr.cellPlain));
        } else {
            bg.setColor(c(R.attr.cellPlain));
        }
        tv.setBackground(bg);
        if (future) tv.setAlpha(0.45f);
        return tv;
    }

    private View legendItem(boolean done) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(8), 0, px(8), 0);

        TextView dot = new TextView(this);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(px(9), px(9));
        dlp.setMarginEnd(px(5));
        dot.setLayoutParams(dlp);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(done ? c(R.attr.accent) : c(R.attr.cellPlain));
        dot.setBackground(bg);

        TextView label = new TextView(this);
        label.setText(done ? R.string.hist_legend_done : R.string.hist_legend_todo);
        label.setTextSize(10);
        label.setTextColor(c(R.attr.textFaint));

        row.addView(dot);
        row.addView(label);
        return row;
    }

    // ---------------- 年份快速跳转 ----------------

    private void jumpYear(int delta) {
        YearMonth target = ym.plusYears(delta);
        YearMonth now = YearMonth.now();
        if (target.isAfter(now)) target = now;
        if (target.equals(ym)) {
            Toast.makeText(this, R.string.hist_newest_month, Toast.LENGTH_SHORT).show();
            return;
        }
        ym = target;
        build();
        Toast.makeText(this, ym.format(my), Toast.LENGTH_SHORT).show();
    }

    /** 年月选择器：年份可无限向前翻，「有记录的月份」标绿，点一下就跳过去。 */
    private void showYearMonthPicker() {
        final YearMonth now = YearMonth.now();
        final int[] year = {ym.getYear()};

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(16), px(6), px(16), px(2));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        final TextView tvPrevY = new TextView(this);
        tvPrevY.setText("‹");
        tvPrevY.setTextSize(22);
        tvPrevY.setTextColor(c(R.attr.accentDeep));
        tvPrevY.setGravity(Gravity.CENTER);
        tvPrevY.setLayoutParams(new LinearLayout.LayoutParams(px(52), px(46)));
        tvPrevY.setBackgroundResource(R.drawable.bg_seg_off);

        final TextView tvYear = new TextView(this);
        tvYear.setGravity(Gravity.CENTER);
        tvYear.setTextSize(18);
        tvYear.setTypeface(Typeface.DEFAULT_BOLD);
        tvYear.setTextColor(c(R.attr.textMain));
        tvYear.setLayoutParams(new LinearLayout.LayoutParams(0, px(46), 1f));

        final TextView tvNextY = new TextView(this);
        tvNextY.setText("›");
        tvNextY.setTextSize(22);
        tvNextY.setTextColor(c(R.attr.accentDeep));
        tvNextY.setGravity(Gravity.CENTER);
        tvNextY.setLayoutParams(new LinearLayout.LayoutParams(px(52), px(46)));
        tvNextY.setBackgroundResource(R.drawable.bg_seg_off);

        head.addView(tvPrevY);
        head.addView(tvYear);
        head.addView(tvNextY);

        final GridLayout gridM = new GridLayout(this);
        gridM.setColumnCount(3);
        gridM.setRowCount(4);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.topMargin = px(6);
        gridM.setLayoutParams(glp);

        root.addView(head);
        root.addView(gridM);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.hist_picker_title)
                .setView(root)
                .setNegativeButton(R.string.hist_picker_close, null)
                .create();

        Runnable render = new Runnable() {
            @Override
            public void run() {
                tvYear.setText(LocalDate.of(year[0], 1, 1).format(yearFmt));
                boolean canNext = year[0] < now.getYear();
                tvNextY.setAlpha(canNext ? 1f : 0.25f);
                gridM.removeAllViews();
                for (int m = 1; m <= 12; m++) {
                    gridM.addView(monthCell(year[0], m, dialog));
                }
            }
        };

        tvPrevY.setOnClickListener(v -> {
            year[0]--;
            render.run();
        });
        tvNextY.setOnClickListener(v -> {
            if (year[0] < now.getYear()) {
                year[0]++;
                render.run();
            }
        });

        render.run();
        dialog.show();
    }

    private View monthCell(final int y, final int m, final AlertDialog dialog) {
        YearMonth target = YearMonth.of(y, m);
        final TextView tv = new TextView(this);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = px(46);
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(px(4), px(4), px(4), px(4));
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(14);
        tv.setText(LocalDate.of(y, m, 1).format(monthAbbr));

        boolean future = target.isAfter(YearMonth.now());
        boolean selected = target.equals(ym);
        boolean hasRecord = db.countBetween(habitId, target.atDay(1), target.atEndOfMonth()) > 0;

        if (selected) {
            tv.setBackgroundResource(R.drawable.bg_seg_on);
            tv.setTextColor(c(R.attr.onAccent));
            tv.setTypeface(Typeface.DEFAULT_BOLD);
        } else if (future) {
            tv.setTextColor(c(R.attr.textDisabled));
            tv.setAlpha(0.7f);
        } else if (hasRecord) {
            tv.setBackgroundResource(R.drawable.bg_seg_off);
            tv.setTextColor(c(R.attr.accentDeep));
            tv.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            tv.setBackgroundResource(R.drawable.bg_seg_off);
            tv.setTextColor(c(R.attr.textMain));
        }

        tv.setOnClickListener(v -> {
            if (future) {
                Toast.makeText(this, R.string.hist_future_month, Toast.LENGTH_SHORT).show();
                return;
            }
            ym = target;
            dialog.dismiss();
            if (viewMode == MODE_YEAR) setMode(MODE_MONTH);
            else build();
        });
        return tv;
    }

    // ---------------- 逐日列表 ----------------

    private void buildList() {
        listBox.removeAllViews();
        listToday = LocalDate.now();
        LocalDate earliest = db.firstDay(habitId);
        LocalDate created = habit.created;
        LocalDate start = earliest == null ? created : (earliest.isBefore(created) ? earliest : created);
        listTruncated = false;
        LocalDate limit = listToday.minusDays(LIST_LIMIT - 1L);
        if (start.isBefore(limit)) {
            start = limit;
            listTruncated = true;
        }
        listStart = start;
        listTotal = (int) (java.time.temporal.ChronoUnit.DAYS.between(start, listToday) + 1);

        tvPageTip.setText(R.string.hist_tip_list);

        if (listRowsWanted <= 0) listRowsWanted = LIST_PAGE;
        if (listRowsWanted > listTotal) listRowsWanted = listTotal;

        addListNote(getString(R.string.hist_list_note, listTotal, start.format(md)));

        listLastYm = null;
        listCursor = listToday;
        listLoading = false;
        renderListRows(listRowsWanted);
    }

    /** 从 listCursor 往前连续铺 count 行（不足就铺到最早一天为止）。 */
    private void renderListRows(int count) {
        int n = 0;
        while (n < count && listCursor != null && !listCursor.isBefore(listStart)) {
            LocalDate d = listCursor;
            YearMonth cur = YearMonth.from(d);
            if (!cur.equals(listLastYm)) {
                addMonthHeader(cur.format(my));
                listLastYm = cur;
            }
            listBox.addView(dayRow(d, listToday));
            listCursor = listCursor.minusDays(1);
            n++;
        }
        if (listCursor == null || listCursor.isBefore(listStart)) addListEnd();
    }

    /** 滑到底部时追加下一批。 */
    private void loadMoreListRows() {
        if (listLoading || listCursor == null || listCursor.isBefore(listStart)) return;
        listLoading = true;
        listRowsWanted = Math.min(listTotal, listRowsWanted + LIST_PAGE);
        renderListRows(LIST_PAGE);
        listLoading = false;
    }

    private void addListEnd() {
        addListNote(getString(listTruncated
                ? R.string.hist_list_end_more
                : R.string.hist_list_end));
    }

    private void applyPill(TextView tv, boolean done) {
        tv.setText(done ? R.string.hist_pill_done : R.string.hist_pill_todo);
        if (done) {
            tv.setTextColor(c(R.attr.onAccent));
            tv.setBackgroundResource(R.drawable.bg_pill_done);
        } else {
            tv.setTextColor(c(R.attr.textFaint));
            tv.setBackgroundResource(R.drawable.bg_pill_plain);
        }
    }

    private void addListNote(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTextColor(c(R.attr.textFaint));
        tv.setPadding(px(2), px(10), px(2), px(6));
        listBox.addView(tv);
    }

    private void addMonthHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTextColor(c(R.attr.textSub));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(px(2), px(14), px(2), px(4));
        listBox.addView(tv);
    }

    private View dayRow(final LocalDate day, LocalDate today) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(46)));
        row.setPadding(px(4), 0, px(4), 0);

        TextView tvDate = new TextView(this);
        tvDate.setText(day.format(md) + "  " + day.format(week)
                + (day.equals(today) ? getString(R.string.hist_row_today) : ""));
        tvDate.setTextSize(14);
        tvDate.setTextColor(c(R.attr.textMain));
        tvDate.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvDate);

        TextView tvState = new TextView(this);
        tvState.setTextSize(13);
        tvState.setGravity(Gravity.CENTER);
        tvState.setPadding(px(12), px(4), px(12), px(4));
        applyPill(tvState, db.isDone(habitId, day));
        row.addView(tvState);

        row.setOnClickListener(v -> {
            boolean nowDone = db.toggle(habitId, day);
            applyPill(tvState, nowDone);
            updateSummary();
            Toast.makeText(this, nowDone
                            ? getString(R.string.hist_day_checked, day.format(md))
                            : getString(R.string.hist_day_undone, day.format(md)),
                    Toast.LENGTH_SHORT).show();
        });
        return row;
    }
}
