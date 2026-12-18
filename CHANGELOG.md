# Changelog · 更新记录

All versions of 小明 / Little Light, newest first. Each version's code is on its own branch (`version/1.0` … `version/1.3`) and its APK is in the [downloads](downloads) folder.

所有版本，最新的在最上面。每个版本的代码在对应的分支上，APK 在 downloads 文件夹里。

## 1.3 · 2026-12-16
**Dark and light mode · 深色 / 浅色模式**
- New ⚙️ Settings → 外观 / Appearance with three choices: 跟随系统 / System (default), 浅色 / Light and 深色 / Dark.
- Dark mode is deep purple with glowing lights; the phone's status bar and navigation bar change to match.
- Studio credit: "Made by / 出品 Pinganrufeng Studios" on the welcome screen and at the bottom of Settings.
- `prep.py` now turns modern CSS colour functions into rules that older Android WebViews understand, so both themes work on older Chinese phones.
- Installs over 1.2 and keeps all plans and the Google sign-in.

## 1.2 · 2026-12-16
**Google sign-in and cloud sync · Google 账号登录与云同步**
- Optional "Sign in with Google" in ⚙️ Settings → Account. Plans upload to the user's own Firebase (Firestore) space and every change saves automatically a second or two later.
- Sync works both ways, deletions included. On a new phone, signing in brings everything back.
- Settings shows the name, email and last sync time, with Sync now and Sign out.
- Signing in stays optional: without it the app works fully offline as before (important for users in China, where Google is blocked).
- The build moved from a hand-made script (`build.sh`) to Gradle (`build.gradle`, `gbuild.sh`).
- New `Cloud.java` talks to Firebase over plain HTTPS.

## 1.1 · 2026-12-15
**Five improvements · 五项改进**
1. **Backup · 备份:** export everything to one file and import it again after a reinstall or on a new phone.
2. **Repeating tasks · 重复任务:** a task can repeat every day or on chosen weekdays, with a small 每天 tag. Its alarm repeats too, and stays quiet on days the task is already done.
3. **Alarms open the right screen:** the 21:00 alarm has 开始复盘 (Start review) as its main button and opens the review directly.
4. **Progress over time:** a chart of the last days' review scores.
5. **Home-screen widget · 桌面小部件:** shows today's tasks and progress (`WidgetProvider.java`).
- Signed with the same key as 1.0, so it installs over 1.0 without losing plans.

## 1.0 · 2026-12-15
**First Android app · 第一个安卓版本**
- 小明 / Little Light becomes a real Android app (APK, 558 KB, Android 8 and newer) with its own glowing-orb icon.
- Everything from the web version: English / 中文 welcome, month wheel, week picker, day calendar, task editor, Today, Goals, evening review with score and streak, decorative background.
- Alarms that ring even when the app is closed, the screen is locked or the phone has restarted, with Stop and Snooze (5 or 10 minutes).
- Three built-in alarm sounds: Little Light Chime, Morning Glow, Gentle Pulse.
- Daily reminders at 08:00 设定今天的计划 and 21:00 晚间复盘, each can be switched on or off and moved.
- Works fully offline, no account, no Google services, all data stays on the phone.

## Before 1.0 · Web version · 网页版
- Built first as a single interactive web page: purple design, glowing light, sparkles, very little text.
- An offline `Little Light.html` file was made for friends in China, where claude.ai links don't open.
- Added a soft decorative background and calendar reminders (`.ics`) at a friend's request.
