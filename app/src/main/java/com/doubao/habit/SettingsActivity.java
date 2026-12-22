package com.doubao.habit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 设置：外观模式（跟随系统 / 常驻浅色 / 常驻深色）+ 浅色模式的主题色。 */
public class SettingsActivity extends Activity {

    private static final int REQ_EXPORT = 101;
    private static final int REQ_IMPORT = 102;

    private int appliedTheme;
    private Db db;
    private String pendingExportText;
    private TextView tvAccentName, tvBgName;
    private LinearLayout bgSwatchBox;
    private TextView checkSystem, checkLight, checkDark;
    private LinearLayout swatchBox;

    private int px(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Ui.apply(this);
        super.onCreate(savedInstanceState);
        appliedTheme = Ui.themeRes(this);
        setContentView(R.layout.activity_settings);

        db = Db.get(this);
        tvAccentName = findViewById(R.id.tvAccentName);
        tvBgName = findViewById(R.id.tvBgName);
        bgSwatchBox = findViewById(R.id.bgSwatchBox);
        checkSystem = findViewById(R.id.checkSystem);
        checkLight = findViewById(R.id.checkLight);
        checkDark = findViewById(R.id.checkDark);
        swatchBox = findViewById(R.id.swatchBox);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.rowSystem).setOnClickListener(v -> pickMode(Ui.MODE_SYSTEM));
        findViewById(R.id.rowLight).setOnClickListener(v -> pickMode(Ui.MODE_LIGHT));
        findViewById(R.id.rowDark).setOnClickListener(v -> pickMode(Ui.MODE_DARK));

        findViewById(R.id.rowExport).setOnClickListener(v -> startExport());
        findViewById(R.id.rowImport).setOnClickListener(v -> startImport());

