#!/data/data/com.termux/files/usr/bin/bash
# 看门狗重启脚本：确保恰好有一个看门狗在跑，且 pid 文件与实际进程一致。
# 背景：看门狗以 root 常驻后，外部启动器写入的 pid 曾与真实进程不符，
#       App 端按 pid 判定 → 误显示「看门狗 未运行」。本脚本统一入口。
# 用法: watchdog-restart.sh [start|restart|stop|status]
set -u
TERMUX_HOME=/data/data/com.termux/files/home
export HOME="$TERMUX_HOME"
export PREFIX="${TERMUX_HOME%/*}/usr"
AI_DIR="$TERMUX_HOME/ai"
ENV_FILE="${AI_ENV_FILE:-$AI_DIR/config/server.env}"
[ -r "$ENV_FILE" ] || ENV_FILE="$AI_DIR/config/server-turnip.env"
. "$ENV_FILE" 2>/dev/null || true
PID_FILE="${WATCHDOG_PID_FILE:-$AI_DIR/logs/watchdog.pid}"
WATCHDOG="$AI_DIR/scripts/watchdog.sh"
LOG="$AI_DIR/logs/watchdog.log"

log() { echo "[$(date '+%F %T')] $*" >> "$LOG" 2>/dev/null || true; }

# 当前运行中的看门狗 pid（ps 扫描为准，pid 文件仅作补充）
scan_pid() {
  su -c "ps -A -o PID,ARGS 2>/dev/null | grep '[w]atchdog.sh' | awk '{print \$1}' | head -1" 2>/dev/null || true
}
alive() {
  local p="${1:-}"
  [ -n "$p" ] || return 1
  kill -0 "$p" 2>/dev/null && return 0
  su -c "kill -0 $p" 2>/dev/null
}

case "${1:-start}" in
  status)
    p=$(scan_pid)
    if [ -n "$p" ] && alive "$p"; then
      echo "running pid=$p"
    else
      echo "stopped"
    fi
    ;;
  stop)
    p=$(scan_pid)
    [ -n "$p" ] && { su -c "kill $p" 2>/dev/null || true; sleep 1; su -c "kill -9 $p" 2>/dev/null || true; }
    rm -f "$PID_FILE" 2>/dev/null || true
    log "watchdog stopped (was pid=${p:-none})"
    echo "stopped"
    ;;
  restart)
    p=$(scan_pid)
    [ -n "$p" ] && { su -c "kill $p" 2>/dev/null || true; sleep 1; su -c "kill -9 $p" 2>/dev/null || true; }
    rm -f "$PID_FILE" 2>/dev/null || true
    log "watchdog restart: stopped old pid=${p:-none}"
    su -c "nohup $PREFIX/bin/bash -c 'echo \$\$ > $PID_FILE; exec $WATCHDOG $ENV_FILE' >> $AI_DIR/logs/watchdog.stdout.log 2>&1 &" 2>/dev/null
    sleep 3
    np=$(scan_pid)
    if [ -n "$np" ]; then
      echo "$np" > "$PID_FILE" 2>/dev/null || true
      log "watchdog restarted pid=$np"
      echo "restarted pid=$np"
    else
      log "watchdog restart FAILED"
      echo "failed"
      exit 1
    fi
    ;;
  start)
    p=$(scan_pid)
    if [ -n "$p" ] && alive "$p"; then
      echo "$p" > "$PID_FILE" 2>/dev/null || true
      echo "already running pid=$p"
      exit 0
    fi
    [ -n "$p" ] && su -c "kill -9 $p" 2>/dev/null || true
    rm -f "$PID_FILE" 2>/dev/null || true
    # 以 root 启动（避免 ColorOS o-kill 连带清掉）；$$ 交给内层 shell 自己展开，
    # 保证写入 pid 文件的就是 watchdog.sh 本身
    su -c "nohup $PREFIX/bin/bash -c 'echo \$\$ > $PID_FILE; exec $WATCHDOG $ENV_FILE' >> $AI_DIR/logs/watchdog.stdout.log 2>&1 &" 2>/dev/null
    sleep 3
    np=$(scan_pid)
    if [ -n "$np" ]; then
      echo "$np" > "$PID_FILE" 2>/dev/null || true
      log "watchdog started pid=$np"
      echo "started pid=$np"
    else
      log "watchdog start FAILED"
      echo "failed"
      exit 1
    fi
    ;;
  *)
    echo "usage: watchdog-restart.sh [start|restart|stop|status]" >&2
    exit 2
    ;;
esac
exit 0
