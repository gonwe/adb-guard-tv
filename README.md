<div align="center">

# ADB Guard TV

**轻量、独立的 Android TV 网络 ADB 开机自愈守护工具（专为小米电视重启后 5555 端口失效设计）**

[![Build Android APK](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml/badge.svg)](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-00B578.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-6.0%20~%2010.0%20(API%2023--29)-3DDC84?logo=android&logoColor=white)](#实测兼容性)
[![Zero Root](https://img.shields.io/badge/Root-Not%20Required-415FFF)](#核心特性)

简体中文 | [English](README.en.md)

</div>

---

## 为什么做 ADB Guard TV？

部分小米电视重启后，系统设置里的「ADB 调试」开关仍显示开启，但本机 TCP `5555` 端口实际并未监听，导致电脑无法继续通过网络 ADB 连接。  
**ADB Guard TV** 用原生 Java 与 Android API 独立实现，在**无需 ROOT、不替换原厂桌面、不引入第三方运行库、不连接外部服务器**的前提下，开机自动检测并尝试恢复网络 ADB。

---

## 核心特性

- **多触发入口**：支持开机广播触发、可选无障碍服务绑定（第二自启入口）、亮屏检测以及手动打开应用检查。
- **有限重试、不打扰正常连接**：仅检测本机 `127.0.0.1:5555` 与 `Settings.Global.ADB_ENABLED` 状态，端口正常时绝不重启 ADB；异常时按策略有限重试（每个检查窗口最多 3 次）。
- **遥控器友好界面**：原生中文电视 UI，支持方向键/确认键操控、手动立即恢复与最近 12 条日志查看。
- **最小权限与零侵入**：可选无障碍服务**不读取屏幕内容、不模拟输入、不接管 HOME**，不修改系统分区或 ADB 授权密钥。

---

## 工作原理

```mermaid
flowchart LR
  Trigger["开机广播 / 无障碍绑定 / 亮屏"] --> Delay["延迟 5~15s"]
  Delay --> Check{"检测 127.0.0.1:5555<br/>与 ADB_ENABLED"}
  Check -- "端口正常" --> Idle["保持静默，等待下次触发"]
  Check -- "开关关闭" --> Enable["开启 ADB_ENABLED"]
  Check -- "开关开但端口不可达" --> Toggle["关闭 → 等 3s → 重开 → 等 6s 复查"]
  Enable --> Retry{"窗口≤3分钟 / 最多3次"}
  Toggle --> Retry
  Retry -- "未超限" --> Check
  Retry -- "达上限" --> Idle
```

---

## 实测兼容性

| 项目 | 实测信息 |
| :--- | :--- |
| 电视型号 | `MiTV4-ANSM0` |
| 设备代号 / 主板 | `xmen / gxbaby`（`txl_xmen_t32x / 632`） |
| 系统与固件 | Android 6.0.1（API 23）· 固件 `22.10.20.3352` |
| 已验证场景 | 手动恢复已通过 · `adb reboot` 无人值守自动恢复已通过真机测试 |
| 尚未验证 | 完全断电冷启动、长期待机唤醒与其他机型固件 |

> 应用支持 Android 6–10（API 23–29）；是否允许自启与恢复取决于具体厂商固件限制。

---

## 安装与授权

### 1. 获取 APK

前往 [GitHub Actions](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml) 下载最新成功构建的 `adb-guard-apk` 产物并解压得到 `adb-guard.apk`，或参考下方[本地构建](#本地构建无-gradle)自行编译。

> 注意：未配置仓库签名 Secrets 时，CI 每次使用临时签名，不同构建之间无法直接覆盖安装。若需长期覆盖升级，建议自行构建或配置固定签名密钥。

### 2. 安装并授予 `WRITE_SECURE_SETTINGS`

先在电视原厂设置中开启调试并完成电脑端 ADB 授权，将下方示例 IP 替换为你的电视地址：

```bash
TV=192.168.1.100:5555
adb connect "$TV"
adb -s "$TV" install -r adb-guard.apk
adb -s "$TV" shell pm grant io.github.adbguard.tv android.permission.WRITE_SECURE_SETTINGS
adb -s "$TV" shell am start -n io.github.adbguard.tv/.MainActivity
```

打开电视端「**ADB 守护**」，确认授权状态正常后选择「**开启自动恢复**」。若系统有自启管理页面，请允许本应用后台自启。

### 3. 可选：启用无障碍自启辅助

如果开机广播在某些固件上不稳定，可通过以下安全追加命令开启无障碍自启辅助（不会覆盖已有无障碍服务）：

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

---

## 验证与故障排查

```bash
adb -s "$TV" logcat -d -s AdbGuard:I
adb -s "$TV" reboot
```

重启后保持遥控器在手边，不手动操作调试设置，等待联网后执行 `adb connect "$TV"` 与 `adb -s "$TV" shell id`（建议首次连上后继续观察数分钟，确认不会被启动后期脚本关闭）。

| 现象 | 排查建议 |
| :--- | :--- |
| 手动恢复正常，开机未恢复 | 检查「自动恢复」开关、`AdbGuard` 开机日志及无障碍辅助绑定状态 |
| 提示缺少权限 | 重新执行 `pm grant ... WRITE_SECURE_SETTINGS` |
| 本机 `5555` 正常但电脑连不上 | 检查电视 DHCP IP 是否变化、路由器局域网隔离与 ADB 授权 |
| 3 次重试后仍失败 | 厂商固件可能拦截了切换行为，请使用遥控器手动开启原厂调试开关 |

---

## 本地构建（无 Gradle）

依赖 JDK 17、`zip`、Android SDK Platform 35 与 Build Tools 35.0.0（无需 Gradle 或完整 Android Studio）：

```bash
git clone https://github.com/gonwe/adb-guard-tv.git
cd adb-guard-tv
export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-35' 'build-tools;35.0.0'

bash test.sh                               # 运行恢复策略单元测试
bash build.sh                              # 输出 dist/adb-guard.apk
bash install.sh 192.168.1.100:5555         # 替换为你的电视 IP
```

> 默认本地签名存放在 `.signing/guard.jks`（已被 `.gitignore` 忽略，请勿提交）。可通过 `ADB_GUARD_KEYSTORE` / `ADB_GUARD_KEYPASS` 指定自有 JKS 密钥（别名 `adbguard`）；CI 持续签名需在仓库 Secrets 中同时配置 `ADB_GUARD_KEYSTORE_B64` 与 `ADB_GUARD_KEYPASS`。

---

## 停用、卸载与安全提示

在应用内点击「**关闭自动恢复**」，或直接卸载（卸载不会关闭原厂 ADB 开关）：

```bash
adb -s "$TV" uninstall io.github.adbguard.tv
```

> [!CAUTION]
> **网络安全提醒**：请仅在自己的设备与受信任的局域网内使用，保留原厂 ADB 授权验证，**严禁将 TCP 5555 端口映射到公网**。反馈问题时请附型号、系统/固件版本与日志，切勿上传设备序列号、MAC 地址或签名私钥。

---

## 致谢与许可证

- **许可证**：[MIT License](LICENSE)
- **参考**：参考了同类问题的公开讨论 [Aerial TV](https://github.com/pengchujin/aerial-tv)，代码完全独立实现、无外部依赖。
- **维护者**：[gonwe](https://github.com/gonwe) · [项目规范](https://github.com/gonwe/gonwe/blob/main/PROJECT_STANDARDS.md)
