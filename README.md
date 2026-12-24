# 每日坚持 v3.9（Android）

**[中文](README.md) | [English](README.en.md)**

多习惯打卡 App：可以添加多个每日习惯，每个习惯独立打卡、独立统计；全部历史日期都能查看和补卡。
纯本地 SQLite 存储，无网络权限、无广告、无账号。**中英双语界面，可跟随系统或手动指定。**

## 安装
- 包名：`com.doubao.habit`　版本：3.9（versionCode 21）
- 最低系统：Android 8.0（API 26），targetSdk 34
- 文件：`每日坚持-v3.9-release.apk`（release 构建 + v2 签名，`apksigner verify` 通过）
- 与 v1.0 同一个签名证书，可以直接覆盖安装，**v1.0 的打卡记录会自动迁移进 SQLite**。

## 界面与操作
1. **首页「我的坚持」**：列出所有习惯，每行右侧圆圈点一下就完成今天的打卡（再点取消）；
   行内显示「连续 N 天 · 累计 M 天」。
   - 点行 → 进入该习惯详情（大圆按钮打卡 / 改名 / 上滑看全部记录）
   - 详情页有**整屏背景涟漪**：一圈描边同心圆从大按钮圆心向外扩散，一直扩到屏幕四角之外再淡出，**每 7 秒一次**；颜色跟随当前强调色，系统关闭动画时自动停画
   - 长按行 → 重命名、查看全部记录、删除
   - 底部「＋ 添加新习惯」→ 输入名字即可新建
   - 详情页底部不再是「全部记录」按钮：底部有一条拖拽把手 + 「上滑查看全部记录」提示，**整页上滑**即进入全部记录（跟随手指位移，超出后带阻尼，松手位移过 30% 屏高或上滑速度 >900px/s 时触发；未触发则弹回原位）
2. **全部记录**（三个视图，可切换：月历 / 全年 / 逐日列表）
   - **下滑返回**：整页向下拖动即可跟手滑回详情页（顶部有一条小把手作为提示），松手时位移过 32% 屏高或下滑速度 >1100px/s 关闭、否则弹回；只有在滚动区域已经滑到顶部时才会接管手势，所以不会和列表滚动冲突
   - **上滑进入「打卡热力图」**：在全部记录页继续向上滑（把页面往上推），进入第三层页面；退回也是下滑，手势与转场规范同前
   - **转场速度跟随手速**：进出两页的动画时长 = 屏高 ÷ 松手速度（10 档线性动画：120/160/200/250/300/360/430/500/580/660ms），所以甩得越快页面跑得越快，匀速位移与手指速度一致；没触发翻页时的回弹也用"位移 ÷ 速度"定时长
   - **月历**：任意年月的完整日历，某天有记录就标绿；`‹` `›` 向前翻月，
     未来的日期不可点。点任意一天 = 补卡 / 取消，没有时间限制。
   - **年份快速跳转**：点顶部「2026年12月 ▾」弹出年月选择器——年份用 `‹` `›`
     无限向前翻，有记录的月份标绿，点月份直接跳过去，不用按月慢慢翻。
   - **整年翻页**：长按月历的 `‹` / `›`，直接上一 / 下一年（不会翻到未来）。
   - **全年**：一屏看完一整年的格子图——3×4 排 12 个月，每天一个小圆点，
     已打卡为实心强调色、今天为空心圈、未打卡为浅灰、未来为淡化；
     顶部 `‹ 2026年 ›` 换年（不会翻到未来），点任意月份块直接跳到该月月历补卡；
     上方有两行汇总：「全年完成 N 天 · 共 365 天 · X%」和「最长连续 N 天 · 起始于 M月D日」（只统计所选年份内、不含未来日期）。
   - **逐日列表**：从今天往前逐日列出（按月份分组），每行「已完成 ✓ / 未打卡」，点行即切换；
     分页加载——先铺 **50 行**，滑到底部再追加 50 行，直到最早记录（最多 800 天），底部有「已经到底了」提示；
     点某一行打卡只刷新那一行，不会把滚动位置弹回顶部
   - 顶部汇总：累计天数、连续天数、最早记录日期。

3. **打卡热力图**（全部记录页上滑进入，第三层页面）
   - 最近 500 天，GitHub 提交热力图式的大网格：一列一周、一行一天（周一在最上），左右滑动看更早
   - 只区分「打卡 / 未打卡」两态，不做颜色深浅；已打卡填强调色，未打卡填浅灰
   - 列顶自动标注月份（某周含 1 号就标，标签按当前语言渲染）；标题栏居中，左上角 `‹ 返回`
   - 头部三行信息，两套连续天数口径用文字明确区分：
     - `最近 500 天 · 完成 N 天 · X%`
     - `最近 500 天最长持续 A 天 · 起始于 YYYY年M月D日`（与网格同区间，滑动窗口、可跨年）
     - `历史最长持续 B 天 · 起始于 YYYY年M月D日`（有史以来全部记录，可能早于这 500 天）
   - 进场自动对齐到最右（最新日期）；下滑或点返回回到全部记录

