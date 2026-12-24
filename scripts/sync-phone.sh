#!/bin/bash
# 同步 Mac 侧 phone/ 配置与脚本到手机 ~/ai/ 与 ~/.termux/boot/
set -eu
cd "$(dirname "$0")/.."
SER="${ANDROID_SERIAL:-}"
if [ -z "$SER" ]; then
  SER=$(adb devices 2>/dev/null | awk '$2=="device" && $1 ~ /^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+:[0-9]+$/ {print $1}' | head -1)
fi
if [ -z "$SER" ]; then
  SER=$(adb devices 2>/dev/null | awk '$2=="device"{print $1}' | head -1)
fi
ADB="adb"; [ -n "$SER" ] && ADB="adb -s $SER"
$ADB push phone/config/server.env phone/config/server-opencl.env phone/config/server-cpu.env phone/config/server-turnip.env /data/local/tmp/ >/dev/null
$ADB push phone/scripts/start.sh phone/scripts/stop.sh phone/scripts/restart.sh phone/scripts/status.sh phone/scripts/benchmark.sh phone/scripts/watchdog.sh phone/scripts/watchdog-restart.sh phone/scripts/build-opencl.sh phone/scripts/boot-start-ai-server.sh phone/scripts/boot-root-service.sh phone/scripts/app-status.sh phone/scripts/app-logs.sh phone/scripts/app-config.sh phone/scripts/app-model.sh phone/scripts/keepalive.sh phone/scripts/app-autostart.sh /data/local/tmp/ >/dev/null
bash scripts/tmx.sh 'mkdir -p ~/ai/config ~/ai/scripts ~/.termux/boot; cp /data/local/tmp/server.env /data/local/tmp/server-opencl.env /data/local/tmp/server-cpu.env /data/local/tmp/server-turnip.env ~/ai/config/; cp /data/local/tmp/start.sh /data/local/tmp/stop.sh /data/local/tmp/restart.sh /data/local/tmp/status.sh /data/local/tmp/benchmark.sh /data/local/tmp/watchdog.sh /data/local/tmp/watchdog-restart.sh /data/local/tmp/build-opencl.sh /data/local/tmp/boot-root-service.sh /data/local/tmp/app-status.sh /data/local/tmp/app-logs.sh /data/local/tmp/app-config.sh /data/local/tmp/app-model.sh /data/local/tmp/keepalive.sh /data/local/tmp/app-autostart.sh ~/ai/scripts/; cp /data/local/tmp/boot-start-ai-server.sh ~/.termux/boot/start-ai-server.sh; chmod 755 ~/ai/scripts/*.sh ~/.termux/boot/start-ai-server.sh; chmod 600 ~/ai/config/api_key; echo synced; grep -c "turnip" ~/ai/scripts/start.sh; ls ~/ai/config ~/ai/scripts ~/.termux/boot'
