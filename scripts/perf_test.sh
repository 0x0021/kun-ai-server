#!/bin/bash
# API 端到端性能测试（真实流式计时：TTFT / 生成速度），并附带设备状态
# 用法: perf_test.sh [host] [runs]
DIR="$(cd "$(dirname "$0")" && pwd)"
HOST="${1:-127.0.0.1}"
RUNS="${2:-3}"
python3 "$DIR/perf_test.py" "$HOST" "$RUNS" > /tmp/perf_out.txt 2>&1
cat /tmp/perf_out.txt
OUT=$(grep '^saved: ' /tmp/perf_out.txt | sed 's/^saved: //')
{
  echo "--- 设备状态 ---"
  bash "$DIR/tmx.sh" '~/ai/scripts/status.sh' 2>&1 | grep -E "process|rss|memory|temp|loadavg"
} | tee -a "$OUT"
