# Daily Habit v3.9 (Android)

**[中文](README.md) | [English](README.en.md)**

A multi-habit check-in app: keep any number of daily habits, each with its own checking and its own
stats, and browse (or back-fill) every date in history. Everything is stored locally in SQLite —
no network permission, no ads, no account. **Bilingual UI (Chinese/English), following the system
language or pinned manually.**

## Install
- Package: `com.doubao.habit`　Version: 3.9 (versionCode 21)
- Minimum: Android 8.0 (API 26), targetSdk 34
- File: `每日坚持-v3.9-release.apk` (release build, v2 signature, `apksigner verify` passes)
- Same signing certificate as v1.0, so it upgrades in place; **v1.0 check-ins are migrated into SQLite automatically**.

## Screens and gestures
1. **Home, "My habits"**: lists every habit. Tap the circle on the right to check in for today
   (tap again to undo); each row shows "N-day streak · M days total".
   - Tap a row → habit detail (big round button, rename, swipe up for all records)
   - The detail screen has a **full-screen background ripple**: a single stroked ring expands from
     the centre of the big button past all four corners of the screen and fades out, **once every
     7 seconds**; the colour follows the current accent, and it stops by itself when system
     animations are turned off
   - Long-press a row → rename, view all records, delete
   - "＋ Add a habit" at the bottom → type a name and create it
   - The detail screen has no "all records" button: a drag handle plus a "Swipe up for all records"
     hint sit at the bottom, and **swiping the whole page up** opens the records screen (the page
     follows your finger with damping past the limit; it triggers once you pass 30% of the screen
     height or flick faster than 900px/s, otherwise it springs back)
2. **All records** (three switchable views: month / year / day list)
   - **Swipe down to go back**: drag the page down to slide back to the detail screen (a small
     handle at the top hints at it). It closes past 32% of the screen height or 1100px/s, otherwise
     it springs back; the gesture is only taken over once every inner scroll view is at the top, so
     it never fights list scrolling
   - **Swipe up for the heatmap**: keep pushing the page up to enter the third screen; going back is
     also a downward swipe, with the same gesture and transition rules
   - **Transition speed follows your flick**: the animation duration for both directions is
     screen height ÷ release velocity, rounded to 10 linear presets
     (120/160/200/250/300/360/430/500/580/660ms) — flick faster and the page moves faster, so the
     on-screen speed matches your finger; the spring-back uses distance ÷ velocity too
   - **Month view**: a full calendar for any month, days with a record are filled green; `‹` `›`
     page one month at a time, future dates are not tappable. Tapping any day checks in or undoes
     it — no time limit at all
   - **Fast year jump**: tap "December 2026 ▾" to open the year/month picker — page the year
     backwards with `‹` `›` indefinitely, months that have records are highlighted, tap one to jump
     straight there instead of paging month by month
   - **Page whole years**: long-press `‹` / `›` in the month view to go one year back or forward
     (never into the future)
   - **Year view**: the whole year in one screen — 12 months in a 3×4 grid, one dot per day
     (checked = solid accent, today = hollow ring, unchecked = pale grey, future = faded). The
     `‹ 2026 ›` header switches years (never into the future) and tapping a month block jumps to
     that month's calendar. Two summary lines sit above the grid: "N of 365 days done · X%" and
     "Longest streak N days · started MMM d" (only the selected year, excluding future dates)
   - **Day list**: day by day back from today, grouped by month, each row "Done ✓ / Not yet";
     tapping a row toggles it. Paged loading — **50 rows** first, then 50 more each time you reach
     the bottom, down to the earliest record (800 days max), ending with a "this is the earliest
     record" note; tapping a row refreshes only that row, so the scroll position never jumps back
   - Header summary: total days, streak, earliest record date

3. **Check-in heatmap** (swipe up from all records; third screen)
   - The last 500 days as a GitHub-style grid: one column per week, one row per day (Monday on top),
     scroll sideways for earlier days
   - Two states only — checked / unchecked — no colour gradient: checked cells use the accent,
     unchecked use pale grey
   - Month labels are drawn above the column that contains the 1st of a month, rendered in the
     current language; the title is truly centred, with `‹ Back` at the top left
   - Three header lines, with the two streak definitions spelled out in words:
     - `Last 500 days · N done · X%`
     - `Longest streak in the last 500 days: A days · started MMM d, yyyy` (same window as the grid,
       pure sliding window, may cross a year boundary)
     - `Longest streak ever: B days · started MMM d, yyyy` (the whole history, possibly before this
       500-day window)
   - Opens scrolled to the far right (the newest date); swipe down or tap back to return

