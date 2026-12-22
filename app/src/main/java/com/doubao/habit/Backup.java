package com.doubao.habit;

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

    /** 把全部习惯与打卡记录导成纯文本。 */
    public static String build(Db db) {
        StringBuilder sb = new StringBuilder();
        List<Db.Habit> habits = db.habits();

        sb.append(HEADER).append('\t').append(VERSION).append('\n');
        sb.append("# 每日坚持 · 数据备份（纯文本，可用任意编辑器查看）\n");
        sb.append("# 导出时间：").append(LocalDateTime.now().format(STAMP)).append('\n');
        sb.append("# 格式：HABIT<tab>习惯id<tab>名称<tab>创建日 | CHECK<tab>习惯id<tab>日期(yyyy-MM-dd)\n");
        sb.append("# 习惯 ").append(habits.size()).append(" 个\n");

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
        public String error;

        public boolean ok() {
            return error == null;
        }
    }

    /**
     * 解析备份文本并写入数据库。
     *
     * @param replace true=先清空现有数据再导入；false=合并（同名习惯视为同一个）
     */
    public static Result importText(Db db, String text, boolean replace) {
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
            r.error = "这不是本 App 的备份文件（缺少文件头）";
            return r;
        }
        if (names.isEmpty()) {
            r.error = "文件里没有任何习惯，没东西可导入";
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
            String name = e.getValue().isEmpty() ? "未命名习惯" : e.getValue();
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