## 打卡动画
打卡成功时，从按钮位置向上扇形炸开 110 片彩旗（长条纸片），带重力下落、
自转和 3D 翻转（横向缩放模拟），1.2s 后淡出、1.9s 结束；同时有一次轻震动反馈。
实现是自绘 `ConfettiView`（Canvas + 解析式运动方程，不累加帧间误差），
110 片纸片的坐标每帧直接由 t 算出；颜色取当前强调色 + 金/粉/蓝/紫点缀，
所以换主题色后彩旗颜色也跟着变。详情页从大圆按钮中心炸，首页从被点的小圆圈炸。

## 多语言（v3.9 新增）
- 设置页 → **语言 / Language**：`跟随系统`（默认）/ `中文（简体）` / `English`，切换后全 App 立刻按新语言重画，重启仍保留。
- 实现方式：语言偏好存在 `ui_prefs`，每个 Activity 在 `attachBaseContext` 里用只改了 `locale` 的
  `Configuration` 调 `createConfigurationContext` 重建 Context，因此 `getString` / 布局里的 `@string`
  全部走对应语言，**不需要 AppCompat，也不改系统语言**。
- 资源分层：`values/strings.xml` = English（系统语言不是中文时的兜底），`values-zh/strings.xml` = 简体中文。
- 本地化范围：界面标题、按钮、提示、弹窗、Toast、空态文案、图例、周几表头、月份/年份标题、
  主题色与背景预设名称、导入导出结果、备份文件头部注释。
- 日期与月份不是硬编码中文：`DateTimeFormatter` 的 pattern 也放在资源里
  （`M月d日 EEEE` / `MMM d, EEEE` 等），所以英文界面下是 `Dec 19, Saturday`。
- 备份文件**格式与语言无关**（`HABIT` / `CHECK` 行不变），只有 `#` 注释按导出时的语言写，
  所以中文导出的备份可以在英文界面里原样导入。

## 设置页（首页右上角「⚙ 设置」）
- **外观模式**：跟随系统 / 常驻浅色 / 常驻深色，切换后全 App 立刻重画，重启仍保留。
- **语言**：跟随系统 / 中文（简体）/ English。
- **双层配色（只作用于浅色模式）**
  - 第一层「界面强调色」：森林绿 / 晴空蓝 / 葡萄紫 / 落日橙 / 樱花粉 / 湖水青
    —— 影响按钮、勾选圈、日历绿点、强调文字。
  - 第二层「主题背景」：薄荷白 / 樱粉 / 天青 / 暖沙 / 淡紫 / 雾灰
    —— 同时改页面渐变底色、卡片描边、空格子底色、分段控件描边。
  - 两层独立组合，共 **6 × 6 = 36 套**配色（构建时由脚本生成 36 个主题 style，
    不是运行时拼色，所以性能零损耗）。色块预览本身就是"该背景 + 当前强调色"的真实配色。
  - 深色模式固定使用薄荷绿强调 + 墨绿灰底，不受这两项影响。

## 数据备份（设置页 → 数据备份）
- **导出全部数据**：生成一个纯文本 `.txt`，用系统文件选择器（SAF）让你自选保存位置
  （下载目录、网盘、发给自己都行），**不需要任何存储权限**。
- **从备份文件导入**：选一个 `.txt`，弹窗选择
  - **合并**：保留现有数据，同名习惯合并记录，重名的不会重复建；
  - **覆盖**：先清空所有习惯和记录再写入（会二次确认）。
  - 导入完给出"新增 X 个习惯 / Y 条记录 / 跳过 Z 行"的明细。
- 文件格式（Tab 分隔，可读可手改）：
```
DAILYHABIT-BACKUP	1
# 每日坚持 · 数据备份（纯文本，可用任意编辑器查看）
# 导出时间：2026-12-19 05:54:26
# 格式：HABIT<tab>习惯id<tab>名称<tab>创建日 | CHECK<tab>习惯id<tab>日期(yyyy-MM-dd)
HABIT	1	读书 20 分钟	2026-06-01
HABIT	2	跑步	2026-11-20
CHECK	1	2026-11-05
CHECK	1	2026-12-17
CHECK	2	2026-12-19
```
- 兼容性：缺少文件头、日期非法、习惯 id 对不上的行会被跳过并在结果里计数；
  合并导入是幂等的——同一份文件重复导入不会产生重复记录。

## 配色方案
| 角色 | 浅色（随背景预设变化） | 深色（墨绿灰，非死黑） |
|---|---|---|
| 页面底色 | #E9F8F1 → #FCFFFD | #1A2521 → #121A17 |
| 卡片 | #FFFFFF | #202C27 |
| 主文字 | #123A2C | #E8F1EC |
| 次文字 | #7C9A8D | #98B1A6 |
| 空格子 | #F2F5F3 | #28352F |
| 强调色 | 用户所选 | #4ADE80（文字反白为 #0B1512） |

