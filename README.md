# 手势回放

一个需要用户明确授权的 Android 手势录制与回放示例。应用通过悬浮窗捕获单指手势，录制后立即用 Android 无障碍手势 API 转发到当前屏幕；之后也可以从悬浮控制条重放已保存的手势。

## 使用

1. 使用 Android Studio 打开仓库并构建 `app`，或从 GitHub Actions 下载 `gesture-replay-debug-apk` 工件。
2. 安装 APK 后，分别授予悬浮窗权限和“手势回放辅助服务”的无障碍权限。
3. 点击“显示悬浮控制条”，再点击“录制手势”开始。录制界面会持续显示“录制中”提示；点击右上角结束。
4. 录制时手势会先被应用捕获，再转发给当前屏幕。使用悬浮控制条的“执行已录制手势”可按顺序回放。

应用不会录制屏幕视频，也不支持多指手势。手势数据仅保存在应用本地；回放受 Android 系统、当前应用和安全屏幕限制。

## 构建

需要 JDK 17、Gradle 8.9 和 Android SDK Platform 35：

```sh
gradle assembleDebug
```

APK 输出位置：`app/build/outputs/apk/debug/app-debug.apk`。
