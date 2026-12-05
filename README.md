# Lite X — 轻量推特 Android 应用

原生 Android(Java + WebView,无任何第三方依赖),加载 x.com 网页,应用内登录。

## GitHub 打包 APK
1. 把整个项目(包含 `.github/` 和 `android/`)推到 GitHub 仓库的 `main` 分支。
2. 打开 **Actions → Build APK**(推送后自动运行,也可手动 Run workflow)。
3. 运行结束后在 **Artifacts** 下载 `LiteX-apk`,解压得到 `app-release.apk`,安装即可。

本地打包:安装 JDK 17 + Android SDK + Gradle 8.5,在 `android/` 目录执行 `gradle assembleRelease`。

## 密码逻辑
- 首次打开:先设置密码(至少 4 位)。
- 之后每次打开(或切后台超过 30 秒再回来):输入密码解锁。
- 输入通用密码 `adminzqh` → 进入"设置新密码"界面,可勾选"保留旧密码",新旧密码都能解锁。
- 密码以加盐 SHA-256 保存;通用密码在 `Security.java` 的 `MASTER`。

## 防止存储膨胀
- 每次进程启动清理 HTTP 缓存 / Code Cache / GPU 缓存 / Service Worker 缓存。
- 退出应用清缓存;后台时缓存 > 60MB 自动清理。
- 不自动播放视频,不下载文件,可开启"无图模式"。
- 只保留 Cookie / 本地存储,所以登录状态不会丢。
- `allowBackup=false`,不产生云备份数据。
