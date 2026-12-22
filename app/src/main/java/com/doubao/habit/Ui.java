package com.doubao.habit;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.util.TypedValue;

/** 主题与配色管理：两层配色（界面强调色 × 背景预设）+ 外观模式。 */
public class Ui {

    private static final String PREF = "ui_prefs";

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    /** 第一层：界面强调色（按钮、勾选、日历绿点等）。 */
    public static final int[] ACCENTS = {
            0xFF22C55E, 0xFF3B82F6, 0xFF8B5CF6, 0xFFF97316, 0xFFEC4899, 0xFF14B8A6
    };
    public static final String[] ACCENT_NAMES = {
            "森林绿", "晴空蓝", "葡萄紫", "落日橙", "樱花粉", "湖水青"
    };

    /** 第二层：背景预设（页面底色 + 卡片描边 + 空格子底色的成套搭配）。 */
    public static final String[] BG_NAMES = {
            "薄荷白", "樱粉", "天青", "暖沙", "淡紫", "雾灰"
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
        return (i >= 0 && i < BG_NAMES.length) ? i : 0;
    }

    public static void setBgIndex(Context c, int i) {
        sp(c).edit().putInt("bg", i).apply();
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

    public static String modeName(int mode) {
        switch (mode) {
            case MODE_LIGHT: return "常驻浅色";
            case MODE_DARK: return "常驻深色";
            default: return "跟随系统";
        }
    }
}
