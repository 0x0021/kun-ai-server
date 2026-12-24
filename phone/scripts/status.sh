#!/data/data/com.termux/files/usr/bin/bash
# 查看服务状态：进程 / 健康 / 模型 / 资源 / 温度
set -u
AI_DIR="$HOME/ai"
ENV_FILE="${AI_ENV_FILE:-$AI_DIR/config/server.env}"
[ -r "$ENV_FILE" ] && . "$ENV_FILE"
PORT="${PORT:-8080}"
PID_FILE="${PID_FILE:-$AI_DIR/logs/llama-server.pid}"
API_KEY_FILE="${API_KEY_FILE:-$AI_DIR/config/api_key}"

pid_alive() {
  local p="${1:-}"
  [ -n "$p" ] || return 1
  kill -0 "$p" 2>/dev/null && return 0
  su -c "kill -0 $p" 2>/dev/null
}

echo "===== llama.cpp 服务状态 $(date '+%F %T') ====="

# 进程
if [ -f "$PID_FILE" ] && pid_alive "$(cat "$PID_FILE" 2>/dev/null)"; then
  PID=$(cat "$PID_FILE")
  echo "process : RUNNING pid=$PID"
  cm=$( (tr '\0' ' ' < /proc/$PID/cmdline) 2>/dev/null | cut -c1-200)
  [ -z "${cm:-}" ] && cm=$(su -c "tr '\\0' ' ' < /proc/$PID/cmdline" 2>/dev/null | cut -c1-200)
  echo "cmdline : $cm"
  rss=$(awk '/VmRSS/{print $2}' /proc/$PID/status 2>/dev/null)
  [ -z "${rss:-}" ] && rss=$(su -c "awk '/VmRSS/{print \$2}' /proc/$PID/status" 2>/dev/null)
  echo "rss     : $(( ${rss:-0} / 1024 )) MB"
else
  echo "process : NOT RUNNING"
fi

# 看门狗
if [ -f "${WATCHDOG_PID_FILE:-$AI_DIR/logs/watchdog.pid}" ] && kill -0 "$(cat "${WATCHDOG_PID_FILE:-$AI_DIR/logs/watchdog.pid}" 2>/dev/null)" 2>/dev/null; then
  echo "watchdog: RUNNING pid=$(cat "${WATCHDOG_PID_FILE:-$AI_DIR/logs/watchdog.pid}")"
else
  echo "watchdog: NOT RUNNING"
fi

# 健康检查
hc=$(curl -s -m 3 -o /dev/null -w "%{http_code}" "http://127.0.0.1:$PORT/health" 2>/dev/null)
echo "health  : HTTP $hc $(curl -s -m 3 "http://127.0.0.1:$PORT/health" 2>/dev/null | head -c 120)"

# 模型列表（需认证）
if [ -r "$API_KEY_FILE" ]; then
  echo "models  : $(curl -s -m 5 -H "Authorization: Bearer $(cat "$API_KEY_FILE")" "http://127.0.0.1:$PORT/v1/models" 2>/dev/null | head -c 300)"
fi

# 内存 / CPU
echo "memory  : $(free -m 2>/dev/null | awk '/^Mem:/{print "total="$2"MB used="$3"MB available="$7"MB"}')"
lv=$(cut -d' ' -f1-3 /proc/loadavg 2>/dev/null)
[ -z "${lv:-}" ] && lv=$(su -c "cut -d' ' -f1-3 /proc/loadavg" 2>/dev/null)
echo "loadavg : $lv"
up=$(uptime 2>/dev/null | sed 's/^ *//')
[ -z "${up:-}" ] && up=$(su -c uptime 2>/dev/null | sed 's/^ *//')
echo "uptime  : $up"
echo "cpus    : online=$(cat /sys/devices/system/cpu/online 2>/dev/null) freq_max=$(cat /sys/devices/system/cpu/cpu7/cpufreq/scaling_cur_freq 2>/dev/null)kHz"

# 温度
for z in cpuss-0 gpuss-0 gpuss-1 skin-msm-therm battery; do
  for d in /sys/class/thermal/thermal_zone*; do
    [ "$(cat "$d/type" 2>/dev/null)" = "$z" ] || continue
    t=$(cat "$d/temp" 2>/dev/null)
    [ -n "$t" ] && echo "temp    : $z = $(( t / 1000 )) C"
    break
  done
done

# 监听端口
if command -v ss >/dev/null 2>&1; then
  echo "listen  : $(ss -ltn 2>/dev/null | awk -v p=":$PORT" '$4 ~ p {print $4}' | tr '\n' ' ')"
fi

echo "--- 最近日志 ---"
tail -n 5 "$AI_DIR/logs/server-${BACKEND:-cpu}.log" 2>/dev/null