        renderMode();
        renderSwatches();
        renderBgSwatches();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Ui.themeRes(this) != appliedTheme) {
            recreate();
        }
    }

    private void pickMode(int mode) {
        if (Ui.mode(this) == mode) return;
        Ui.setMode(this, mode);
        recreate(); // 立刻按新外观重画
    }

    private void renderMode() {
        int mode = Ui.mode(this);
        checkSystem.setVisibility(mode == Ui.MODE_SYSTEM ? View.VISIBLE : View.GONE);
        checkLight.setVisibility(mode == Ui.MODE_LIGHT ? View.VISIBLE : View.GONE);
        checkDark.setVisibility(mode == Ui.MODE_DARK ? View.VISIBLE : View.GONE);
    }

    private void renderSwatches() {
        swatchBox.removeAllViews();
        final int selected = Ui.accentIndex(this);
        for (int i = 0; i < Ui.ACCENTS.length; i++) {
            final int idx = i;
            TextView dot = new TextView(this);
            int size = px(40);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(px(6), 0, px(6), 0);
            dot.setLayoutParams(lp);
            dot.setGravity(Gravity.CENTER);
            dot.setTextSize(15);
            dot.setTypeface(Typeface.DEFAULT_BOLD);
            dot.setTextColor(0xFFFFFFFF);
            dot.setText(i == selected ? "✓" : "");

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(Ui.ACCENTS[i]);
            bg.setStroke(px(i == selected ? 3 : 1),
                    i == selected ? Ui.col(this, R.attr.textMain) : Ui.col(this, R.attr.cardStroke));
            dot.setBackground(bg);
            dot.setContentDescription(Ui.ACCENT_NAMES[i]);

            dot.setOnClickListener(v -> {
                if (Ui.accentIndex(this) == idx) return;
                Ui.setAccentIndex(this, idx);
                if (Ui.isDark(this)) {
                    Toast.makeText(this, "已保存，「" + Ui.ACCENT_NAMES[idx] + "」在浅色模式下生效",
                            Toast.LENGTH_SHORT).show();
                }
                recreate();
            });
            swatchBox.addView(dot);
        }
        tvAccentName.setText(Ui.ACCENT_NAMES[selected]);
    }

    // ---------------- 数据备份 ----------------

    private void startExport() {
        pendingExportText = Backup.build(db);
        if (db.habits().isEmpty()) {
            Toast.makeText(this, "现在还没有任何数据，导出的是空备份", Toast.LENGTH_SHORT).show();
        }
        String name = "每日坚持-备份-"
                + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + ".txt";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            Toast.makeText(this, "没有可用的文件选择器：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void startImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/plain", "text/*", "application/octet-stream"});
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            Toast.makeText(this, "没有可用的文件选择器：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            writeText(uri, pendingExportText);
        } else if (requestCode == REQ_IMPORT) {
            String text = readText(uri);
            if (text == null) {
                Toast.makeText(this, "读取文件失败", Toast.LENGTH_LONG).show();
                return;
            }
            askImportMode(text);
        }
    }

    private void writeText(Uri uri, String text) {
        OutputStream os = null;
        try {
            try {
                os = getContentResolver().openOutputStream(uri, "wt");
            } catch (Exception ignored) {
                // 个别文件提供方不支持 "wt"（截断写），退回普通写模式
            }
            if (os == null) os = getContentResolver().openOutputStream(uri, "w");
            if (os == null) throw new IllegalStateException("无法打开输出流");
            os.write(text.getBytes("UTF-8"));
            os.flush();
            Toast.makeText(this, "导出成功，已保存到你选择的位置", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "导出失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            if (os != null) try { os.close(); } catch (Exception ignored) { }
        }
    }

    private String readText(Uri uri) {
        InputStream is = null;
        try {
            is = getContentResolver().openInputStream(uri);
            if (is == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = is.read(buf)) > 0) {
                total += n;
                if (total > 8 * 1024 * 1024) return null; // 超过 8MB 不是备份文件
                bos.write(buf, 0, n);
            }
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            if (is != null) try { is.close(); } catch (Exception ignored) { }
        }
    }

    private void askImportMode(final String text) {
        new AlertDialog.Builder(this)
                .setTitle("怎么导入？")
                .setMessage("合并：保留现有数据，同名习惯的记录合到一起\n覆盖：先清空现在所有习惯和记录，再写入备份内容")
                .setPositiveButton("合并", (d, w) -> runImport(text, false))
                .setNegativeButton("覆盖", (d, w) -> {
                    new AlertDialog.Builder(this)
                            .setTitle("确定覆盖？")
                            .setMessage("现有全部习惯和打卡记录都会被删除，无法恢复。")
                            .setPositiveButton("确认覆盖", (d2, w2) -> runImport(text, true))
                            .setNegativeButton("取消", null)
                            .show();
                })
                .setNeutralButton("取消", null)
                .show();
    }

    private void runImport(String text, boolean replace) {
        Backup.Result r = Backup.importText(db, text, replace);
        if (!r.ok()) {
            new AlertDialog.Builder(this)
                    .setTitle("导入失败")
                    .setMessage(r.error)
                    .setPositiveButton("知道了", null)
                    .show();
            return;
        }
        StringBuilder msg = new StringBuilder();
        msg.append(replace ? "已覆盖导入：" : "已合并导入：");
        msg.append("\n· 新增习惯 ").append(r.habitsAdded).append(" 个");
        msg.append("\n· 新增打卡记录 ").append(r.checksAdded).append(" 条");
        if (r.skipped > 0) msg.append("\n· 跳过无法识别的行 ").append(r.skipped).append(" 行");
        msg.append("\n\n备份里共 ").append(r.habitsInFile).append(" 个习惯、")
                .append(r.checksInFile).append(" 条记录。");
        new AlertDialog.Builder(this)
                .setTitle("导入完成")
                .setMessage(msg.toString())
                .setPositiveButton("好的", null)
                .show();
    }

    private void renderBgSwatches() {
        bgSwatchBox.removeAllViews();
        final int selected = Ui.bgIndex(this);
        for (int i = 0; i < Ui.BG_NAMES.length; i++) {
            final int idx = i;
            LinearLayout wrap = new LinearLayout(this);
            wrap.setGravity(Gravity.CENTER);
            int size = px(42);
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(size, size);
            wlp.setMargins(px(5), 0, px(5), 0);
            wrap.setLayoutParams(wlp);

            TextView box = new TextView(this);
            box.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
            box.setGravity(Gravity.CENTER);
            box.setTextSize(16);
            box.setTypeface(Typeface.DEFAULT_BOLD);
            box.setTextColor(0xFF123A2C);
            box.setText(i == selected ? "✓" : "");
            box.setContentDescription(Ui.BG_NAMES[i]);

            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Ui.BG_TOP[i], Ui.BG_BOTTOM[i]});
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(px(12));
            bg.setStroke(px(i == selected ? 3 : 1),
                    i == selected ? 0xFF123A2C : Ui.col(this, R.attr.cardStroke));
            box.setBackground(bg);

            box.setOnClickListener(v -> {
                if (Ui.bgIndex(this) == idx) return;
                Ui.setBgIndex(this, idx);
                if (Ui.isDark(this)) {
                    Toast.makeText(this, "已保存，背景在浅色模式下生效", Toast.LENGTH_SHORT).show();
                }
                recreate();
            });
            wrap.addView(box);
            bgSwatchBox.addView(wrap);
        }
        tvBgName.setText(Ui.BG_NAMES[selected]);
    }
}
