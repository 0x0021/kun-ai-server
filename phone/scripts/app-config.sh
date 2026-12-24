#!/data/data/com.termux/files/usr/bin/bash
# 供 Android 管理端 App 调用：读取/修改服务启动参数（白名单 + 范围校验）
# 用法:
#   app-config.sh get                      输出 key=value 当前值
#   app-config.sh set KEY=VAL [KEY=VAL...] 更新配置并返回最新值
#   app-config.sh reset [turnip|opencl|cpu] 恢复该后端推荐默认值
set -u
AI="$HOME/ai"
CFG_DIR="$AI/config"
# 所有后端配置文件保持同步，避免 start.sh 读不同文件导致参数不一致
FILES="$CFG_DIR/server.env $CFG_DIR/server-opencl.env $CFG_DIR/server-turnip.env $CFG_DIR/server-cpu.env"

KEYS="CTX_SIZE THREADS THREADS_BATCH PARALLEL N_GPU_LAYERS EXTRA_ARGS"

get_val() {
  local f="${1:-$CFG_DIR/server.env}" k="$2" v
  v=$(grep -E "^${k}=" "$f" 2>/dev/null | tail -1 | cut -d= -f2-)
  printf '%s' "$v" | tr -d '"'
}

print_all() {
  for k in $KEYS; do echo "$k=$(get_val "$CFG_DIR/server.env" "$k")"; done
}

update_file() {
  local f="$1" k="$2" v="$3" tmp="${f}.tmp"
  [ -f "$f" ] || return 1
  if grep -qE "^${k}=" "$f"; then
    awk -v k="$k" -v v="$v" '
      index($0, k"=")==1 { print k"="v; next }
      { print }
    ' "$f" > "$tmp"
  else
    cp "$f" "$tmp"
    printf '%s=%s\n' "$k" "$v" >> "$tmp"
  fi
  mv -f "$tmp" "$f"
  chmod 644 "$f"
}

validate() {
  local k="$1" v="$2"
  case "$k" in
    CTX_SIZE)
      case "$v" in ''|*[!0-9]*) return 1;; esac
      # 65536 为 Turnip Vulkan 实测上限（73728 触发 SET_ROWS 操作限制）；OpenCL 可更高但 prefill 更慢
      [ "$v" -ge 512 ] && [ "$v" -le 65536 ] ;;
    THREADS|THREADS_BATCH)
      case "$v" in ''|*[!0-9]*) return 1;; esac
      [ "$v" -ge 1 ] && [ "$v" -le 8 ] ;;
    PARALLEL)
      case "$v" in ''|*[!0-9]*) return 1;; esac
      [ "$v" -ge 1 ] && [ "$v" -le 4 ] ;;
    N_GPU_LAYERS)
      case "$v" in ''|*[!0-9]*) return 1;; esac
      [ "$v" -ge 0 ] && [ "$v" -le 99 ] ;;
    EXTRA_ARGS)
      [ "$v" = "-fa 1" ] || [ "$v" = "-fa 0" ] || [ "$v" = "" ] ;;
    *) return 1 ;;
  esac
}

cmd="${1:-get}"
case "$cmd" in
  get)
    print_all
    ;;
  set)
    shift
    [ $# -ge 1 ] || { echo "缺少参数"; exit 1; }
    for kv in "$@"; do
      k="${kv%%=*}"; v="${kv#*=}"
      case " $KEYS " in *" $k "*) ;; *) echo "不允许的参数: $k"; exit 1;; esac
      validate "$k" "$v" || { echo "参数值非法: $k=$v"; exit 1; }
    done
    for kv in "$@"; do
      k="${kv%%=*}"; v="${kv#*=}"
      for f in $FILES; do
        [ -f "$f" ] || continue
        if [ "$k" = "EXTRA_ARGS" ]; then
          update_file "$f" "$k" "\"$v\""
        else
          update_file "$f" "$k" "$v"
        fi
      done
    done
    print_all
    ;;
  reset)
    backend="${2:-opencl}"
    if [ "$backend" = "cpu" ]; then
      vals=( "CTX_SIZE=16384" "THREADS=4" "THREADS_BATCH=4" "PARALLEL=1" "N_GPU_LAYERS=0" "EXTRA_ARGS=-fa 1" )
    else
      vals=( "CTX_SIZE=65536" "THREADS=4" "THREADS_BATCH=4" "PARALLEL=1" "N_GPU_LAYERS=99" "EXTRA_ARGS=-fa 1" )
    fi
    for kv in "${vals[@]}"; do
      k="${kv%%=*}"; v="${kv#*=}"
      for f in $FILES; do
        [ -f "$f" ] || continue
        if [ "$k" = "EXTRA_ARGS" ]; then update_file "$f" "$k" "\"$v\""; else update_file "$f" "$k" "$v"; fi
      done
    done
    print_all
    ;;
  *)
    echo "未知命令: $cmd"; exit 1;;
esac
