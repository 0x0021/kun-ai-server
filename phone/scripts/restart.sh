#!/data/data/com.termux/files/usr/bin/bash
# 重启服务。用法: restart.sh [cpu|vulkan]
set -u
AI_DIR="$HOME/ai"
"$AI_DIR/scripts/stop.sh"
sleep 1
if [ $# -ge 1 ]; then
  exec "$AI_DIR/scripts/start.sh" "$1"
else
  exec "$AI_DIR/scripts/start.sh"
fi
