#!/bin/bash
# 以 Termux 用户 (uid 10324) 身份在手机内执行命令
# 用法: tmx.sh '命令字符串'
# 设备选择: $ANDROID_SERIAL > 已连接的网络 adb (IP:端口) > 自动 mdns 连接无线调试 > USB 设备
# 说明: 设备 /data 目录权限为 777（异常，run-as 会拒绝执行），因此用 `su 10324 -c` 降权执行；
#       命令经 base64 传输，避免多层引号转义问题。
CMD="$1"
SER="${ANDROID_SERIAL:-}"
wifi_dev() { adb devices 2>/dev/null | awk '$2=="device" && $1 ~ /^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+:[0-9]+$/ {print $1}' | head -1; }
if [ -z "$SER" ]; then
  SER=$(wifi_dev)
fi
if [ -z "$SER" ]; then
  hp=$(adb mdns services 2>/dev/null | awk '/_adb-tls-connect/ {print $3}' | head -1)
  if [ -n "$hp" ]; then
    adb connect "$hp" >/dev/null 2>&1
    sleep 1
    SER=$(wifi_dev)
  fi
fi
if [ -z "$SER" ]; then
  SER=$(adb devices 2>/dev/null | awk '$2=="device"{print $1}' | head -1)
fi
ADB="adb"
[ -n "$SER" ] && ADB="adb -s $SER"
B64=$(printf '%s' "$CMD" | base64 | tr -d '\n')
$ADB shell "su 10324 -c 'echo $B64 | base64 -d | env HOME=/data/data/com.termux/files/home PREFIX=/data/data/com.termux/files/usr TMPDIR=/data/data/com.termux/files/usr/tmp PATH=/data/data/com.termux/files/usr/bin LANG=en_US.UTF-8 TERM=xterm-256color LD_LIBRARY_PATH=/data/data/com.termux/files/usr/lib /data/data/com.termux/files/usr/bin/bash'"
