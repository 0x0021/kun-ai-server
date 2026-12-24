#!/data/data/com.termux/files/usr/bin/bash
# 供 Android 管理端 App 调用：聚合全部服务日志，输出 "LOG|<来源>|<原始行>"
# 用法: app-logs.sh [每文件行数，默认 300]
set -u
AI="$HOME/ai"
N="${1:-300}"
case "$N" in ''|*[!0-9]*) N=300;; esac
[ "$N" -gt 2000 ] && N=2000
# 按活跃度从旧到新排列，使最新持续写入的 server-opencl.log 在末尾（实时滚动到底部可见最新）
for f in boot.log service.log watchdog.log server-cpu.log server-turnip.log server-opencl.log; do
  p="$AI/logs/$f"
  [ -f "$p" ] || continue
  src="${f%.log}"
  tail -n "$N" "$p" 2>/dev/null | while IFS= read -r line; do
    [ -n "$line" ] && printf 'LOG|%s|%s\n' "$src" "$line"
  done
done
