package com.doubao.habit;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** SQLite 数据层：habits（习惯）+ checkins（每日打卡，一个习惯一天最多一条）。 */
public class Db extends SQLiteOpenHelper {

    public static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final String DB_NAME = "habits.db";
    private static final int DB_VERSION = 1;

    private static volatile Db instance;

    public static synchronized Db get(Context ctx) {
        if (instance == null) instance = new Db(ctx);
        return instance;
    }

    private Db(Context ctx) {
        super(ctx.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE habits (" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "created_day TEXT NOT NULL," +
                "position INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE checkins (" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "habit_id INTEGER NOT NULL," +
                "day TEXT NOT NULL," +
                "UNIQUE(habit_id, day))");
        db.execSQL("CREATE INDEX idx_checkins_habit_day ON checkins(habit_id, day)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 目前只有 v1，后续结构变更在此加 ALTER TABLE
    }

    // ---------------- 习惯 ----------------

    public static class Habit {
        public long id;
        public String name;
        public LocalDate created;
    }

    public List<Habit> habits() {
        List<Habit> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query("habits",
                new String[]{"_id", "name", "created_day"},
                null, null, null, null, "position ASC, _id ASC");
        while (c.moveToNext()) {
            Habit h = new Habit();
            h.id = c.getLong(0);
            h.name = c.getString(1);
            h.created = LocalDate.parse(c.getString(2), FMT);
            list.add(h);
        }
        c.close();
        return list;
    }

    public Habit habit(long id) {
        Cursor c = getReadableDatabase().query("habits",
                new String[]{"_id", "name", "created_day"},
                "_id=?", new String[]{String.valueOf(id)}, null, null, null);
        Habit h = null;
        if (c.moveToFirst()) {
            h = new Habit();
            h.id = c.getLong(0);
            h.name = c.getString(1);
            h.created = LocalDate.parse(c.getString(2), FMT);
        }
        c.close();
        return h;
    }

    public long addHabit(String name) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("created_day", FMT.format(LocalDate.now()));
        v.put("position", countRows(db, "habits", null, null));
        return db.insert("habits", null, v);
    }

    public void renameHabit(long id, String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        getWritableDatabase().update("habits", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public long addHabitWithDate(String name, LocalDate created) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("created_day", FMT.format(created));
        v.put("position", countRows(db, "habits", null, null));
        return db.insert("habits", null, v);
    }

    /** 按名字找已存在的习惯（用于合并导入）；没有则返回 -1。 */
    public long habitIdByName(String name) {
        Cursor c = getReadableDatabase().query("habits", new String[]{"_id"},
                "name=?", new String[]{name}, null, null, "_id ASC", "1");
        long id = c.moveToFirst() ? c.getLong(0) : -1;
        c.close();
        return id;
    }

    /** 插入一条打卡，已存在则忽略；返回是否真的插入了新记录。 */
    public boolean insertCheck(long habitId, LocalDate day) {
        ContentValues v = new ContentValues();
        v.put("habit_id", habitId);
        v.put("day", FMT.format(day));
        long row = getWritableDatabase().insertWithOnConflict(
                "checkins", null, v, SQLiteDatabase.CONFLICT_IGNORE);
        return row != -1;
    }

    /** 清空全部数据（覆盖导入前调用）。 */
    public void clearAllData() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("checkins", null, null);
            db.delete("habits", null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void deleteHabit(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("checkins", "habit_id=?", new String[]{String.valueOf(id)});
            db.delete("habits", "_id=?", new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private int countRows(SQLiteDatabase db, String table, String where, String[] args) {
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + table
                + (where == null ? "" : " WHERE " + where), args);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    // ---------------- 打卡 ----------------

    public boolean isDone(long habitId, LocalDate day) {
        Cursor c = getReadableDatabase().query("checkins", new String[]{"_id"},
                "habit_id=? AND day=?",
                new String[]{String.valueOf(habitId), FMT.format(day)},
                null, null, null, "1");
        boolean done = c.moveToFirst();
        c.close();
        return done;
    }

    /** 切换某天的打卡状态，返回切换后是否为“已打卡”。 */
    public boolean toggle(long habitId, LocalDate day) {
        SQLiteDatabase db = getWritableDatabase();
        String key = FMT.format(day);
        String[] args = {String.valueOf(habitId), key};
        if (isDone(habitId, day)) {
            db.delete("checkins", "habit_id=? AND day=?", args);
            return false;
        } else {
            ContentValues v = new ContentValues();
            v.put("habit_id", habitId);
            v.put("day", key);
            db.insertWithOnConflict("checkins", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            return true;
        }
    }

    public Set<String> days(long habitId) {
        Set<String> set = new HashSet<>();
        Cursor c = getReadableDatabase().query("checkins", new String[]{"day"},
                "habit_id=?", new String[]{String.valueOf(habitId)}, null, null, null);
        while (c.moveToNext()) set.add(c.getString(0));
        c.close();
        return set;
    }

    public int total(long habitId) {
        return countRows(getReadableDatabase(), "checkins", "habit_id=?",
                new String[]{String.valueOf(habitId)});
    }

    public int countBetween(long habitId, LocalDate start, LocalDate end) {
        return countRows(getReadableDatabase(), "checkins", "habit_id=? AND day>=? AND day<=?",
                new String[]{String.valueOf(habitId), FMT.format(start), FMT.format(end)});
    }

    /** 连续天数：今天已打卡则从今天往前数，否则从昨天往前数。 */
    public int streak(long habitId) {
        Set<String> set = days(habitId);
        LocalDate d = LocalDate.now();
        if (!set.contains(FMT.format(d))) d = d.minusDays(1);
        int n = 0;
        while (set.contains(FMT.format(d))) {
            n++;
            d = d.minusDays(1);
        }
        return n;
    }

    /** 最早有记录的日期（没有记录则返回 null）。 */
    public LocalDate firstDay(long habitId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MIN(day) FROM checkins WHERE habit_id=?",
                new String[]{String.valueOf(habitId)});
        String s = c.moveToFirst() && !c.isNull(0) ? c.getString(0) : null;
        c.close();
        return s == null ? null : LocalDate.parse(s, FMT);
    }

    /**
     * 从 1.0 版本的 SharedPreferences 导入旧数据（仅当数据库为空时执行一次）。
     *
     * @param defaultName 旧数据没存名字时用的默认习惯名（由调用方按当前语言传入）
     */
    public void importLegacyIfNeeded(android.content.SharedPreferences legacy, String defaultName) {
        if (countRows(getReadableDatabase(), "habits", null, null) > 0) return;
        Set<String> oldDays = legacy.getStringSet("days", null);
        String oldName = legacy.getString("goal_name", null);
        if (oldDays == null || oldDays.isEmpty()) {
            // 名字可能改过，也一并保留
            if (oldName != null && !oldName.trim().isEmpty()) {
                addHabit(oldName.trim());
            }
            legacy.edit().clear().apply();
            return;
        }
        addHabit(oldName != null && !oldName.trim().isEmpty() ? oldName.trim() : defaultName);
        long id = habits().get(0).id;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (String d : oldDays) {
                ContentValues v = new ContentValues();
                v.put("habit_id", id);
                v.put("day", d);
                db.insertWithOnConflict("checkins", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        legacy.edit().clear().apply();
    }
}
