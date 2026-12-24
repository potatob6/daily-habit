package com.doubao.habit;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.util.TypedValue;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** 主题与配色管理：两层配色（界面强调色 × 背景预设）+ 外观模式 + 语言。 */
public class Ui {

    private static final String PREF = "ui_prefs";

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    /** 语言：跟随系统 / 强制中文 / 强制英文。 */
    public static final String LANG_SYSTEM = "system";
    public static final String LANG_ZH = "zh";
    public static final String LANG_EN = "en";

    /** 第一层：界面强调色（按钮、勾选、日历绿点等）。 */
    public static final int[] ACCENTS = {
            0xFF22C55E, 0xFF3B82F6, 0xFF8B5CF6, 0xFFF97316, 0xFFEC4899, 0xFF14B8A6
    };
    /** 强调色名称的字符串资源（按语言本地化）。 */
    private static final int[] ACCENT_NAME_RES = {
            R.string.accent_0, R.string.accent_1, R.string.accent_2,
            R.string.accent_3, R.string.accent_4, R.string.accent_5
    };

    /** 第二层：背景预设（页面底色 + 卡片描边 + 空格子底色的成套搭配）。 */
    private static final int[] BG_NAME_RES = {
            R.string.bg_0, R.string.bg_1, R.string.bg_2,
            R.string.bg_3, R.string.bg_4, R.string.bg_5
    };
    public static final int[] BG_TOP = {
            0xFFE9F8F1, 0xFFFDEFF4, 0xFFE9F3FB, 0xFFFBF1E4, 0xFFF1EDFD, 0xFFF0F2F2
    };
    public static final int[] BG_BOTTOM = {
            0xFFFCFFFD, 0xFFFFFCFE, 0xFFFBFDFF, 0xFFFFFCF8, 0xFFFEFDFF, 0xFFFCFDFD
    };

    /** [背景][强调色] → 生成的浅色主题。 */
    private static final int[][] LIGHT = {
            {R.style.Theme_App_Light_B0_A0, R.style.Theme_App_Light_B0_A1, R.style.Theme_App_Light_B0_A2, R.style.Theme_App_Light_B0_A3, R.style.Theme_App_Light_B0_A4, R.style.Theme_App_Light_B0_A5},
            {R.style.Theme_App_Light_B1_A0, R.style.Theme_App_Light_B1_A1, R.style.Theme_App_Light_B1_A2, R.style.Theme_App_Light_B1_A3, R.style.Theme_App_Light_B1_A4, R.style.Theme_App_Light_B1_A5},
            {R.style.Theme_App_Light_B2_A0, R.style.Theme_App_Light_B2_A1, R.style.Theme_App_Light_B2_A2, R.style.Theme_App_Light_B2_A3, R.style.Theme_App_Light_B2_A4, R.style.Theme_App_Light_B2_A5},
            {R.style.Theme_App_Light_B3_A0, R.style.Theme_App_Light_B3_A1, R.style.Theme_App_Light_B3_A2, R.style.Theme_App_Light_B3_A3, R.style.Theme_App_Light_B3_A4, R.style.Theme_App_Light_B3_A5},
            {R.style.Theme_App_Light_B4_A0, R.style.Theme_App_Light_B4_A1, R.style.Theme_App_Light_B4_A2, R.style.Theme_App_Light_B4_A3, R.style.Theme_App_Light_B4_A4, R.style.Theme_App_Light_B4_A5},
            {R.style.Theme_App_Light_B5_A0, R.style.Theme_App_Light_B5_A1, R.style.Theme_App_Light_B5_A2, R.style.Theme_App_Light_B5_A3, R.style.Theme_App_Light_B5_A4, R.style.Theme_App_Light_B5_A5},
    };

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static int mode(Context c) {
        return sp(c).getInt("mode", MODE_SYSTEM);
    }

    public static void setMode(Context c, int m) {
        sp(c).edit().putInt("mode", m).apply();
    }

    public static int accentIndex(Context c) {
        int i = sp(c).getInt("accent", 0);
        return (i >= 0 && i < ACCENTS.length) ? i : 0;
    }

    public static void setAccentIndex(Context c, int i) {
        sp(c).edit().putInt("accent", i).apply();
    }

    public static int bgIndex(Context c) {
        int i = sp(c).getInt("bg", 0);
        return (i >= 0 && i < BG_TOP.length) ? i : 0;
    }

    public static void setBgIndex(Context c, int i) {
        sp(c).edit().putInt("bg", i).apply();
    }

    public static String accentName(Context c, int i) {
        return c.getString(ACCENT_NAME_RES[Math.max(0, Math.min(ACCENT_NAME_RES.length - 1, i))]);
    }