实现方式：18 个自定义主题属性（`attrs.xml`）+ `Base.Light` / `Theme.App.Light.*`（6 种强调色）
/ `Theme.App.Dark` 三套 style，所有布局与 drawable 只引用 `?attr/xxx`，没有一处硬编码颜色；
Activity 在 `setContentView` 前按偏好 `setTheme()`，所以"常驻深色"不依赖系统的 night 资源限定符，
Android 8.0 以上都能用，也不需要 AppCompat。

## 数据库结构（SQLite，`/data/data/com.doubao.habit/databases/habits.db`）
```sql
CREATE TABLE habits (
  _id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  created_day TEXT NOT NULL,     -- yyyy-MM-dd
  position INTEGER NOT NULL DEFAULT 0);

CREATE TABLE checkins (
  _id INTEGER PRIMARY KEY AUTOINCREMENT,
  habit_id INTEGER NOT NULL,     -- 外键指向 habits._id
  day TEXT NOT NULL,             -- yyyy-MM-dd，一个习惯一天最多一条
  UNIQUE(habit_id, day));

CREATE INDEX idx_checkins_habit_day ON checkins(habit_id, day);
```
删除习惯时会同时删掉它的所有 checkins（事务内完成）。
日期用 `TEXT` 存 `yyyy-MM-dd`，字符串比较即日期比较，范围查询走索引。

## 连续天数规则
今天已打卡 → 从今天往前数连续天数；今天还没打卡 → 从昨天往前数（当天未打卡不算断签，当天一打卡连击立刻续上）。

## 自己编译
```bash
export ANDROID_HOME=/path/to/android-sdk   # 需 platforms;android-34、build-tools;34.0.0
export JAVA_HOME=/path/to/jdk17
cd DailyHabit
./gradlew assembleRelease
```
APK 输出在 `app/build/outputs/apk/release/app-release.apk`。

## 签名
签名信息**不随仓库分发**：`keystore/dailyhabits.jks` 与 `keystore.properties` 均在 `.gitignore` 里，
仓库历史中也已清除（见 `git log --all --name-only`，不含任何 `.jks` / `.apk`）。

- **本地构建**：把 keystore 放回 `keystore/dailyhabits.jks`，并在根目录建 `keystore.properties`：

  ```properties
  storeFile=../keystore/dailyhabits.jks
  storePassword=<你的口令>
  keyAlias=dailyhabits
  keyPassword=<你的口令>
  ```

  没有这份配置时 `assembleRelease` 会产出 **unsigned** 包，而不是构建失败。
- **CI 构建**：在仓库 Secrets 里配置三项——`KEYSTORE_BASE64`（`base64 -w0 keystore/dailyhabits.jks` 的输出）、
  `KEYSTORE_PASSWORD`、`KEY_PASSWORD`（若 alias 不是 `dailyhabits`，再配 `KEY_ALIAS`）。
  workflow 会在 runner 的临时目录还原密钥，用完即随环境销毁。
- 同一个 keystore 才能覆盖升级（数据不丢）；证书 DN `CN=DailyHabit`，SHA-256 指纹
  `29f56edc…617a`，请自行离线备份 `.jks` 与口令——**一旦丢失，已安装用户无法再接收更新**。

## 产物
- 仓库**不追踪**任何 APK / AAB：`.gitignore` 已忽略 `*.apk`、`*.aab`、`*.apk.sha256`、`*.idsig`
- 交付物由 CI 产出：push 到 main 得到 artifact `android-arm64-apk`；打 `v*` 标签会创建 Release 并挂上 `android-arm64.apk`

## 源码结构
```
app/src/main/java/com/doubao/habit/
├── Db.java                  SQLiteOpenHelper + 全部读写逻辑（含 v1 数据迁移）
├── Backup.java              txt 备份的生成与解析（文案按当前语言）
├── Ui.java                  主题/配色/语言偏好、转场时长换算
├── MainActivity.java        习惯清单 / 新增 / 重命名 / 删除
├── HabitDetailActivity.java 单习惯详情（大按钮打卡）
├── SwipeUpLayout.java       可上滑的容器（详情页：上滑进全部记录）
├── SwipeDismissLayout.java  可下滑关闭的容器（全部记录/热力图页：下滑返回）
├── SwipeNavLayout.java      上下双向翻页容器（全部记录页：上滑进热力图、下滑回详情）
├── RippleView.java          待机涟漪（整屏绘制，7s 一圈）
├── ConfettiView.java        打卡彩旗动画（Canvas 自绘 110 片纸片）
├── SettingsActivity.java    设置（外观 / 语言 / 配色 / 备份）
├── HeatmapActivity.java     打卡热力图（最近 500 天网格）
├── HeatmapView.java         热力图自绘（72 列 × 7 行，Canvas 绘制）
└── HistoryActivity.java     全部记录（月历 / 全年 / 逐日列表，任意补卡）

app/src/main/res/
├── values/strings.xml       English（默认兜底）
├── values-zh/strings.xml    简体中文
└── values/{attrs,colors,themes,styles}.xml
```
