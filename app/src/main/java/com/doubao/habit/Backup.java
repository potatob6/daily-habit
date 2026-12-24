package com.doubao.habit;

import android.content.Context;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 纯文本（.txt）备份的生成与解析恢复。 */
public class Backup {

    public static final String HEADER = "DAILYHABIT-BACKUP";
    public static final int VERSION = 1;

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 把全部习惯与打卡记录导成纯文本（注释按当前语言写，格式与解析无关）。 */
    public static String build(Db db, Context ctx) {
        StringBuilder sb = new StringBuilder();
        List<Db.Habit> habits = db.habits();

        sb.append(HEADER).append('\t').append(VERSION).append('\n');
        sb.append(ctx.getString(R.string.backup_comment_title)).append('\n');
        sb.append(ctx.getString(R.string.backup_comment_time,
                LocalDateTime.now().format(STAMP))).append('\n');
        sb.append(ctx.getString(R.string.backup_comment_format)).append('\n');
        sb.append(ctx.getString(R.string.backup_comment_count, habits.size())).append('\n');

        for (Db.Habit h : habits) {
            sb.append("HABIT\t").append(h.id).append('\t')
                    .append(clean(h.name)).append('\t')
                    .append(Db.FMT.format(h.created)).append('\n');
        }
        for (Db.Habit h : habits) {
            List<String> days = new ArrayList<>(db.days(h.id));
            Collections.sort(days);
            for (String d : days) {
                sb.append("CHECK\t").append(h.id).append('\t').append(d).append('\n');
            }
        }
        return sb.toString();
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
    }

    public static class Result {
        public int habitsAdded;
        public int checksAdded;
        public int habitsInFile;
        public int checksInFile;
        public int skipped;
        /** 失败原因（字符串资源 id）；0 = 成功。 */
        public int errorRes;

        public boolean ok() {
            return errorRes == 0;
        }
    }

    /**
     * 解析备份文本并写入数据库。
     *
     * @param replace true=先清空现有数据再导入；false=合并（同名习惯视为同一个）
     */
    public static Result importText(Context ctx, Db db, String text, boolean replace) {
        Result r = new Result();

        Map<String, String> names = new LinkedHashMap<>();    // 旧 id -> 名称
        Map<String, String> created = new LinkedHashMap<>();  // 旧 id -> 创建日
        List<String[]> checks = new ArrayList<>();            // [旧id, 日期]

        boolean headerSeen = false;
        for (String raw : text.split("\n")) {
            String line = raw.replace("\r", "").trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\t");
            if (p.length == 0) continue;

            if (HEADER.equals(p[0])) {
                headerSeen = true;
                continue;
            }
            if ("HABIT".equals(p[0])) {
                if (p.length < 4) { r.skipped++; continue; }
                String day = validDay(p[3]) ? p[3] : Db.FMT.format(LocalDate.now());
                names.put(p[1], clean(p[2]));
                created.put(p[1], day);
            } else if ("CHECK".equals(p[0])) {
                if (p.length < 3 || !validDay(p[2])) { r.skipped++; continue; }
                checks.add(new String[]{p[1], p[2]});
            } else {
                r.skipped++;
            }
        }

        if (!headerSeen && names.isEmpty()) {
            r.errorRes = R.string.backup_err_header;
            return r;
        }
        if (names.isEmpty()) {
            r.errorRes = R.string.backup_err_empty;
            return r;
        }

        r.habitsInFile = names.size();
        r.checksInFile = checks.size();

        if (replace) {
            db.clearAllData();
        }

        Map<String, Long> idMap = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : names.entrySet()) {
            String oldId = e.getKey();
            String name = e.getValue().isEmpty() ? ctx.getString(R.string.backup_unnamed) : e.getValue();
            long newId;
            if (replace) {
                newId = db.addHabitWithDate(name, LocalDate.parse(created.get(oldId), Db.FMT));
                r.habitsAdded++;
            } else {
                long exist = db.habitIdByName(name);
                if (exist > 0) {
                    newId = exist;
                } else {
                    newId = db.addHabitWithDate(name, LocalDate.parse(created.get(oldId), Db.FMT));
                    r.habitsAdded++;
                }
            }
            idMap.put(oldId, newId);
        }

        for (String[] c : checks) {
            Long newId = idMap.get(c[0]);
            if (newId == null) { r.skipped++; continue; }
            if (db.insertCheck(newId, LocalDate.parse(c[1], Db.FMT))) {
                r.checksAdded++;
            }
        }
        return r;
    }

    private static boolean validDay(String s) {
        try {
            LocalDate.parse(s, Db.FMT);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
