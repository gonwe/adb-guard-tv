#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ $# -lt 1 || -z "$1" ]]; then
  echo "用法：bash install.sh <电视IP[:端口]> [APK路径]" >&2
  exit 1
fi
TV=$1
[[ "$TV" == *:* ]] || TV="$TV:5555"
APK=${2:-dist/adb-guard.apk}
PKG=io.github.adbguard.tv
[[ -f "$APK" ]] || { echo '未找到 APK，请先执行 bash build.sh' >&2; exit 1; }
adb connect "$TV"
adb -s "$TV" shell getprop ro.product.model
adb -s "$TV" install -r "$APK"
adb -s "$TV" shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS
adb -s "$TV" shell am start -n "$PKG/.MainActivity"
echo '请在电视界面选择「开启自动恢复」，并允许系统的后台自启（如果有该设置）。'
