package com.doubao.habit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.widget.EditText;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;

/** 单个习惯的详情：大按钮打卡 + 连续/累计 + 进入全部记录。 */
public class HabitDetailActivity extends Activity {

    public static final String EXTRA_ID = "habit_id";

    private Db db;
    private int appliedTheme;
    private String appliedLang;
    private long habitId;
    private Db.Habit habit;
    private TextView tvGoal, tvDate, tvBtnTitle, tvBtnSub, tvStreakNum, tvTotalNum, tvStatusLine;
    private FrameLayout btnCircle;
    private ConfettiView confetti;
    private View content;
    private SwipeUpLayout swipeRoot;
    private RippleView ripple;
    private int maxDrag;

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
        setContentView(R.layout.activity_habit_detail);
        db = Db.get(this);
        habitId = getIntent().getLongExtra(EXTRA_ID, -1);
        habit = db.habit(habitId);
        if (habit == null) {
            Toast.makeText(this, R.string.detail_missing, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvGoal = findViewById(R.id.tvGoal);
        tvDate = findViewById(R.id.tvDate);
        tvBtnTitle = findViewById(R.id.tvBtnTitle);
        tvBtnSub = findViewById(R.id.tvBtnSub);
        tvStreakNum = findViewById(R.id.tvStreakNum);
        tvTotalNum = findViewById(R.id.tvTotalNum);
        tvStatusLine = findViewById(R.id.tvStatusLine);
        btnCircle = findViewById(R.id.btnCircle);
        confetti = findViewById(R.id.confetti);
        content = findViewById(R.id.content);
        ripple = findViewById(R.id.ripple);
        swipeRoot = findViewById(R.id.swipeRoot);
        maxDrag = Math.round(getResources().getDisplayMetrics().heightPixels * 0.32f);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        swipeRoot.setListener(new SwipeUpLayout.Listener() {
            @Override
            public void onDrag(float dyTotal) {
                float d = Math.min(0f, dyTotal);          // 只允许向上
                if (d < -maxDrag) d = -maxDrag + (d + maxDrag) * 0.35f;  // 越界后阻尼
                content.setTranslationY(d);
                content.setAlpha(1f + d / (float) maxDrag * 0.5f);
            }

            @Override
            public void onReleased(float dyTotal, float velocityY) {
                boolean go = dyTotal < -maxDrag * 0.3f || velocityY < -900f;
                if (go) openRecords(velocityY);
                else content.animate().translationY(0f).alpha(1f)
                        .setDuration(Ui.springDur(velocityY, Math.abs(dyTotal))).start();
            }
        });
        btnCircle.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> alignRipple());
        btnCircle.post(this::alignRipple);
        btnCircle.setOnClickListener(v -> onCircleClick());
        tvGoal.setOnClickListener(v -> showRenameDialog());
        refresh();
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
        if (habit != null) refresh();
    }

    private void refresh() {
        habit = db.habit(habitId);
        if (habit == null) { finish(); return; }

        LocalDate today = LocalDate.now();
        boolean done = db.isDone(habitId, today);

        tvGoal.setText(habit.name);
        tvDate.setText(today.format(Ui.fmt(this, R.string.pattern_md_week)));

        if (done) {
            btnCircle.setBackgroundResource(R.drawable.bg_circle_done);
            tvBtnTitle.setText(R.string.detail_btn_title);
            tvBtnSub.setText(R.string.detail_btn_sub_done);
            tvBtnTitle.setTextColor(Ui.col(this, R.attr.accentDeep));
            tvBtnSub.setTextColor(Ui.col(this, R.attr.textSub));
            tvBtnSub.setAlpha(1f);
            tvStatusLine.setText(R.string.detail_status_done);
        } else {
            btnCircle.setBackgroundResource(R.drawable.bg_circle_todo);
            tvBtnTitle.setText(R.string.detail_btn_title);
            tvBtnSub.setText(R.string.detail_btn_sub_todo);
            tvBtnTitle.setTextColor(Ui.col(this, R.attr.onAccent));
            tvBtnSub.setTextColor(Ui.col(this, R.attr.onAccent));
            tvBtnSub.setAlpha(0.85f);
            tvStatusLine.setText(R.string.detail_status_todo);
        }
        tvStreakNum.setText(String.valueOf(db.streak(habitId)));
        tvTotalNum.setText(String.valueOf(db.total(habitId)));
    }

    private void onCircleClick() {
        boolean nowDone = db.toggle(habitId, LocalDate.now());
        refresh();
        if (nowDone) {
            celebrate();
            int s = db.streak(habitId);
            Toast.makeText(this, s > 1
                    ? getString(R.string.detail_toast_streak, s)
                    : getString(R.string.detail_toast_first), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.detail_toast_undo, Toast.LENGTH_SHORT).show();
        }
    }

    /** 涟漪铺满整屏，圆心要手动对到按钮圆心上，起始半径取按钮半径。 */
    private void alignRipple() {
        if (ripple == null || btnCircle == null) return;
        if (ripple.getWidth() == 0 || btnCircle.getWidth() == 0) return;
        int[] a = new int[2];
        int[] b = new int[2];
        btnCircle.getLocationInWindow(a);
        ripple.getLocationInWindow(b);
        ripple.setCenter(a[0] - b[0] + btnCircle.getWidth() / 2f,
                a[1] - b[1] + btnCircle.getHeight() / 2f);
        ripple.setStartRadius(btnCircle.getWidth() / 2f);
    }

    /** 上滑到位后进入「全部记录」，页面从下往上滑入。 */
    private void openRecords(float velocityY) {
        Intent i = new Intent(this, HistoryActivity.class);
        i.putExtra(HistoryActivity.EXTRA_ID, habitId);
        startActivity(i);
        // 页面从屏幕底部滑到顶的距离就是一个屏高，用松手速度算出时长，速度即等于手速
        int h = getResources().getDisplayMetrics().heightPixels;
        overridePendingTransition(Ui.speedAnim(this, "up_in_", velocityY, h), R.anim.stay);
    }

    /** 打卡成功的庆祝：彩旗从大按钮中心炸开 + 轻微震动反馈。 */
    private void celebrate() {
        btnCircle.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        btnCircle.post(() -> {
            if (confetti == null || confetti.getWidth() == 0) return;
            int[] b = new int[2];
            int[] o = new int[2];
            btnCircle.getLocationInWindow(b);
            confetti.getLocationInWindow(o);
            float cx = b[0] - o[0] + btnCircle.getWidth() / 2f;
            float cy = b[1] - o[1] + btnCircle.getHeight() / 2f;
            confetti.burst(cx, cy, festiveColors());
        });
    }

    int[] festiveColors() {
        return new int[]{
                Ui.col(this, R.attr.accent),
                Ui.col(this, R.attr.accentDeep),
                0xFFFFC94A, 0xFFFF7BAC, 0xFF4FC3F7, 0xFFB388FF
        };
    }

    private void showRenameDialog() {
        final EditText input = new EditText(this);
        input.setText(habit.name);
        input.setSelection(input.getText().length());
        int pad = px(20);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(pad, px(8), pad, 0);
        box.addView(input, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle(R.string.detail_rename_title)
                .setView(box)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    db.renameHabit(habitId, name);
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