## Check-in animation
On a successful check-in, 110 confetti pieces (little strips) burst upward in a fan from the button,
fall under gravity, spin and flip in 3D (simulated with horizontal scaling), fade from 1.2s and end
at 1.9s, together with a light haptic tick. It is a custom `ConfettiView` (Canvas plus closed-form
motion equations, so no frame-to-frame error accumulates): every piece's position each frame is
computed directly from t. Colours are the current accent plus gold/pink/blue/purple accents, so they
follow the theme. The detail screen bursts from the big circle, the home screen from the tapped circle.

## Localization (new in v3.9)
- Settings → **Language**: `Follow system` (default) / `中文（简体）` / `English`. The whole app
  redraws immediately in the new language and the choice survives restarts.
- How it works: the choice lives in `ui_prefs`; every Activity overrides `attachBaseContext` and
  rebuilds its Context with `createConfigurationContext(new Configuration(...setLocale(...)))`, so
  `getString` and every `@string` in the layouts resolve in that language — **no AppCompat and no
  system-wide locale change**.
- Resources: `values/strings.xml` is English (the fallback for non-Chinese systems) and
  `values-zh/strings.xml` is Simplified Chinese.
- What is localized: titles, buttons, hints, dialogs, toasts, empty states, legends, weekday header,
  month/year headings, accent and background preset names, import/export results, and the comment
  header of backup files.
- Dates are not hard-coded Chinese either: the `DateTimeFormatter` patterns live in resources too
  (`M月d日 EEEE` / `MMM d, EEEE`), so the English UI shows `Dec 19, Saturday`.
- Backup files are **language-independent** (`HABIT` / `CHECK` lines never change); only the `#`
  comments follow the export language, so a Chinese export imports fine in the English UI.

## Settings (⚙ Settings at the top right of home)
- **Appearance**: follow system / always light / always dark. The whole app redraws immediately and
  the choice is remembered.
- **Language**: follow system / Chinese (Simplified) / English.
- **Two-layer colour scheme (light theme only)**
  - Layer 1, "Accent colour": Forest Green / Sky Blue / Grape Purple / Sunset Orange / Sakura Pink /
    Lake Teal — drives buttons, check circles, calendar dots and accented text.
  - Layer 2, "Theme background": Mint White / Sakura / Sky / Warm Sand / Lilac / Mist Gray — switches
    the page gradient, card stroke, empty-cell fill and segmented-control stroke together.
  - The two layers combine freely: **6 × 6 = 36 schemes** (36 theme styles are generated at build
    time rather than mixed at runtime, so there is zero runtime cost). Each swatch previews the real
    "that background + current accent" combination.
  - Dark mode always uses the fixed mint accent on a deep green-grey base, unaffected by both layers.

## Data backup (Settings → Data backup)
- **Export all data**: writes a plain-text `.txt` and lets you pick the destination with the system
  file picker (SAF) — Downloads, a cloud drive, send it to yourself; **no storage permission needed**.
- **Import from backup**: pick a `.txt`, then choose
  - **Merge**: keep existing data, merge records of same-named habits, never duplicate a habit;
  - **Replace**: wipe all habits and records first (with a second confirmation).
  - Afterwards it reports "X habits added / Y records added / Z lines skipped".
- File format (tab separated, readable and hand-editable):
```
DAILYHABIT-BACKUP	1
# Daily Habit · data backup (plain text, readable in any editor)
# Exported: 2026-12-19 05:54:26
# Format: HABIT tab habit-id tab name tab created | CHECK tab habit-id tab date(yyyy-MM-dd)
HABIT	1	Read 20 minutes	2026-06-01
HABIT	2	Running	2026-11-20
CHECK	1	2026-11-05
CHECK	1	2026-12-17
CHECK	2	2026-12-19
```
- Robustness: lines with a missing header, an invalid date or an unknown habit id are skipped and
  counted in the result; merge import is idempotent — importing the same file twice adds nothing.

## Colour scheme
| Role | Light (changes with the background preset) | Dark (deep green-grey, never pure black) |
|---|---|---|
| Page base | #E9F8F1 → #FCFFFD | #1A2521 → #121A17 |
| Card | #FFFFFF | #202C27 |
| Main text | #123A2C | #E8F1EC |
| Secondary text | #7C9A8D | #98B1A6 |
| Empty cell | #F2F5F3 | #28352F |
| Accent | user's choice | #4ADE80 (text on it: #0B1512) |

