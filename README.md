# ADB 守护 / ADB Guard TV 0.1.0

独立 Android TV 应用，目标设备：小米 MiTV4-ANSM0（xmen / gxbaby / txl_xmen_t32x / 632），Android 6.0.1，固件 3352。代码仅使用 Android 原生 Java API，无第三方运行库。设置中明确开启后才自动运行。不接管 HOME，不修改系统分区，不获取 ROOT，不修改 ADB 授权密钥，不访问外部服务。

**状态：源码原型。** 纯 Java 恢复策略的 8 项测试已通过，Manifest XML 与脚本语法已检查；当前环境没有 Android SDK，尚未编译 APK，尚未在电视上验证。不要把本机端口可连接等同于局域网 ADB 已恢复。

## 1. 工作原理

- 接收 `BOOT_COMPLETED`，延迟 15 秒开始检测；前台服务运行期间接收动态 `SCREEN_ON` 广播，延迟 5 秒检测。
- 每次窗口最长约 3 分钟（受系统休眠及任务执行时间影响），检查间隔 20 秒，最多 3 次恢复尝试。正常监听则不切换。窗口结束后服务空闲等待亮屏，不持续轮询。
- 只检测 `127.0.0.1:5555`。若 `adb_enabled` 不为 1，尝试置 1；若值为 1 但端口未通，则尝试置 0，等待 3 秒，再置 1，等待 6 秒复查。此过程可能暂时切断现有 ADB。
- 手动测试不依赖自动恢复开启；正常时不强制切换。关闭自动恢复后不主动关闭当前系统 ADB。若正在执行 0→1 切换，服务会尝试完成恢复后退出。
- 前台通知保持可见，保留最近 12 条运行日志；没有无障碍服务、设备管理员权限或默认桌面权限。
- 仅允许 Android 6–10 启用，实际目标为 Android 6.0.1。厂商可能拦截自启、杀死服务或不响应 `adb_enabled` 切换；不承诺绕过这些限制。电视待机若没有发送 SCREEN_ON，唤醒检查不会触发。

## 2. 本地构建（Linux / CachyOS）

需要 JDK 17 或更新、zip、Android SDK Platform 35 和 Build Tools 35.0.0。不需要 Gradle 或 Android Studio 插件。

```bash
sudo pacman -S --needed jdk17-openjdk zip android-tools
```

已有 Android Studio 的 SDK：

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-35' 'build-tools;35.0.0'
bash test.sh
bash build.sh
```

若没有 SDK，请从 https://developer.android.com/studio#command-line-tools-only 下载官方 Linux 命令行工具并按 https://developer.android.com/tools/sdkmanager 安装到 SDK 的 `cmdline-tools/latest` 目录。运行 `sdkmanager --licenses` 接受许可证，再安装上述平台和构建工具。使用 fish 的用户可以直接 `bash` 进入 Bash 后执行上述 export 命令，或设置 `set -gx ANDROID_HOME $HOME/Android/Sdk`。

构建输出 `dist/adb-guard.apk`，脚本会验证 APK 签名。签名密钥自动生成于 `.signing/guard.jks`；请保留，不要上传。如果更换签名，不能直接覆盖安装。可用 `ADB_GUARD_KEYSTORE` 和 `ADB_GUARD_KEYPASS` 指定自有 JKS 密钥（别名 adbguard）。本地默认密码 android 只适合此测试项目。

## 3. 不想装 SDK：GitHub Actions

将整个项目（含 `.github/workflows/build.yml`）上传到自己的 GitHub 仓库，默认分支 main。Actions -> Build Android APK -> Run workflow（或 push 到 main 自动触发）。成功后从 Artifacts 下载 `adb-guard-apk` 并解压。此工作流尚未实际执行；每次 CI 构建默认生成临时密钥，升级需使用同一签名或先卸载旧版。不要上传 `.signing` 或私钥。

## 4. 安装与授权

先确认电视原厂设置中已经开启 ADB，电脑已经授权连接。建议保留电视遥控器，且先确认没有其他自动化程序同时控制 ADB。

```bash
bash install.sh 192.168.0.174:5555
```

或对已构建 APK 执行：

```bash
adb connect 192.168.0.174:5555
adb -s 192.168.0.174:5555 install -r dist/adb-guard.apk
adb -s 192.168.0.174:5555 shell pm grant io.github.adbguard.tv android.permission.WRITE_SECURE_SETTINGS
adb -s 192.168.0.174:5555 shell am start -n io.github.adbguard.tv/.MainActivity
```

使用遥控器选择「开启自动恢复」。初次必须打开应用，若固件有后台自启管理，允许本应用启动。授权失败时不要继续测试，先核对权限输出；应用不会试图绕过系统授权。

## 5. 验证

手动测试应显示本机端口可连接。如果当前已经可连接，不会关闭 ADB。

```bash
adb -s 192.168.0.174:5555 shell dumpsys package io.github.adbguard.tv | grep WRITE_SECURE_SETTINGS
adb -s 192.168.0.174:5555 logcat -d -s AdbGuard:I
adb -s 192.168.0.174:5555 reboot
```

开机后用电脑检查（最多约 4 分钟）：

```bash
for i in $(seq 1 48); do
  if nc -z -w 2 192.168.0.174 5555; then
    adb connect 192.168.0.174:5555
    adb -s 192.168.0.174:5555 shell id && break
  fi
  sleep 5
done
```

再测试断电冷启动与待机唤醒。若无法连接，使用遥控器打开 ADB 守护，查看界面日志；必要时进入原厂设置手动关闭再开启 ADB。若日志显示未收到开机广播，说明自启路径可能被固件限制；若已尝试 3 次仍失败，说明切换开关不一定能恢复 TCP 监听。不要反复盲目切换。

## 6. 关闭与卸载

应用内选择「关闭自动恢复」。也可以通过原厂应用管理强行停止或卸载。强行停止应用后系统通常不会再发开机广播，直到再次手动打开。若 ADB 已连接：

```bash
adb -s 192.168.0.174:5555 uninstall io.github.adbguard.tv
```

卸载不自动关闭原厂 ADB 开关。如不需要远程管理，请手动关闭原厂调试。不要将 5555 映射到公网，保留原厂授权确认（`ro.adb.secure=1`），仅允许可信局域网访问。

## 7. 参考

设计依据：用户设备实际 `getprop` 输出，以及同系列端口异常的公开经验（https://github.com/pengchujin/aerial-tv/blob/main/docs/ARCHITECTURE.md）。本项目独立编写，不安装或依赖任何第三方桌面，也未复制其源码。


## v0.2.0 自启辅助

本版本记录所有收到的 BOOT_COMPLETED（包括自动恢复未开启时），并增加可选的“ADB 守护自启辅助”无障碍服务。请先授权 WRITE_SECURE_SETTINGS 并在应用中开启自动恢复，再在系统无障碍设置中手动启用该服务。它不请求屏幕内容、不处理界面事件，只在系统绑定时启动已有守护服务。若系统不提供无障碍设置，请保留现有服务配置并谨慎操作。关闭自动恢复后，辅助服务不会启动恢复流程；亦可在系统设置中禁用辅助服务。原厂桌面不受影响。每次 CI 构建可能产生不同签名，旧版本可能需要卸载后重新安装并授权。
