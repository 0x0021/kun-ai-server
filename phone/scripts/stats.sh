#!/data/data/com.termux/files/usr/bin/bash
# 输出一行设备状态: rss_mb mem_avail_mb cpuss0_mC gpuss0_mC battery_mC load1
pid=$(cat "$HOME/ai/logs/llama-server.pid" 2>/dev/null)
rss=0
if [ -n "${pid:-}" ]; then
  r=$(awk '/VmRSS/{print $2}' /proc/$pid/status 2>/dev/null)
  [ -z "${r:-}" ] && r=$(su -c "awk '/VmRSS/{print \$2}' /proc/$pid/status" 2>/dev/null)
  [ -n "${r:-}" ] && rss=$(( r / 1024 ))
fi
avail=$(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo 2>/dev/null)
tz() {
  for d in /sys/class/thermal/thermal_zone*; do
    if [ "$(cat "$d/type" 2>/dev/null)" = "$1" ]; then cat "$d/temp" 2>/dev/null; return; fi
  done
  echo 0
}
tc=$(tz cpuss-0); tg=$(tz gpuss-0); tb=$(tz battery)
lv=$(cut -d' ' -f1 /proc/loadavg 2>/dev/null)
[ -z "${lv:-}" ] && lv=$(su -c "cut -d' ' -f1 /proc/loadavg" 2>/dev/null)
echo "${rss:-0} ${avail:-0} ${tc:-0} ${tg:-0} ${tb:-0} ${lv:-0}"
