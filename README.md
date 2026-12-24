<div align="center">

# 小明 · Little Light

**A simple, beautiful daily planner with alarms that really ring.**
**简约好看的每日计划 App，闹钟到点真的会响。**

by **Pinganrufeng Studios** · 出品

[⬇️ Download the latest APK (1.3) · 下载最新版](../../raw/main/downloads/xiaoming-1.3.apk)

![Home, today and the evening review in English, and the home screen in Chinese](docs/screens.jpg)

</div>

---

## What it is · 这是什么

**English**

Little Light helps you plan your month, week and day, then look back each evening. It is purple and calm, with very little text, and finishing a task sets off a small burst of light.

- **Plan:** pick a month on a scrolling wheel, a week, or a day on a calendar.
- **Today:** see what's left for the day and tap a task when it's done.
- **Goals:** each monthly goal has a progress ring.
- **Evening review:** tick what you did, see your score and your streak.
- **Alarms:** set a bell on any task. The phone rings even when the app is closed, the screen is locked or the phone has restarted.
- **Repeating tasks, backup, home-screen widget, dark mode** and optional **Google sign-in** to keep your plans safe in the cloud.
- **English and 中文.** Works fully offline. Sign-in is optional, so it also works in China.

**中文**

小明帮你规划每月、每周和每天的事情，晚上再做一次复盘。界面是紫色的，简约安静，文字很少，完成任务时会有一点小光效。

- **计划：** 滚轮选月份，选周，或在日历上选某一天。
- **今天：** 点一下任务就完成，会闪出一点光。
- **目标：** 每个月目标都有进度环。
- **晚间复盘：** 勾选完成的事，看到分数和连续天数。
- **闹钟：** 任何任务都可以设闹钟。即使 App 关闭、锁屏或手机重启，到点也会响。
- **重复任务、备份、桌面小部件、深色模式**，以及可选的 **Google 账号登录**，把计划保存在云端。
- **中英双语。** 完全离线可用。登录是可选的，所以在中国也能正常使用。

## Install · 安装

1. Download the newest APK from the [downloads](downloads) folder (or use the button at the top).
   在 [downloads](downloads) 文件夹下载最新的 APK（或点最上面的下载按钮）。
2. Open the file on an Android phone (Android 8 or newer). If asked, allow "install from unknown sources".
   在安卓手机上打开（安卓 8 及以上）。如果提示，允许"安装未知来源应用"。
3. Open 小明 and follow the setup screen so alarms can ring.
   打开小明，按照设置页面开启权限，闹钟才能正常响。

Each new version installs over the old one and keeps your plans.
新版本可以直接覆盖安装，计划不会丢失。

Not supported: iPhone, and Huawei phones on HarmonyOS NEXT.
不支持：iPhone，以及鸿蒙 NEXT 系统的华为手机。

## Versions · 版本

| Version · 版本 | Date · 日期 | What's new · 更新 |
|---|---|---|
| 1.3 · [APK](../../raw/main/downloads/xiaoming-1.3.apk) · [code](../../tree/version/1.3) | 2026-12-16 | Dark and light mode · 深色和浅色模式 |
| 1.2 · [APK](../../raw/main/downloads/xiaoming-1.2.apk) · [code](../../tree/version/1.2) | 2026-12-16 | Sign in with Google to keep your plans in the cloud · 登录 Google 账号，云端保存计划 |
| 1.1 · [APK](../../raw/main/downloads/xiaoming-1.1.apk) · [code](../../tree/version/1.1) | 2026-12-15 | Backup, repeating tasks, a score chart and a home-screen widget · 备份、重复任务、分数图表和桌面小部件 |
| 1.0 · [APK](../../raw/main/downloads/xiaoming-1.0.apk) · [code](../../tree/version/1.0) | 2026-12-15 | The first Android app, with alarms that really ring · 第一个安卓版，闹钟真的会响 |

The full story of each version is in [CHANGELOG.md](CHANGELOG.md).
每个版本的详细说明见 [CHANGELOG.md](CHANGELOG.md)。

## How the code is organised · 代码结构

You only need this part if you want to look at the code. 想看代码的话，从这里开始。

| Path | What it does |
|---|---|
| `index-web.html` | The web version of the app (the whole interface in one file) |
| `prep.py` | Turns the web version into `assets/index.html` for Android |
| `assets/index.html` | The interface shown inside the Android app |
| `src/com/littlelight/xiaoming/` | Android code: alarms (`Alarms`, `AlarmReceiver`, `RingService`, `RingActivity`), restart handling (`BootReceiver`), widget (`WidgetProvider`), cloud sync (`Cloud`) |
| `res/` | Icons, alarm sounds, colours and the widget layout |
| `build.gradle`, `gbuild.sh` | Build the APK (from 1.2; 1.0 and 1.1 used `build.sh`) |

## Private files · 不公开的文件

Some files are deliberately **not** in this repository (see `.gitignore`):

- **The signing key (`xiaoming.jks`) and its password.** Android uses it to check that an update comes from the same developer. Anyone holding it could publish a fake update. It is kept offline by the developer.
- **`google-services.json`** and the Firebase keys in `Cloud.java` (replaced by `YOUR_…` placeholders). They connect the app to the studio's own Firebase project.

以下文件**故意没有**上传：签名密钥及其密码（防止别人冒充开发者发布假更新），以及 Firebase 配置文件和密钥（连接工作室自己的 Firebase 项目）。

To build it yourself you need your own Firebase project and your own signing key.

---

<div align="center">

Made with 💜 by **Pinganrufeng Studios**

</div>
