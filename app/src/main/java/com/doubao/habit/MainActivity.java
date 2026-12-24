package com.doubao.habit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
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
    private String appliedLang;
    private LinearLayout listBox;
    private TextView tvEmpty, tvHeader;
    private ConfettiView confetti;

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
        setContentView(R.layout.activity_main);
        db = Db.get(this);
        db.importLegacyIfNeeded(getSharedPreferences("habit_data", MODE_PRIVATE),
                getString(R.string.default_habit_name));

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
        if (!appliedLang.equals(Ui.lang(this))) {
            recreate();
            return;
        }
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
        tvHeader.setText(habits.isEmpty()
                ? getString(R.string.main_header_empty)
                : getString(R.string.main_header, habits.size(), todayDone));
        tvEmpty.setVisibility(habits.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private View buildCard(final Db.Habit h) {
        View card = getLayoutInflater().inflate(R.layout.item_habit, listBox, false);
        TextView tvName = card.findViewById(R.id.tvHabitName);
        TextView tvMeta = card.findViewById(R.id.tvHabitMeta);
        final TextView btnCheck = card.findViewById(R.id.btnCheck);

        boolean done = db.isDone(h.id, LocalDate.now());
        tvName.setText(h.name);
        tvMeta.setText(getString(R.string.item_meta, db.streak(h.id), db.total(h.id)));

        if (done) {
            btnCheck.setBackgroundResource(R.drawable.bg_day_done);
            btnCheck.setText(getString(R.string.check_mark));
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
                Toast.makeText(this, s > 1
                                ? getString(R.string.main_checkin_toast_streak, h.name, s)
                                : getString(R.string.main_checkin_toast, h.name),
                        Toast.LENGTH_SHORT).show();
            }
        });

        card.setOnClickListener(v -> {
            Intent i = new Intent(this, HabitDetailActivity.class);
            i.putExtra(HabitDetailActivity.EXTRA_ID, h.id);
            startActivity(i);
        });

        card.setOnLongClickListener(v -> {
            String[] items = {
                    getString(R.string.main_menu_rename),
                    getString(R.string.main_menu_records),
                    getString(R.string.main_menu_delete)
            };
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
        input.setHint(R.string.main_add_hint);
        int pad = px(20);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(pad, px(8), pad, 0);
        box.addView(input, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.main_add_title)
                .setView(box)
                .setPositiveButton(R.string.add, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        // 自己接管点击，避免空名字也能提交
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, R.string.main_add_empty_name, Toast.LENGTH_SHORT).show();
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
                .setTitle(R.string.main_rename_title)
                .setView(box)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    db.renameHabit(h.id, name);
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmDelete(final Db.Habit h) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.main_delete_title, h.name))
                .setMessage(R.string.main_delete_msg)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.deleteHabit(h.id);
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
