package com.doubao.habit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.List;

/** 首页：所有习惯的清单，每条可以一键打卡今天。 */
public class MainActivity extends Activity {

    private Db db;
    private int appliedTheme;
    private LinearLayout listBox;
    private TextView tvEmpty, tvHeader;
    private ConfettiView confetti;
    private int px(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Ui.apply(this);
        super.onCreate(savedInstanceState);
        appliedTheme = Ui.themeRes(this);
        setContentView(R.layout.activity_main);
        db = Db.get(this);
        db.importLegacyIfNeeded(getSharedPreferences("habit_data", MODE_PRIVATE));

        confetti = findViewById(R.id.confetti);
        listBox = findViewById(R.id.listBox);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvHeader = findViewById(R.id.tvHeader);

        findViewById(R.id.btnAdd).setOnClickListener(v -> showAddDialog());
        findViewById(R.id.btnSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Ui.themeRes(this) != appliedTheme) {
            recreate();
            return;
        }
        if (db != null) refresh();
    }

    private void refresh() {
        listBox.removeAllViews();
        List<Db.Habit> habits = db.habits();
        int todayDone = 0;
        for (Db.Habit h : habits) {
            if (db.isDone(h.id, LocalDate.now())) todayDone++;
            listBox.addView(buildCard(h));
        }
        tvHeader.setText(habits.isEmpty() ? "还没有习惯"
                : "共 " + habits.size() + " 个习惯 · 今天完成 " + todayDone + " 个");
        tvEmpty.setVisibility(habits.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private View buildCard(final Db.Habit h) {
        View card = getLayoutInflater().inflate(R.layout.item_habit, listBox, false);
        TextView tvName = card.findViewById(R.id.tvHabitName);
        TextView tvMeta = card.findViewById(R.id.tvHabitMeta);
        final TextView btnCheck = card.findViewById(R.id.btnCheck);

        boolean done = db.isDone(h.id, LocalDate.now());
        tvName.setText(h.name);
        tvMeta.setText("连续 " + db.streak(h.id) + " 天 · 累计 " + db.total(h.id) + " 天");

        if (done) {
            btnCheck.setBackgroundResource(R.drawable.bg_day_done);
            btnCheck.setText("✓");
            btnCheck.setTextColor(Ui.col(this, R.attr.onAccent));
        } else {
            btnCheck.setBackgroundResource(R.drawable.bg_check_todo);
            btnCheck.setText("");
        }

        btnCheck.setOnClickListener(v -> {
            final int[] pos = new int[2];
            v.getLocationInWindow(pos);
            final int cx = pos[0] + v.getWidth() / 2;
            final int cy = pos[1] + v.getHeight() / 2;
            boolean nowDone = db.toggle(h.id, LocalDate.now());
            refresh();
            if (nowDone) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                celebrateAt(cx, cy);
                int s = db.streak(h.id);
                Toast.makeText(this, h.name + "：打卡成功" + (s > 1 ? "，连续 " + s + " 天 🔥" : ""),
                        Toast.LENGTH_SHORT).show();
            }
        });

        card.setOnClickListener(v -> {
            Intent i = new Intent(this, HabitDetailActivity.class);
            i.putExtra(HabitDetailActivity.EXTRA_ID, h.id);
            startActivity(i);
        });

        card.setOnLongClickListener(v -> {
            String[] items = {"重命名", "查看全部记录", "删除这个习惯"};
            new AlertDialog.Builder(this)
                    .setTitle(h.name)
                    .setItems(items, (d, which) -> {
                        if (which == 0) showRenameDialog(h);
                        else if (which == 1) {
                            Intent i = new Intent(this, HistoryActivity.class);
                            i.putExtra(HistoryActivity.EXTRA_ID, h.id);
                            startActivity(i);
                        } else confirmDelete(h);
                    })
                    .show();
            return true;
        });
        return card;
    }

    private void celebrateAt(final int windowX, final int windowY) {
        confetti.post(() -> {
            if (confetti.getWidth() == 0) return;
            int[] o = new int[2];
            confetti.getLocationInWindow(o);
            confetti.burst(windowX - o[0], windowY - o[1], new int[]{
                    Ui.col(this, R.attr.accent),
                    Ui.col(this, R.attr.accentDeep),
                    0xFFFFC94A, 0xFFFF7BAC, 0xFF4FC3F7, 0xFFB388FF
            });
        });
    }

    private void showAddDialog() {
        final EditText input = new EditText(this);
        input.setHint("例如：背 20 个单词");
        int pad = px(20);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(pad, px(8), pad, 0);
        box.addView(input, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("添加一个每日习惯")
                .setView(box)
                .setPositiveButton("添加", null)
                .setNegativeButton("取消", null)
                .create();
        dialog.show();
        // 自己接管点击，避免空名字也能提交
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, "给它起个名字吧", Toast.LENGTH_SHORT).show();
                return;
            }
            db.addHabit(name);
            dialog.dismiss();
            refresh();
        });
        input.requestFocus();
    }

    private void showRenameDialog(final Db.Habit h) {
        final EditText input = new EditText(this);
        input.setText(h.name);
        input.setSelection(input.getText().length());
        int pad = px(20);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(pad, px(8), pad, 0);
        box.addView(input, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("重命名")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    db.renameHabit(h.id, name);
                    refresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmDelete(final Db.Habit h) {
        new AlertDialog.Builder(this)
                .setTitle("删除「" + h.name + "」？")
                .setMessage("这个习惯的所有打卡记录也会一起删除，且无法恢复。")
                .setPositiveButton("删除", (d, w) -> {
                    db.deleteHabit(h.id);
                    refresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
