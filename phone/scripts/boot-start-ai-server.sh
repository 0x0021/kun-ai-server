#!/data/data/com.termux/files/usr/bin/bash
# Termux:Boot 开机自启脚本（放在 ~/.termux/boot/ 下）
# 1) 申请 wake lock 防止休眠  2) 等待网络就绪  3) 启动 llama-server（默认 Turnip Vulkan GPU，失败回退 CPU）
export HOME=/data/data/com.termux/files/home
export PREFIX=/data/data/com.termux/files/usr
export PATH="$PREFIX/bin:$PATH"
export TERM=xterm-256color
LOG="$HOME/ai/logs/boot.log"
mkdir -p "$HOME/ai/logs"
echo "[$(date '+%F %T')] boot script start" >> "$LOG"

# wake lock（需要 Termux 应用进程存活；Termux:Boot 拉起时通常可用，失败则记录并继续）
termux-wake-lock >> "$LOG" 2>&1
echo "[$(date '+%F %T')] wake-lock rc=$?" >> "$LOG"

# 等待 Wi-Fi 拿到 IP（最多 60 秒；Termux 自带 ifconfig，无 ip 命令）
ip=""
for i in $(seq 1 30); do
  ip=$(ifconfig wlan0 2>/dev/null | awk '/inet /{print $2}' | head -1)
  [ -n "$ip" ] && break
  sleep 2
done
echo "[$(date '+%F %T')] wlan0 ip=${ip:-none}" >> "$LOG"

# 等开机后系统稳定
sleep 10

# 启动服务：默认 server.env（OpenCL GPU）；失败则回退 CPU 配置
if "$HOME/ai/scripts/start.sh" >> "$LOG" 2>&1; then
  echo "[$(date '+%F %T')] start.sh (default/turnip(Vulkan)) rc=0" >> "$LOG"
else
  rc=$?
  echo "[$(date '+%F %T')] start.sh (default/turnip(Vulkan)) rc=$rc, fallback to cpu" >> "$LOG"
  "$HOME/ai/scripts/stop.sh" >> "$LOG" 2>&1
  "$HOME/ai/scripts/start.sh" cpu >> "$LOG" 2>&1
  echo "[$(date '+%F %T')] fallback start.sh cpu rc=$?" >> "$LOG"
fi
