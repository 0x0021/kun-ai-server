#!/bin/bash
# 连续运行稳定性测试：定时请求 + 采样内存/温度，写入 CSV
# 用法: soak_test.sh <minutes> [host]
# CSV 列: timestamp,elapsed_s,http_code,latency_ms,rss_mb,mem_avail_mb,cpu_temp_c,gpu_temp_c,bat_temp_c,load1,reach,note
#   reach=1 表示请求失败时仍能 ping 通手机（服务问题）；reach=0 表示手机整体不可达（网络/休眠问题）
DIR="$(cd "$(dirname "$0")" && pwd)"
MIN="${1:-120}"
HOST="${2:-127.0.0.1}"
BASE="http://$HOST:8080"
KEY=$(cat "$DIR/../config/api_key")
CSV="$DIR/../logs/soak-$(date +%F-%H%M%S).csv"
END=$(( $(date +%s) + MIN*60 ))
echo "timestamp,elapsed_s,http_code,latency_ms,rss_mb,mem_avail_mb,cpu_temp_c,gpu_temp_c,bat_temp_c,load1,reach,note" > "$CSV"
START=$(date +%s)
echo "soak start $(date '+%F %T') minutes=$MIN csv=$CSV"
fails=0
while [ "$(date +%s)" -lt "$END" ]; do
  t0=$(python3 -c 'import time;print(time.time())')
  code=$(curl --noproxy '*' -s -m 120 -o /tmp/soak_resp.json -w '%{http_code}' \
    -H "Authorization: Bearer $KEY" -H 'Content-Type: application/json' \
    -d '{"model":"qwen3.5-4b","messages":[{"role":"user","content":"用一句话说明今天适合做什么。"}],"max_tokens":32,"chat_template_kwargs":{"enable_thinking":false}}' \
    "$BASE/v1/chat/completions")
  lat=$(python3 -c "import time;print(int((time.time()-$t0)*1000))")
  reach=1; note=""
  if [ "$code" != "200" ]; then
    fails=$((fails + 1))
    if ! ping -c 1 -t 2 "$HOST" >/dev/null 2>&1; then
      reach=0; note="phone_unreachable"
    else
      note="service_error"
    fi
  fi
  rss=""; avail=""; tc=0; tg=0; tb=0; load=""
  if [ "$reach" = "1" ]; then
    stats=$(bash "$DIR/tmx.sh" '~/ai/scripts/stats.sh' 2>/dev/null | tr -d '\r')
    read -r rss avail tc tg tb load <<< "$stats"
  fi
  now=$(date +%s)
  echo "$(date '+%F %T'),$((now-START)),$code,$lat,$rss,$avail,$(( ${tc:-0}/1000 )),$(( ${tg:-0}/1000 )),$(( ${tb:-0}/1000 )),$load,$reach,$note" >> "$CSV"
  sleep 60
done
echo "soak done $(date '+%F %T') csv=$CSV fails=$fails"
