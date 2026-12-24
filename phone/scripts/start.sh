#!/data/data/com.termux/files/usr/bin/bash
# 启动 llama-server（并拉起看门狗）。
# 用法: start.sh [cpu|opencl|turnip|vulkan]
#   - 无参数: 读取 server.env（默认 Turnip Vulkan GPU）
#   - cpu: server-cpu.env（纯 CPU 回退）
#   - opencl: server-opencl.env（Adreno 730 OpenCL GPU，需 root/unrestricted namespace）
#   - turnip: server-turnip.env（Mesa Turnip Vulkan ICD，Termux 用户即可，无需 root；长上下文性能退化）
#   - vulkan: server-vulkan.env（实验性，原厂 Adreno 730 Vulkan 不可用）
set -u
AI_DIR="$HOME/ai"
if [ $# -ge 1 ]; then
  ENV_FILE="$AI_DIR/config/server-$1.env"
else
  ENV_FILE="${AI_ENV_FILE:-$AI_DIR/config/server.env}"
fi
[ -r "$ENV_FILE" ] || { echo "config not found: $ENV_FILE"; exit 1; }
. "$ENV_FILE"
BACKEND="${BACKEND:-cpu}"
# PREFIX 兜底：Termux 的 usr 是 home 的兄弟目录（/data/data/com.termux/files/usr）；
# root 上下文下 PREFIX 可能为空或拼错，一旦路径不对 llama-server 会报
# "invalid device: Vulkan0" / "no usable GPU found"（实测踩过）
PREFIX="${PREFIX:-${HOME%/*}/usr}"
[ -d "$PREFIX/lib" ] || PREFIX=/data/data/com.termux/files/usr
export PREFIX

if [ "$BACKEND" = "opencl" ]; then
  OPENCL_BIN_DIR="${OPENCL_BIN_DIR:-/data/local/tmp/llama-opencl/bin}"
  OPENCL_LD_PATH="${OPENCL_LD_PATH:-$OPENCL_BIN_DIR:/data/data/com.termux/files/usr/lib}"
  BIN="$OPENCL_BIN_DIR/llama-server"
elif [ "$BACKEND" = "turnip" ]; then
  BIN="$AI_DIR/llama.cpp-turnip/build-turnip/bin/llama-server"
  export VK_ICD_FILENAMES="${VK_ICD_FILENAMES:-$PREFIX/share/vulkan/icd.d/freedreno_icd.aarch64.json}"
  export LD_LIBRARY_PATH="$PREFIX/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
else
  BIN="$AI_DIR/llama.cpp/build-$BACKEND/bin/llama-server"
  export LD_LIBRARY_PATH="$PREFIX/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
fi
# 顺带拉起 Termux 前台 WakeLock 服务（best-effort），减少 ColorOS 把 Termux 当空闲应用清理
su -c "env -u LD_LIBRARY_PATH /system/bin/am startservice --user 0 -a com.termux.service_wake_lock com.termux/com.termux.app.TermuxService" >/dev/null 2>&1 || true

# 息屏保活：关闭 Wi-Fi 息屏挂起优化 + 关闭 Doze + 确保唤醒锁（best-effort，失败不阻断启动）
[ -x "$AI_DIR/scripts/keepalive.sh" ] && "$AI_DIR/scripts/keepalive.sh" all >/dev/null 2>&1 || true

LOG_FILE="$LOG_DIR/server-$BACKEND.log"
STDOUT_LOG="$LOG_DIR/server-$BACKEND.stdout.log"

# 进程是否存活：本用户进程直接 kill -0；root(OpenCL) 进程通过 su 检查
pid_alive() {
  local p="${1:-}"
  [ -n "$p" ] || return 1
  kill -0 "$p" 2>/dev/null && return 0
  su -c "kill -0 $p" 2>/dev/null
}

if [ -f "$PID_FILE" ] && pid_alive "$(cat "$PID_FILE" 2>/dev/null)"; then
  echo "already running pid=$(cat "$PID_FILE")"
  exit 0
fi
rm -f "$PID_FILE"
if [ "$BACKEND" = "opencl" ]; then
  # /data/local/tmp 仅 shell/root 可访问，Termux 用户需通过 su 检查二进制
  su -c "test -x $BIN" 2>/dev/null || { echo "binary not found: $BIN"; exit 1; }
else
  [ -x "$BIN" ] || { echo "binary not found: $BIN"; exit 1; }
fi
[ -f "$MODEL" ] || { echo "model not found: $MODEL"; exit 1; }
[ -r "$API_KEY_FILE" ] || { echo "api key file missing: $API_KEY_FILE"; exit 1; }
mkdir -p "$LOG_DIR" "$AI_DIR/benchmarks"

# 日志轮转：超过上限则归档
if [ -f "$LOG_FILE" ]; then
  sz=$(wc -c < "$LOG_FILE" 2>/dev/null || echo 0)
  if [ "$sz" -gt "$MAX_LOG_BYTES" ]; then
    mv -f "$LOG_FILE" "$LOG_FILE.1"
  fi
fi

# 端口占用检查
if (echo > /dev/tcp/127.0.0.1/"$PORT") 2>/dev/null; then
  echo "port $PORT already in use, abort"
  exit 1
fi

ARGS=(-m "$MODEL" --alias "$ALIAS" --host "$HOST" --port "$PORT"
      --ctx-size "$CTX_SIZE" -t "$THREADS" --threads-batch "$THREADS_BATCH"
      -np "$PARALLEL" --api-key-file "$API_KEY_FILE" --n-gpu-layers "$N_GPU_LAYERS"
      --no-webui --metrics --jinja --log-file "$LOG_FILE")

# 需要 GPU 时额外参数
if [ "$BACKEND" = "vulkan" ] || [ "$BACKEND" = "turnip" ]; then
  ARGS+=(--device Vulkan0)
fi
# shellcheck disable=SC2086
# 统一以 root 身份启动：
#   - root 进程不属于任何 App 包，ColorOS/OPlus 后台清理（o-kill）杀掉 Termux 包时不会连带终止服务
#   - $$ 先写 pid 再 exec，保证 pid 文件记录的就是 llama-server 本身
if [ "$BACKEND" = "opencl" ]; then
  # /data/local/tmp 下的二进制属于 unrestricted linker namespace，可加载 /vendor/lib64/libOpenCL.so
  LAUNCH_CMD="echo \$\$ > $PID_FILE; exec env LD_LIBRARY_PATH=$OPENCL_LD_PATH $BIN ${ARGS[*]} $EXTRA_ARGS"
else
  LAUNCH_CMD="echo \$\$ > $PID_FILE; exec env VK_ICD_FILENAMES=$VK_ICD_FILENAMES LD_LIBRARY_PATH=$LD_LIBRARY_PATH $BIN ${ARGS[*]} $EXTRA_ARGS"
fi
nohup su -c "$LAUNCH_CMD" >> "$STDOUT_LOG" 2>&1 &
for i in $(seq 1 20); do [ -s "$PID_FILE" ] && break; sleep 0.5; done
PID=$(cat "$PID_FILE" 2>/dev/null)
echo "[$(date '+%F %T')] started backend=$BACKEND pid=${PID:-?}" >> "$LOG_DIR/service.log"

# 等待健康检查通过
ok=0
for i in $(seq 1 "$HEALTH_TIMEOUT"); do
  if [ -z "${PID:-}" ] || ! pid_alive "$PID"; then
    echo "process exited during startup, see $LOG_FILE / $STDOUT_LOG"
    rm -f "$PID_FILE"
    tail -20 "$LOG_FILE" 2>/dev/null
    tail -10 "$STDOUT_LOG" 2>/dev/null
    exit 1
  fi
  if curl -sf -m 2 "http://127.0.0.1:$PORT/health" >/dev/null 2>&1; then ok=1; break; fi
  sleep 1
done
if [ "$ok" != "1" ]; then
  echo "health check timeout after ${HEALTH_TIMEOUT}s (process still running pid=$PID)"
  exit 2
fi
echo "started ok: backend=$BACKEND pid=$PID port=$PORT"
echo "[$(date '+%F %T')] health ok pid=$PID" >> "$LOG_DIR/service.log"

# 拉起看门狗（若未运行；看门狗自身重启服务时传 AI_NO_WATCHDOG=1）
if [ -x "$AI_DIR/scripts/watchdog.sh" ] && [ "${AI_NO_WATCHDOG:-0}" != "1" ]; then
  # 判定「看门狗是否已在运行」：pid 文件 + ps 扫描双保险，并带 root 回退。
  # 看门狗以 root 运行，Termux 身份 kill -0 可能 EPERM，且 pid 文件可能过期。
  wd_pid=$(cat "$WATCHDOG_PID_FILE" 2>/dev/null || true)
  wd_alive=0
  if pid_alive "$wd_pid"; then wd_alive=1; fi
  if [ "$wd_alive" = 0 ]; then
    wd_scan=$(su -c "ps -A -o PID,ARGS 2>/dev/null | grep '[w]atchdog.sh' | awk '{print \$1}' | head -1" 2>/dev/null || true)
    if [ -n "$wd_scan" ]; then wd_alive=1; wd_pid="$wd_scan"; fi
  fi
  if [ "$wd_alive" = 0 ]; then
    nohup su -c "echo \$\$ > $WATCHDOG_PID_FILE; exec $AI_DIR/scripts/watchdog.sh $ENV_FILE" >/dev/null 2>&1 &
    for i in $(seq 1 10); do [ -s "$WATCHDOG_PID_FILE" ] && break; sleep 0.3; done
    echo "[$(date '+%F %T')] watchdog started pid=$(cat "$WATCHDOG_PID_FILE")" >> "$LOG_DIR/service.log"
  else
    echo "$wd_pid" > "$WATCHDOG_PID_FILE" 2>/dev/null || true
    echo "[$(date '+%F %T')] watchdog already running pid=$wd_pid" >> "$LOG_DIR/service.log"
  fi
fi
exit 0
