<div align="center">

# ADB Guard TV

**A lightweight, standalone Android TV utility that automatically attempts to restore network ADB (TCP 5555) after boot.**

[![Build Android APK](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml/badge.svg)](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-00B578.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-6.0%20~%2010.0%20(API%2023--29)-3DDC84?logo=android&logoColor=white)](#compatibility)
[![Zero Root](https://img.shields.io/badge/Root-Not%20Required-415FFF)](#features)

[简体中文](README.md) | English

</div>

---

## Overview

**ADB Guard TV** addresses an issue on certain Xiaomi TVs where the ADB debugging toggle remains enabled after reboot while TCP port `5555` becomes unreachable. Built purely with Java and Android APIs — **no root, no launcher replacement, no third-party runtime libraries, and no external servers**.

---

## Features

- Boot broadcast trigger, optional accessibility service binding as a secondary startup hook, screen-on checks, and manual recovery UI.
- Bounded retries checking localhost TCP `5555` and `Settings.Global.ADB_ENABLED` (up to 3 attempts within a 3-minute window; never restarts ADB when already healthy).
- D-pad / TV remote friendly Chinese UI with manual recovery button and last 12 log entries.
- The optional accessibility helper **does not** read screen content, simulate input, or replace `HOME`.

---

## Compatibility

Tested on **MiTV4-ANSM0** (`xmen / gxbaby`, board `txl_xmen_t32x / 632`, Android 6.0.1 / API 23, firmware `22.10.20.3352`): manual recovery and unattended `adb reboot` recovery passed. Cold power-off boot, long standby wake-up, and other models are not yet verified. Targets Android 6–10 (API 23–29); firmware restrictions may apply.

---

## Install & Grant Permission

Download `adb-guard-apk` from [GitHub Actions](https://github.com/gonwe/adb-guard-tv/actions/workflows/build.yml) (or build from source below). Enable ADB on the TV first, then replace the example IP with your TV's address:

```bash
TV=192.168.1.100:5555
adb connect "$TV"
adb -s "$TV" install -r adb-guard.apk
adb -s "$TV" shell pm grant io.github.adbguard.tv android.permission.WRITE_SECURE_SETTINGS
adb -s "$TV" shell am start -n io.github.adbguard.tv/.MainActivity
```

Open **ADB 守护** on the TV and select **开启自动恢复** (Enable automatic recovery).

<details>
<summary><b>Optional: enable accessibility startup helper via ADB</b></summary>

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

</details>

---

## Build from Source (No Gradle)

Requires JDK 17, `zip`, Android SDK Platform 35, and Build Tools 35.0.0:

```bash
git clone https://github.com/gonwe/adb-guard-tv.git
cd adb-guard-tv
export ANDROID_HOME="$HOME/Android/Sdk"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-35' 'build-tools;35.0.0'
bash test.sh
bash build.sh
bash install.sh 192.168.1.100:5555
```

Keep `.signing/guard.jks` private. For consistent CI signing across upgrades, set both `ADB_GUARD_KEYSTORE_B64` (alias `adbguard`) and `ADB_GUARD_KEYPASS` in repository Actions secrets.

---

## Security & Uninstall

```bash
adb -s "$TV" uninstall io.github.adbguard.tv
```

Use only on your own devices within trusted LANs, keep native ADB authorization enabled, and **never expose TCP port 5555 to the public internet**.

---

## License

[MIT License](LICENSE) · Maintainer: [gonwe](https://github.com/gonwe) · [Project standards](https://github.com/gonwe/gonwe/blob/main/PROJECT_STANDARDS.md)
