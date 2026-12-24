#!/data/data/com.termux/files/usr/bin/bash
# 停止 llama-server 与看门狗（支持普通用户进程与 root 启动的 OpenCL 进程）
set -u
AI_DIR="$HOME/ai"
[ -r "$AI_DIR/config/server.env" ] && . "$AI_DIR/config/server.env"
LOG_DIR="$AI_DIR/logs"
PID_FILE="${PID_FILE:-$AI_DIR/logs/llama-server.pid}"
WATCHDOG_PID_FILE="${WATCHDOG_PID_FILE:-$AI_DIR/logs/watchdog.pid}"

pid_alive() {
  local p="${1:-}"
  [ -n "$p" ] || return 1
  kill -0 "$p" 2>/dev/null && return 0
  su -c "kill -0 $p" 2>/dev/null
}
send_sig() {
  local sig="$1" p="$2"
  kill "-$sig" "$p" 2>/dev/null || true
  su -c "kill -$sig $p" 2>/dev/null || true
}

# 先停看门狗，避免它把服务重新拉起
if [ -f "$WATCHDOG_PID_FILE" ]; then
  wp=$(cat "$WATCHDOG_PID_FILE" 2>/dev/null)
  if [ -n "${wp:-}" ] && kill -0 "$wp" 2>/dev/null; then
    kill "$wp" 2>/dev/null
    sleep 1
    kill -9 "$wp" 2>/dev/null
  fi
  rm -f "$WATCHDOG_PID_FILE"
fi

if [ ! -f "$PID_FILE" ]; then
  echo "not running (no pid file)"
  exit 0
fi
PID=$(cat "$PID_FILE" 2>/dev/null)
if [ -z "${PID:-}" ] || ! pid_alive "$PID"; then
  echo "not running (stale pid $PID)"
  rm -f "$PID_FILE"
  exit 0
fi
send_sig TERM "$PID"
for i in $(seq 1 20); do
  pid_alive "$PID" || break
  sleep 1
done
if pid_alive "$PID"; then
  echo "graceful stop timeout, sending SIGKILL"
  send_sig KILL "$PID"
  sleep 1
fi
rm -f "$PID_FILE"
echo "stopped pid=$PID"
echo "[$(date '+%F %T')] stopped pid=$PID" >> "$LOG_DIR/service.log"
