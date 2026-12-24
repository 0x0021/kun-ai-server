#!/data/data/com.termux/files/usr/bin/bash
# 看门狗：定期检查 /health，异常时重启；带退避与重启次数上限，避免无限重启循环
# 用法: watchdog.sh [env_file]
set -u
# 看门狗以 root 常驻（避免 ColorOS o-kill 连带清掉），因此 HOME 指向 /root，
# 必须显式把 HOME/PREFIX 改回 Termux 目录，否则 $HOME/ai 路径全部失效
# （日志写不进去、自动重启找不到 start.sh —— 曾因此静默失效）。
TERMUX_HOME=/data/data/com.termux/files/home
export HOME="$TERMUX_HOME"
# Termux 的 usr 是 home 的兄弟目录：/data/data/com.termux/files/usr
export PREFIX="${TERMUX_HOME%/*}/usr"
AI_DIR="$TERMUX_HOME/ai"
ENV_FILE="${1:-$AI_DIR/config/server.env}"
. "$ENV_FILE"
# 自己写 pid 文件：无论由谁启动，pid 一定与实际进程一致
# （此前由外部启动器写 pid 曾与真实进程不符，App 端因此误显示「看门狗 未运行」）
if [ -n "${WATCHDOG_PID_FILE:-}" ]; then
  echo $$ > "$WATCHDOG_PID_FILE" 2>/dev/null || true
fi
LOG="$AI_DIR/logs/watchdog.log"
STATE="$AI_DIR/logs/watchdog.state"      # 记录窗口内重启次数
INTERVAL=30
FAIL_THRESHOLD=3          # 连续 3 次不健康才重启
MAX_RESTARTS=5            # 30 分钟内最多重启 5 次
WINDOW=1800

log() { echo "[$(date '+%F %T')] $*" >> "$LOG"; }

pid_alive() {
  local p="${1:-}"
  [ -n "$p" ] || return 1
  kill -0 "$p" 2>/dev/null && return 0
  su -c "kill -0 $p" 2>/dev/null
}

fail=0
log "watchdog started env=$ENV_FILE interval=${INTERVAL}s"

# 息屏保活：每轮检查一次，幂等；对抗 ColorOS 省电策略/后台清理导致的复位
KEEPALIVE="$AI_DIR/scripts/keepalive.sh"
[ -x "$KEEPALIVE" ] && "$KEEPALIVE" all >/dev/null 2>&1

while true; do
  sleep "$INTERVAL"
  [ -x "$KEEPALIVE" ] && "$KEEPALIVE" all >/dev/null 2>&1
  if curl -sf -m 5 "http://127.0.0.1:$PORT/health" >/dev/null 2>&1; then
    fail=0
    continue
  fi
  fail=$((fail + 1))
  log "health failed ($fail/$FAIL_THRESHOLD)"
  [ "$fail" -lt "$FAIL_THRESHOLD" ] && continue

  now=$(date +%s)
  # 读取窗口内重启记录
  : > "${STATE}.new"
  cnt=0
  if [ -f "$STATE" ]; then
    while read -r ts; do
      [ -z "$ts" ] && continue
      if [ $((now - ts)) -lt "$WINDOW" ]; then
        echo "$ts" >> "${STATE}.new"
        cnt=$((cnt + 1))
      fi
    done < "$STATE"
  fi
  if [ "$cnt" -ge "$MAX_RESTARTS" ]; then
    log "ABORT: $cnt restarts within ${WINDOW}s, stop restarting (manual intervention required)"
    echo "$now" >> "$STATE"
    exit 1
  fi
  echo "$now" >> "${STATE}.new"
  mv -f "${STATE}.new" "$STATE"
  log "restarting server (restart $((cnt + 1))/$MAX_RESTARTS in window)"
  fail=0
  # 直接重启 llama-server 进程（不重新拉起看门狗自身）
  if [ -f "$PID_FILE" ]; then
    old=$(cat "$PID_FILE" 2>/dev/null)
    if [ -n "${old:-}" ]; then
      kill "$old" 2>/dev/null || true
      su -c "kill $old" 2>/dev/null || true
      sleep 3
      kill -9 "$old" 2>/dev/null || true
      su -c "kill -9 $old" 2>/dev/null || true
    fi
    rm -f "$PID_FILE"
  fi
  AI_ENV_FILE="$ENV_FILE" AI_NO_WATCHDOG=1 "$AI_DIR/scripts/start.sh" >> "$LOG" 2>&1
  log "restart attempt finished, health=$(curl -s -m 3 -o /dev/null -w '%{http_code}' "http://127.0.0.1:$PORT/health" 2>/dev/null)"
done