    public static String bgName(Context c, int i) {
        return c.getString(BG_NAME_RES[Math.max(0, Math.min(BG_NAME_RES.length - 1, i))]);
    }

    // ---------------- 语言 ----------------

    public static String lang(Context c) {
        String l = sp(c).getString("lang", LANG_SYSTEM);
        if (LANG_ZH.equals(l) || LANG_EN.equals(l)) return l;
        return LANG_SYSTEM;
    }

    public static void setLang(Context c, String lang) {
        sp(c).edit().putString("lang", lang).apply();
    }

    /** 当前界面实际使用的 Locale（跟随系统时取系统首选语言）。 */
    public static Locale locale(Context c) {
        String l = lang(c);
        if (LANG_ZH.equals(l)) return Locale.SIMPLIFIED_CHINESE;
        if (LANG_EN.equals(l)) return Locale.ENGLISH;
        Configuration conf = c.getResources().getConfiguration();
        return conf.getLocales().isEmpty() ? Locale.getDefault() : conf.getLocales().get(0);
    }

    /**
     * 在 Activity.attachBaseContext 里包一层：用户选了固定语言时，
     * 用只改了 locale 的 Configuration 重建 Context，这样 resources 就会取对应语言的字符串。
     */
    public static Context wrap(Context base) {
        String l = lang(base);
        if (LANG_SYSTEM.equals(l)) return base;
        Locale loc = LANG_EN.equals(l) ? Locale.ENGLISH : Locale.SIMPLIFIED_CHINESE;
        Configuration conf = new Configuration(base.getResources().getConfiguration());
        conf.setLocale(loc);
        conf.setLayoutDirection(loc);
        return base.createConfigurationContext(conf);
    }

    /** 按当前语言取日期格式（pattern 来自 strings.xml，可用 Locale 区分写法）。 */
    public static DateTimeFormatter fmt(Context c, int patternRes) {
        return DateTimeFormatter.ofPattern(c.getString(patternRes), locale(c));
    }

    /** 当前是否应该用深色：常驻深色 → 是；常驻浅色 → 否；跟随系统 → 看系统 uiMode。 */
    public static boolean isDark(Context c) {
        int m = mode(c);
        if (m == MODE_DARK) return true;
        if (m == MODE_LIGHT) return false;
        int flag = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return flag == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int themeRes(Context c) {
        if (isDark(c)) return R.style.Theme_App_Dark;
        return LIGHT[bgIndex(c)][accentIndex(c)];
    }

    /** 在 setContentView 之前调用。 */
    public static void apply(Activity a) {
        a.setTheme(themeRes(a));
    }

    /** 取主题属性里的颜色值。 */
    public static int col(Context c, int attr) {
        TypedValue tv = new TypedValue();
        if (c.getTheme().resolveAttribute(attr, tv, true)) {
            if (tv.resourceId != 0) return c.getResources().getColor(tv.resourceId, c.getTheme());
            return tv.data;
        }
        return 0xFF000000;
    }

    /** 动画时长分档（ms），越细手感越贴合手速。 */
    private static final int[] DUR_BUCKETS = {120, 160, 200, 250, 300, 360, 430, 500, 580, 660};

    /**
     * 把"这一下甩得多快"换算成最接近的动画档位时长。
     * duration = 距离 / 速度，这样页面移动速度就等于手指松手时的速度。
     */
    public static int nearestDur(float ms) {
        int best = DUR_BUCKETS[0];
        float bestErr = Float.MAX_VALUE;
        for (int d : DUR_BUCKETS) {
            float e = Math.abs(d - ms);
            if (e < bestErr) {
                bestErr = e;
                best = d;
            }
        }
        return best;
    }

    /** 按"速度 → 时长"取动画资源；prefix 为 up_in_ 或 down_out_。 */
    public static int speedAnim(Context c, String prefix, float velocityPxPerSec, float distancePx) {
        float v = Math.abs(velocityPxPerSec);
        float ms = v < 1f ? 240f : distancePx / v * 1000f;
        ms = Math.max(DUR_BUCKETS[0], Math.min(DUR_BUCKETS[DUR_BUCKETS.length - 1], ms));
        int d = nearestDur(ms);
        int id = c.getResources().getIdentifier(prefix + d, "anim", c.getPackageName());
        return id != 0 ? id : R.anim.slide_up_in;
    }

    /** 跟手回弹的时长：位移 / 速度，限 90~320ms。 */
    public static long springDur(float velocityPxPerSec, float distancePx) {
        float v = Math.abs(velocityPxPerSec);
        if (v < 1f) return 200L;
        return (long) Math.max(90f, Math.min(320f, distancePx / v * 1000f));
    }
}
