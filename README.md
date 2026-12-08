# ADB Guard TV

[English](#adb-guard-tv) | [简体中文](#简体中文)

Maintainer: [gonwe](https://github.com/gonwe) · [Project standards](https://github.com/gonwe/gonwe/blob/main/PROJECT_STANDARDS.md)

[![Build Android APK](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml/badge.svg)](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

A lightweight Android TV utility that automatically attempts to restore network ADB after boot, designed for Xiaomi TVs where TCP port 5555 becomes unavailable during startup.

No root, launcher replacement, third-party runtime libraries or external servers.

## Features and compatibility

- Boot broadcast, optional accessibility service binding, screen-on and app-open checks.
- Limited retries based on localhost TCP port 5555 and the global ADB setting.
- Remote-friendly Chinese UI, manual recovery and recent logs.
- The optional accessibility helper does not read screen content, simulate input or replace HOME.

Tested on MiTV4-ANSM0 (xmen / gxbaby, board txl_xmen_t32x / 632), Android 6.0.1 (API 23), firmware 22.10.20.3352. Version 0.2.0 passed manual recovery and one unattended ADB reboot test. Full power-off cold boot, long standby wake-up and other models are not yet verified. The app permits Android 6–10 (API 23–29); manufacturer restrictions may prevent recovery.

## Download and install

Download the `adb-guard-apk` artifact from a successful [GitHub Actions build](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml) and extract `adb-guard.apk`. Artifacts may require login and expire. Without signing secrets, CI generates a temporary signing key, so builds may not upgrade each other. For stable upgrades, configure both `ADB_GUARD_KEYSTORE_B64` (base64 of a JKS with alias `adbguard`) and `ADB_GUARD_KEYPASS` (the store and key password) as repository Actions secrets. Back up the key offline and never commit it. Use the same existing installation key if available; otherwise one reinstall is required.

Enable and authorize ADB using the TV's original settings first. Replace the example IP with your TV's address. Commands use Bash.

```bash
TV=192.168.1.100:5555
adb connect "$TV"
adb -s "$TV" install -r adb-guard.apk
adb -s "$TV" shell pm grant io.github.adbguard.tv android.permission.WRITE_SECURE_SETTINGS
adb -s "$TV" shell am start -n io.github.adbguard.tv/.MainActivity
```

On the TV, select **开启自动恢复** (Enable automatic recovery). Allow background startup if the firmware provides that setting. If installation fails with a signature mismatch, uninstall only this app after accepting that its settings will be erased, then install and configure again.

## Optional accessibility startup helper

If the boot broadcast is unreliable, explicitly enable the helper in accessibility settings. Some Xiaomi TVs hide this page; the following command appends the helper without replacing existing services.

```bash
adb -s "$TV" shell '
OLD=$(settings get secure enabled_accessibility_services)
NEW=io.github.adbguard.tv/io.github.adbguard.tv.GuardAccessibilityService
case ":$OLD:" in
  *":$NEW:"*) ;;
  *) case "$OLD" in
       null|"") settings put secure enabled_accessibility_services "$NEW" ;;
       *) settings put secure enabled_accessibility_services "$OLD:$NEW" ;;
     esac ;;
esac
settings put secure accessibility_enabled 1
settings get secure enabled_accessibility_services
'
```

Automatic recovery must also be enabled in the app. Check for the helper binding log with `adb -s "$TV" logcat -d -s AdbGuard:I`. A saved setting alone does not guarantee the system will bind it after reboot.

## How it works

After boot/helper binding, checks start after about 15 seconds (about 5 seconds for screen-on). The service checks localhost port 5555 and `Settings.Global.ADB_ENABLED`. If disabled, it attempts to enable ADB; if enabled but the port is unavailable, it attempts to toggle the setting off, wait three seconds, and turn it back on. It waits six seconds before checking again.

Each recovery window lasts up to about three minutes, checks roughly every 20 seconds, and permits up to three recovery attempts. It then waits for the next trigger. The last 12 log entries are retained. Disabling recovery does not turn off the TV's own ADB setting.

## Verify and troubleshoot

```bash
adb -s "$TV" logcat -d -s AdbGuard:I
adb -s "$TV" reboot
```

Do not open the app or change TV debugging settings during the reboot test. Once the network is back, run `adb connect "$TV"` and `adb -s "$TV" shell id`. Observe for a few more minutes: ADB may initially be available and then disappear during startup.

Check the automatic recovery setting, granted permission, boot logs, helper binding, TV IP, LAN isolation and ADB authorization if recovery fails. Localhost reachability alone does not prove LAN connectivity. Keep the remote control available for manual recovery.

## Build from source

Requires JDK 17, zip, Android SDK Platform 35 and Build Tools 35.0.0. No Gradle required.

```bash
git clone https://github.com/gonwe/adb-guard-tv.git
cd adb-guard-tv
export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-35' 'build-tools;35.0.0'
bash test.sh
bash build.sh
```

Output: `dist/adb-guard.apk`. Install using `bash install.sh 192.168.1.100:5555` with your own TV IP. Keep the local signing key at `.signing/guard.jks` private. Custom JKS keys (alias adbguard) can be supplied using `ADB_GUARD_KEYSTORE` and `ADB_GUARD_KEYPASS`. CI runs policy tests, builds and verifies signing.

## Disable, uninstall and security

Select **关闭自动恢复** (Disable automatic recovery), disable the optional accessibility helper in system settings if available, or uninstall the app:

```bash
adb -s "$TV" uninstall io.github.adbguard.tv
```

Uninstalling does not disable native ADB. Turn off debugging in the TV settings when no longer needed. Use only your own devices on trusted networks, retain native ADB authorization and never expose TCP 5555 to the public internet. Recovery may briefly disconnect ADB and is not guaranteed on every firmware.

Report issues with model, Android version, firmware and relevant logs; omit serial numbers, MAC addresses and private keys.

## License

[MIT](LICENSE). Independently implemented using Java and Android APIs. The [Aerial TV project](https://github.com/pengchujin/aerial-tv) provides public discussion of similar issues; this application does not install or depend on it.

## 简体中文

[![Build Android APK](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml/badge.svg)](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-6.0%2B-green.svg)](#兼容性)

一个轻量、独立的 Android TV ADB 开机恢复工具。针对部分小米电视重启后调试开关仍开启、但 TCP 5555 无法连接的问题，自动检测并尝试恢复网络 ADB。

**无需 ROOT、无需替换原厂桌面、不依赖第三方桌面或运行库、不连接外部服务器。**

作者与维护者：[gonwe](https://github.com/gonwe) · [问题反馈](https://github.com/gonwe/adb-guard-tv/issues)

## 功能

- 开机广播触发恢复检查；可选无障碍服务作为系统绑定的第二启动入口。
- 前台守护服务支持亮屏检查，打开应用时也可触发检查。
- 检测本机 TCP 5555 端口及 ADB 开关状态，异常时有限重试，正常时不主动重启 ADB。
- 中文电视界面，支持遥控器操作、手动恢复及最近运行日志。
- 不读取无障碍窗口内容，不执行界面操作，不接管 HOME，不修改系统分区或 ADB 授权密钥。

## 兼容性

| 项目 | 实测信息 |
| --- | --- |
| 电视型号 | MiTV4-ANSM0 |
| 设备代号 / 平台 | xmen / gxbaby |
| 主板平台 / ID | txl_xmen_t32x / 632 |
| Android | 6.0.1（API 23） |
| 固件 | 22.10.20.3352 |
| 真机验证版本 | v0.2.0（v0.2.1 仅更新作者信息与文档） |
| 手动恢复 | 已通过 |
| ADB reboot 后自动恢复 | 已通过一次真机测试 |
| 完全断电冷启动 / 长期待机唤醒 | 尚未完成验证 |

应用设置允许 Android 6–10（API 23–29）启用，其他电视及固件尚未验证。Android 版本符合要求并不代表厂商一定允许自启或恢复网络 ADB。

## 下载

在 [GitHub Actions](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml) 中打开最近一次成功的 **Build Android APK**，下载 Artifacts 中的 `adb-guard-apk`，解压得到 `adb-guard.apk`。

GitHub Actions 产物可能需要登录，且有保留期限。当前 CI 每次默认生成测试签名，**不同构建之间可能不能覆盖安装**。请勿将测试签名当成正式发布签名。

## 安装与授权

准备电脑端 ADB，先在电视原厂设置中开启调试，并按电视提示授权电脑。以下 IP 为示例，替换成自己的电视地址；命令使用 Bash。

```bash
TV=192.168.1.100:5555
adb connect "$TV"
adb -s "$TV" install -r adb-guard.apk
adb -s "$TV" shell pm grant io.github.adbguard.tv android.permission.WRITE_SECURE_SETTINGS
adb -s "$TV" shell am start -n io.github.adbguard.tv/.MainActivity
```

若覆盖安装出现 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`，说明签名不同。确认愿意清除旧版配置后，可先卸载旧版，再重新安装、授权和配置。不要直接卸载其他应用。

打开「ADB 守护」，确认授权成功，选择「开启自动恢复」。若原厂系统提供后台自启管理，允许本应用启动。首次配置建议保留电视遥控器。

## 可选：无障碍自启辅助

如果开机广播无法可靠启动守护，推荐启用「ADB 守护自启辅助」。部分小米电视没有原生无障碍设置页面，可在用户明确同意后通过下面的命令配置。它仅用于系统绑定时启动已启用的守护程序，不读取屏幕或模拟点击。

脚本会保留原有服务列表，并避免重复添加。

```bash
adb -s "$TV" shell '
OLD=$(settings get secure enabled_accessibility_services)
NEW=io.github.adbguard.tv/io.github.adbguard.tv.GuardAccessibilityService
case ":$OLD:" in
  *":$NEW:"*) ;;
  *) case "$OLD" in
       null|"") settings put secure enabled_accessibility_services "$NEW" ;;
       *) settings put secure enabled_accessibility_services "$OLD:$NEW" ;;
     esac ;;
esac
settings put secure accessibility_enabled 1
settings get secure enabled_accessibility_services
'
```

仍需在应用中开启自动恢复。可通过 `adb -s "$TV" logcat -d -s AdbGuard:I` 检查是否出现「系统已绑定自启辅助」。配置存在不等于开机后一定绑定成功。

## 工作原理

1. 开机广播或无障碍服务绑定后，守护服务延迟约 15 秒开始检查；亮屏触发则延迟约 5 秒。
2. 检测 `127.0.0.1:5555` 与 `Settings.Global.ADB_ENABLED`。
3. 当 ADB 开关关闭时尝试开启；若开关已打开而端口异常，尝试关闭、等待 3 秒并重新开启，再等待 6 秒复查。
4. 每个检查窗口最长约 3 分钟，检查间隔约 20 秒，最多 3 次恢复尝试。窗口结束后等待下一次触发，不持续高频轮询。
5. 保留最近 12 条日志。关闭自动恢复不会主动关闭原厂 ADB。

检查本机端口并不等同于局域网连接成功，实际效果应以电脑端 ADB 连接为准。

## 验证与排查

```bash
adb -s "$TV" logcat -d -s AdbGuard:I
adb -s "$TV" reboot
```

电视重启后保持遥控器可用，不手动打开守护或调试设置，待网络恢复后执行 `adb connect "$TV"` 和 `adb -s "$TV" shell id`。实测固件在启动阶段可能先打开 ADB、随后关闭，再由守护恢复，建议在首次连接后继续观察数分钟。

| 现象 | 排查方法 |
| --- | --- |
| 手动恢复成功，开机失败 | 检查自动恢复开关、开机广播日志及自启辅助绑定 |
| 缺少授权 | 重新检查 WRITE_SECURE_SETTINGS 授权 |
| 本机 5555 正常，但电脑连不上 | 检查 IP、DHCP 地址变化、局域网隔离及 ADB 授权 |
| 三次恢复仍失败 | 固件可能不支持该恢复方式；用遥控器恢复原厂调试设置 |

反馈问题时请附电视型号、Android 版本、固件版本与相关日志，**不要上传序列号、MAC 地址、ADB 私钥或其他私人信息**。

## 本地构建

依赖 JDK 17、zip、Android SDK Platform 35、Build Tools 35.0.0。不需要 Gradle 或完整 Android Studio。

```bash
git clone https://github.com/gonwe/adb-guard-tv.git
cd adb-guard-tv
export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-35' 'build-tools;35.0.0'
bash test.sh
bash build.sh
```

SDK 安装见 [Android 官方文档](https://developer.android.com/tools/sdkmanager)。如有需要，先阅读并接受 SDK 许可证。

产物位于 `dist/adb-guard.apk`。可运行 `bash install.sh 192.168.1.100:5555`，替换为实际设备地址。默认本地签名存放于 `.signing/guard.jks`，请妥善保管，不要提交到仓库。可通过 `ADB_GUARD_KEYSTORE` 与 `ADB_GUARD_KEYPASS` 使用自有 JKS 密钥（别名 adbguard）。

GitHub Actions 支持 push 到 main 或手动触发构建，并运行恢复策略单元测试、编译及签名校验。

## 停用与卸载

在应用内选择「关闭自动恢复」。如启用了自启辅助，可在原生无障碍设置中禁用该服务（如有），或卸载应用。卸载不会主动关闭原厂 ADB；如不再需要网络调试，请手动关闭原厂设置中的调试开关。

```bash
adb -s "$TV" uninstall io.github.adbguard.tv
```

**安全提示：** 只在自己的设备和可信局域网内使用，保留原厂 ADB 授权机制，不要将 TCP 5555 映射到公网。恢复过程可能短暂中断 ADB。厂商固件差异可能导致恢复失败，应用不保证所有设备适用。

## 贡献与许可证

欢迎提交 Issue 或 Pull Request，尤其欢迎附带型号与固件信息的兼容性反馈。

本项目使用原生 Java 和 Android API 独立实现。参考同类问题的公开技术讨论：[Aerial TV 项目](https://github.com/pengchujin/aerial-tv)，但不安装、不依赖其应用或代码。

作者：[gonwe](https://github.com/gonwe)。本项目以 [MIT License](LICENSE) 开源。

### CI 签名与网络安全

默认 CI 使用临时签名。为持续升级，可在仓库 Actions secrets 中同时配置 `ADB_GUARD_KEYSTORE_B64` 与 `ADB_GUARD_KEYPASS`，证书别名须为 `adbguard`，密钥与证书库使用相同密码；不应提交证书文件或公开密码。若签名与已安装版本不同，需先卸载本应用后重新配置。构建完成不代表已完成真机测试。

网络 ADB 仅应在受信任的局域网使用；禁止将 5555 端口映射到互联网，使用后可关闭自动恢复并关闭调试功能。不同电视固件可能限制恢复行为。