Implementation: 18 custom theme attributes (`attrs.xml`) plus `Base.Light`, 36
`Theme.App.Light.*` styles and `Theme.App.Dark`. Every layout and drawable only references
`?attr/xxx`, with no hard-coded colour anywhere. Activities call `setTheme()` before
`setContentView`, so "always dark" does not depend on the system night qualifier — it works on
Android 8.0+ and needs no AppCompat.

## Database (SQLite, `/data/data/com.doubao.habit/databases/habits.db`)
```sql
CREATE TABLE habits (
  _id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  created_day TEXT NOT NULL,     -- yyyy-MM-dd
  position INTEGER NOT NULL DEFAULT 0);

CREATE TABLE checkins (
  _id INTEGER PRIMARY KEY AUTOINCREMENT,
  habit_id INTEGER NOT NULL,     -- references habits._id
  day TEXT NOT NULL,             -- yyyy-MM-dd, at most one row per habit per day
  UNIQUE(habit_id, day));

CREATE INDEX idx_checkins_habit_day ON checkins(habit_id, day);
```
Deleting a habit deletes all of its check-ins inside one transaction. Dates are stored as `TEXT` in
`yyyy-MM-dd`, so string comparison is date comparison and range queries use the index.

## Streak rule
If today is checked in, the streak counts back from today; if today is not checked in yet, it counts
back from yesterday — not checking in yet today does not break the streak, and checking in today
extends it immediately.

## Build it yourself
```bash
export ANDROID_HOME=/path/to/android-sdk   # needs platforms;android-34 and build-tools;34.0.0
export JAVA_HOME=/path/to/jdk17
cd DailyHabit
./gradlew assembleRelease
```
The APK lands in `app/build/outputs/apk/release/app-release.apk`.

## Signing
Signing material is **not distributed with the repository**: `keystore/dailyhabits.jks` and
`keystore.properties` are both ignored and have been purged from history
(`git log --all --name-only` contains no `.jks` / `.apk`).

- **Local build**: put the keystore back at `keystore/dailyhabits.jks` and create
  `keystore.properties` in the project root:

  ```properties
  storeFile=../keystore/dailyhabits.jks
  storePassword=<your password>
  keyAlias=dailyhabits
  keyPassword=<your password>
  ```

  Without that file `assembleRelease` produces an **unsigned** APK instead of failing.
- **CI build**: add three repository secrets — `KEYSTORE_BASE64` (output of
  `base64 -w0 keystore/dailyhabits.jks`), `KEYSTORE_PASSWORD` and `KEY_PASSWORD` (plus `KEY_ALIAS`
  if the alias is not `dailyhabits`). The workflow restores the key into the runner's temp dir and it
  dies with the runner.
- Only the same keystore allows an in-place upgrade (no data loss). Certificate DN `CN=DailyHabit`,
  SHA-256 `29f56edc…617a`. Keep an offline copy of the `.jks` and both passwords — **if it is lost,
  installed users can never receive another update**.

## Artifacts
- The repository **tracks no APK/AAB**: `.gitignore` covers `*.apk`, `*.aab`, `*.apk.sha256`, `*.idsig`
- CI produces them: pushing to main yields the artifact `android-arm64-apk`; pushing a `v*` tag creates
  a Release with `android-arm64.apk` attached

## Source layout
```
app/src/main/java/com/doubao/habit/
├── Db.java                  SQLiteOpenHelper and all data access (incl. v1 migration)
├── Backup.java              txt backup writer/parser (messages localized)
├── Ui.java                  theme / colours / language prefs, transition duration maths
├── MainActivity.java        habit list, add / rename / delete
├── HabitDetailActivity.java single habit detail (big button)
├── SwipeUpLayout.java       swipe-up container (detail → all records)
├── SwipeDismissLayout.java  swipe-down container (records/heatmap → back)
├── SwipeNavLayout.java      two-way pager (records: up → heatmap, down → detail)
├── RippleView.java          idle ripple (full-screen, one ring every 7s)
├── ConfettiView.java        confetti burst (custom Canvas, 110 pieces)
├── SettingsActivity.java    settings (appearance / language / colours / backup)
├── HeatmapActivity.java     heatmap screen (last 500 days)
├── HeatmapView.java         heatmap renderer (72 columns × 7 rows, Canvas)
└── HistoryActivity.java     all records (month / year / day list, back-fill any day)

app/src/main/res/
├── values/strings.xml       English (default fallback)
├── values-zh/strings.xml    Simplified Chinese
└── values/{attrs,colors,themes,styles}.xml
```
