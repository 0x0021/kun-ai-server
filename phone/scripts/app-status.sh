#!/data/data/com.termux/files/usr/bin/bash
# 供 Android 管理端 App 调用：输出一行一个 key=value 的服务与设备状态（不含 API Key 明文）
set -u
AI="$HOME/ai"
[ -r "$AI/config/server.env" ] && . "$AI/config/server.env"
PID_FILE="${PID_FILE:-$AI/logs/llama-server.pid}"
WATCHDOG_PID_FILE="${WATCHDOG_PID_FILE:-$AI/logs/watchdog.pid}"
PORT="${PORT:-8080}"
ALIAS="${ALIAS:-qwen3.5-4b}"
CTX_SIZE="${CTX_SIZE:-4096}"
API_KEY_FILE="${API_KEY_FILE:-$AI/config/api_key}"

PID=$(cat "$PID_FILE" 2>/dev/null || true)
WPID=$(cat "$WATCHDOG_PID_FILE" 2>/dev/null || true)
alive() {
  local p="${1:-}"
  [ -n "$p" ] || return 1
  kill -0 "$p" 2>/dev/null && return 0
  su -c "kill -0 $p" 2>/dev/null
}
run=0; alive "$PID" && run=1
# 看门狗存活判定：pid 文件 + ps 扫描双保险（root 常驻进程 Termux 身份可能 kill -0 失败）
wrun=0
if [ -n "$WPID" ] && alive "$WPID"; then wrun=1; else
  wscan=$(su -c "ps -A -o PID,ARGS 2>/dev/null | grep '[w]atchdog.sh' | awk '{print \$1}' | head -1" 2>/dev/null || true)
  if [ -n "$wscan" ]; then wrun=1; WPID="$wscan"; fi
fi
# 服务进程同样做一次 ps 兜底（pid 文件过期时仍能给出真实 pid）
if [ "$run" != "1" ]; then
  pscan=$(su -c "ps -A -o PID,ARGS 2>/dev/null | grep '[l]lama-server' | awk '{print \$1}' | head -1" 2>/dev/null || true)
  if [ -n "$pscan" ]; then run=1; PID="$pscan"; fi
fi

rss=0
if [ "$run" = 1 ]; then
  r=$(awk '/VmRSS/{print $2}' "/proc/$PID/status" 2>/dev/null)
  [ -z "$r" ] && r=$(su -c "awk '/VmRSS/{print \$2}' /proc/$PID/status" 2>/dev/null)
  [ -n "$r" ] && rss=$(( r / 1024 ))
fi
mem_avail=$(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo 2>/dev/null || echo 0)
mem_total=$(awk '/MemTotal/{print int($2/1024)}' /proc/meminfo 2>/dev/null || echo 0)

tz() {
  local d t
  for d in /sys/class/thermal/thermal_zone*; do
    [ "$(cat "$d/type" 2>/dev/null)" = "$1" ] || continue
    t=$(cat "$d/temp" 2>/dev/null)
    echo $(( ${t:-0} / 1000 ))
    return
  done
  echo 0
}
cpuT=$(tz cpuss-0); gpuT=$(tz gpuss-0); batT=$(tz battery); skinT=$(tz skin-msm-therm)
load1=$(cut -d' ' -f1 /proc/loadavg 2>/dev/null)
[ -z "$load1" ] && load1=$(su -c 'cut -d" " -f1 /proc/loadavg' 2>/dev/null)
hc=$(curl -s -m 2 -o /dev/null -w '%{http_code}' "http://127.0.0.1:$PORT/health" 2>/dev/null || echo 000)

proc_sec=0
if [ "$run" = 1 ]; then
  st=$(su -c "awk '{print \$22}' /proc/$PID/stat" 2>/dev/null || true)
  if [ -n "$st" ]; then
    clk=$(getconf CLK_TCK 2>/dev/null || echo 100)
    up=$(awk '{print $1}' /proc/uptime 2>/dev/null || echo 0)
    proc_sec=$(awk -v s="$st" -v c="$clk" -v u="$up" 'BEGIN{d=u-s/c; if(d<0)d=0; printf "%d", d}')
  fi
fi

backend=$(grep -oE 'backend=[a-z]+' "$AI/logs/service.log" 2>/dev/null | tail -1 | cut -d= -f2 || true)
[ -z "$backend" ] && backend="${BACKEND:-unknown}"
ip=$(ifconfig wlan0 2>/dev/null | awk '/inet addr:/{split($2,a,":");print a[2]}')
[ -z "$ip" ] && ip=$(ifconfig wlan0 2>/dev/null | awk '/inet /{print $2}')
key_ok=0; [ -s "$API_KEY_FILE" ] && key_ok=1

# 息屏保活三道保险的当前状态（供 App 展示与「一键修复」）
ka_wifi=$(settings get global wifi_suspend_optimizations_enabled 2>/dev/null | tr -d '\r\n')
[ -z "$ka_wifi" ] && ka_wifi=$(su -c "settings get global wifi_suspend_optimizations_enabled" 2>/dev/null | tr -d '\r\n')
[ -z "$ka_wifi" ] && ka_wifi="null"
ka_doze=$(dumpsys deviceidle 2>/dev/null | grep -m1 -o 'mLightEnabled=[a-z]*' | cut -d= -f2)
[ -z "$ka_doze" ] && ka_doze=$(su -c "dumpsys deviceidle | grep -m1 -o 'mLightEnabled=[a-z]*'" 2>/dev/null | cut -d= -f2)
[ -z "$ka_doze" ] && ka_doze="unknown"
ka_lock=0
dumpsys power 2>/dev/null | grep -q 'termux:service-wakelock' && ka_lock=1
[ "$ka_lock" = 0 ] && su -c "dumpsys power | grep -q 'termux:service-wakelock'" 2>/dev/null && ka_lock=1
ka_autostart=0
[ -f /data/adb/service.d/start-ai-server.sh ] && ka_autostart=1
[ "$ka_autostart" = 0 ] && su -c "test -f /data/adb/service.d/start-ai-server.sh" 2>/dev/null && ka_autostart=1

echo "pid=${PID:-}"
echo "running=$run"
echo "watchdog=$wrun"
echo "watchdog_pid=${WPID:-}"
echo "backend=$backend"
echo "ngl=${N_GPU_LAYERS:-0}"
echo "port=$PORT"
echo "alias=$ALIAS"
echo "ctx=$CTX_SIZE"
echo "ip=${ip:-}"
echo "health=$hc"
echo "rss_mb=$rss"
echo "mem_avail_mb=$mem_avail"
echo "mem_total_mb=$mem_total"
echo "cpu_temp_c=$cpuT"
echo "gpu_temp_c=$gpuT"
echo "bat_temp_c=$batT"
echo "skin_temp_c=$skinT"
echo "load1=${load1:-}"
echo "proc_sec=$proc_sec"
echo "key_ok=$key_ok"
echo "ka_wifi=$ka_wifi"
echo "ka_doze=$ka_doze"
echo "ka_lock=$ka_lock"
echo "ka_autostart=$ka_autostart"
