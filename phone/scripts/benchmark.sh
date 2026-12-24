#!/data/data/com.termux/files/usr/bin/bash
# 性能基准：llama-bench（CPU / Vulkan）+ API 端到端延迟
# 用法: benchmark.sh [cpu|vulkan] [ctx_list]
set -u
AI_DIR="$HOME/ai"
BK="${1:-cpu}"
CTX_LIST="${2:-2048 4096}"
ENV_FILE="$AI_DIR/config/server-$BK.env"
[ -r "$ENV_FILE" ] || ENV_FILE="$AI_DIR/config/server.env"
. "$ENV_FILE"

BENCH="$AI_DIR/llama.cpp/build-$BK/bin/llama-bench"
[ -x "$BENCH" ] || { echo "no llama-bench for backend $BK: $BENCH"; exit 1; }
OUT="$AI_DIR/benchmarks/bench-$BK-$(date +%F-%H%M%S).md"
mkdir -p "$AI_DIR/benchmarks"
{
  echo "# llama-bench backend=$BK $(date '+%F %T')"
  echo "- device: $(getprop ro.product.model 2>/dev/null || echo unknown)"
  echo "- model : $(basename "$MODEL")"
  echo "- threads: $THREADS  ngl: $N_GPU_LAYERS"
  echo
} > "$OUT"

for c in $CTX_LIST; do
  echo "== ctx=$c =="
  "$BENCH" -m "$MODEL" -p 512 -n 128 -t "$THREADS" -ngl "$N_GPU_LAYERS" -fa 1 -d "$c" -r 2 -o md 2>&1 | tee -a "$OUT"
done
echo
echo "saved: $OUT"
