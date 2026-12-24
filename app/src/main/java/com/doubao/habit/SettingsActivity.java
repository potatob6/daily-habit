package com.doubao.habit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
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

/** 设置：外观模式 + 语言 + 浅色主题的强调色/背景 + 数据备份。 */
public class SettingsActivity extends Activity {

    private static final int REQ_EXPORT = 101;
    private static final int REQ_IMPORT = 102;

    private int appliedTheme;
    private String appliedLang;
    private Db db;
    private String pendingExportText;
    private TextView tvAccentName, tvBgName;
    private LinearLayout bgSwatchBox;
    private TextView checkSystem, checkLight, checkDark;
    private TextView checkLangSystem, checkLangZh, checkLangEn;
    private LinearLayout swatchBox;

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
        setContentView(R.layout.activity_settings);

        db = Db.get(this);
        tvAccentName = findViewById(R.id.tvAccentName);
        tvBgName = findViewById(R.id.tvBgName);
        bgSwatchBox = findViewById(R.id.bgSwatchBox);
        checkSystem = findViewById(R.id.checkSystem);
        checkLight = findViewById(R.id.checkLight);
        checkDark = findViewById(R.id.checkDark);
        checkLangSystem = findViewById(R.id.checkLangSystem);
        checkLangZh = findViewById(R.id.checkLangZh);
        checkLangEn = findViewById(R.id.checkLangEn);
        swatchBox = findViewById(R.id.swatchBox);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.rowSystem).setOnClickListener(v -> pickMode(Ui.MODE_SYSTEM));
        findViewById(R.id.rowLight).setOnClickListener(v -> pickMode(Ui.MODE_LIGHT));
        findViewById(R.id.rowDark).setOnClickListener(v -> pickMode(Ui.MODE_DARK));

        findViewById(R.id.rowLangSystem).setOnClickListener(v -> pickLang(Ui.LANG_SYSTEM));
        findViewById(R.id.rowLangZh).setOnClickListener(v -> pickLang(Ui.LANG_ZH));
        findViewById(R.id.rowLangEn).setOnClickListener(v -> pickLang(Ui.LANG_EN));

        findViewById(R.id.rowExport).setOnClickListener(v -> startExport());
        findViewById(R.id.rowImport).setOnClickListener(v -> startImport());

        renderMode();
        renderLang();
        renderSwatches();
        renderBgSwatches();
        ((TextView) findViewById(R.id.tvFooter)).setText(
                getString(R.string.set_footer, getString(R.string.app_version)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!appliedLang.equals(Ui.lang(this)) || Ui.themeRes(this) != appliedTheme) {
            recreate();
        }
    }

    private void pickMode(int mode) {
        if (Ui.mode(this) == mode) return;
        Ui.setMode(this, mode);
        recreate(); // 立刻按新外观重画
    }

    private void pickLang(String lang) {
        if (Ui.lang(this).equals(lang)) return;
        Ui.setLang(this, lang);
        recreate(); // 立刻按新语言重画（上一级页面在 onResume 里也会跟着重建）
    }

    private void renderMode() {
        int mode = Ui.mode(this);
        checkSystem.setVisibility(mode == Ui.MODE_SYSTEM ? View.VISIBLE : View.GONE);
        checkLight.setVisibility(mode == Ui.MODE_LIGHT ? View.VISIBLE : View.GONE);
        checkDark.setVisibility(mode == Ui.MODE_DARK ? View.VISIBLE : View.GONE);
    }

    private void renderLang() {
        String lang = Ui.lang(this);
        checkLangSystem.setVisibility(Ui.LANG_SYSTEM.equals(lang) ? View.VISIBLE : View.GONE);
        checkLangZh.setVisibility(Ui.LANG_ZH.equals(lang) ? View.VISIBLE : View.GONE);
        checkLangEn.setVisibility(Ui.LANG_EN.equals(lang) ? View.VISIBLE : View.GONE);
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
            dot.setText(i == selected ? getString(R.string.check_mark) : "");

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(Ui.ACCENTS[i]);
            bg.setStroke(px(i == selected ? 3 : 1),
                    i == selected ? Ui.col(this, R.attr.textMain) : Ui.col(this, R.attr.cardStroke));
            dot.setBackground(bg);
            dot.setContentDescription(Ui.accentName(this, i));

            dot.setOnClickListener(v -> {
                if (Ui.accentIndex(this) == idx) return;
                Ui.setAccentIndex(this, idx);
                if (Ui.isDark(this)) {
                    Toast.makeText(this, getString(R.string.set_accent_saved, Ui.accentName(this, idx)),
                            Toast.LENGTH_SHORT).show();
                }
                recreate();
            });
            swatchBox.addView(dot);
        }
        tvAccentName.setText(Ui.accentName(this, selected));
    }

    // ---------------- 数据备份 ----------------

    private void startExport() {
        pendingExportText = Backup.build(db, this);
        if (db.habits().isEmpty()) {
            Toast.makeText(this, R.string.set_export_empty, Toast.LENGTH_SHORT).show();
        }
        String name = getString(R.string.backup_file_prefix)
                + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + ".txt";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.set_no_picker, e.getMessage()), Toast.LENGTH_LONG).show();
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
            Toast.makeText(this, getString(R.string.set_no_picker, e.getMessage()), Toast.LENGTH_LONG).show();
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
                Toast.makeText(this, R.string.set_read_failed, Toast.LENGTH_LONG).show();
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
            if (os == null) throw new IllegalStateException("no output stream");
            os.write(text.getBytes("UTF-8"));
            os.flush();
            Toast.makeText(this, R.string.set_export_ok, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.set_export_fail, e.getMessage()), Toast.LENGTH_LONG).show();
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
                .setTitle(R.string.set_import_title)
                .setMessage(R.string.set_import_msg)
                .setPositiveButton(R.string.set_import_merge, (d, w) -> runImport(text, false))
                .setNegativeButton(R.string.set_import_replace, (d, w) -> {
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.set_confirm_replace_title)
                            .setMessage(R.string.set_confirm_replace_msg)
                            .setPositiveButton(R.string.set_confirm_replace_ok, (d2, w2) -> runImport(text, true))
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                })
                .setNeutralButton(R.string.cancel, null)
                .show();
    }

    private void runImport(String text, boolean replace) {
        Backup.Result r = Backup.importText(this, db, text, replace);
        if (!r.ok()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.set_import_failed)
                    .setMessage(r.errorRes != 0 ? getString(r.errorRes) : "")
                    .setPositiveButton(R.string.got_it, null)
                    .show();
            return;
        }
        StringBuilder msg = new StringBuilder();
        msg.append(getString(replace ? R.string.set_import_replaced : R.string.set_import_merged));
        msg.append(getString(R.string.set_import_added_habits, r.habitsAdded));
        msg.append(getString(R.string.set_import_added_checks, r.checksAdded));
        if (r.skipped > 0) msg.append(getString(R.string.set_import_skipped, r.skipped));
        msg.append(getString(R.string.set_import_file_total, r.habitsInFile, r.checksInFile));
        new AlertDialog.Builder(this)
                .setTitle(R.string.set_import_done)
                .setMessage(msg.toString())
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void renderBgSwatches() {
        bgSwatchBox.removeAllViews();
        final int selected = Ui.bgIndex(this);
        for (int i = 0; i < Ui.BG_TOP.length; i++) {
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
            box.setText(i == selected ? getString(R.string.check_mark) : "");
            box.setContentDescription(Ui.bgName(this, i));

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
                    Toast.makeText(this, R.string.set_bg_saved, Toast.LENGTH_SHORT).show();
                }
                recreate();
            });
            wrap.addView(box);
            bgSwatchBox.addView(wrap);
        }
        tvBgName.setText(Ui.bgName(this, selected));
    }
}
