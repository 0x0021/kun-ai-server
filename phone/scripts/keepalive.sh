#!/data/data/com.termux/files/usr/bin/bash
# 息屏保活（Screen-off Keep-Alive）——让手机息屏后 Wi-Fi 不断、llama-server 仍能即时响应
#
# 原理（三道保险，均可逆，不改分区/vendor、不关 SELinux）：
#   1) wifi_suspend_optimizations_enabled=0
#      AOSP 默认允许「息屏时 Wi-Fi 驱动进入低功耗挂起」，ColorOS 在息屏瞬间会下发
#      CMD_SET_SUSPEND_OPT_ENABLED(screen=off)，导致连接被挂断/降频。置 0 即禁止该行为。
#   2) dumpsys deviceidle unforce + disable
#      关闭 Doze（深度空闲）：避免网络被限制、CPU 进入深睡导致请求迟迟不响应。
#   3) Termux 前台 WakeLock 服务
#      持有 PARTIAL_WAKE_LOCK，息屏后 CPU 不进入 suspend，推理请求可立刻被调度。
#
# 用法:
#   keepalive.sh all                      # 按状态文件收敛全部三项（看门狗每轮调用）
#   keepalive.sh wifi|doze|wakelock        # 单独收敛某项
#   keepalive.sh set <item> on|off         # 切换某项并写入状态文件
#   keepalive.sh state                    # 打印当前期望状态
#
# 状态文件 ~/ai/logs/keepalive.state 记录三项期望状态（wifi/doze/lock = 1|0），
# 看门狗每 30 秒调用 keepalive.sh all 时按该状态收敛，
# 因此用户在 App 里关闭某项不会被看门狗覆盖回去。
# 回退: settings put global wifi_suspend_optimizations_enabled 1
#        dumpsys deviceidle enable && dumpsys deviceidle force
set -u
# 以 root 运行时 $HOME=/root，不能用 $HOME 推导 ai 目录；优先用 Termux 目录
TERMUX_HOME=/data/data/com.termux/files/home
if [ -z "${AI_DIR:-}" ]; then
  if [ -d "$TERMUX_HOME/ai" ]; then
    AI_DIR="$TERMUX_HOME/ai"
  else
    AI_DIR="${HOME:-/root}/ai"
  fi
fi
LOG="$AI_DIR/logs/keepalive.log"
STATE="$AI_DIR/logs/keepalive.state"
mkdir -p "$(dirname "$LOG")" 2>/dev/null || true

log() { echo "[$(date '+%F %T')] $*" >> "$LOG" 2>/dev/null || true; }

# 以 root 执行一条 shell 命令串
run_root() {
  if [ "$(id -u)" = "0" ]; then
    /system/bin/sh -c "$1" 2>/dev/null
  else
    su -c "$1" 2>/dev/null
  fi
}

state_get() {
  local item="$1" v
  v=$(grep -E "^${item}=" "$STATE" 2>/dev/null | tail -1 | cut -d= -f2 | tr -d '\r\n ')
  case "$v" in
    0) echo 0 ;;
    *) echo 1 ;;
  esac
}

state_set() {
  local item="$1" val="$2"
  touch "$STATE" 2>/dev/null || true
  if grep -qE "^${item}=" "$STATE" 2>/dev/null; then
    sed -i "s/^${item}=.*/${item}=${val}/" "$STATE" 2>/dev/null || true
  else
    echo "${item}=${val}" >> "$STATE" 2>/dev/null || true
  fi
}

apply_wifi() {
  local want="$1" cur
  cur=$(run_root "settings get global wifi_suspend_optimizations_enabled" | tr -d '\r\n')
  if [ "$want" = "1" ]; then
    if [ "$cur" != "0" ]; then
      run_root "settings put global wifi_suspend_optimizations_enabled 0" >/dev/null
      log "wifi_suspend_optimizations_enabled: ${cur:-null} -> 0 (息屏不再挂起 Wi-Fi)"
    fi
    run_root "settings put global low_power 0" >/dev/null || true
  else
    if [ "$cur" != "1" ]; then
      run_root "settings put global wifi_suspend_optimizations_enabled 1" >/dev/null
      log "wifi_suspend_optimizations_enabled: ${cur:-null} -> 1 (恢复默认：息屏允许挂起 Wi-Fi)"
    fi
  fi
}

apply_doze() {
  local want="$1" st enabled
  st=$(run_root "dumpsys deviceidle | grep -m1 -E 'mLightEnabled='" | tr -d '\r\n')
  case "$st" in
    *"mLightEnabled=false"*) enabled=0 ;;   # 已关闭
    *) enabled=1 ;;
  esac
  if [ "$want" = "1" ] && [ "$enabled" != "0" ]; then
    run_root "dumpsys deviceidle unforce" >/dev/null
    if run_root "dumpsys deviceidle disable" >/dev/null; then
      log "doze disabled (was: ${st:-unknown})"
    else
      log "WARN: dumpsys deviceidle disable 失败"
    fi
  elif [ "$want" = "0" ] && [ "$enabled" != "1" ]; then
    run_root "dumpsys deviceidle enable" >/dev/null
    run_root "dumpsys deviceidle force" >/dev/null
    log "doze enabled (恢复默认：允许深度空闲)"
  fi
}

apply_wakelock() {
  local want="$1" has=0
  run_root "dumpsys power | grep -q 'termux:service-wakelock'" && has=1
  if [ "$want" = "1" ] && [ "$has" != "1" ]; then
    if run_root "env -u LD_LIBRARY_PATH /system/bin/am startservice --user 0 -a com.termux.service_wake_lock com.termux/com.termux.app.TermuxService" >/dev/null; then
      log "termux wakelock re-acquired (息屏保持 CPU 唤醒)"
    fi
  elif [ "$want" = "0" ] && [ "$has" = "1" ]; then
    run_root "env -u LD_LIBRARY_PATH /system/bin/am stopservice --user 0 -a com.termux.service_wake_lock com.termux/com.termux.app.TermuxService" >/dev/null
    log "termux wakelock released (恢复默认：息屏允许 CPU 休眠)"
  fi
}

case "${1:-all}" in
  state)
    echo "wifi=$(state_get wifi) doze=$(state_get doze) lock=$(state_get lock)"
    ;;
  set)
    item="${2:-}"
    val="${3:-1}"
    case "$item" in
      wifi|doze|lock) ;;
      *) echo "usage: keepalive.sh set <wifi|doze|lock> <on|off>" >&2; exit 2 ;;
    esac
    case "$val" in
      on|1|true) want=1 ;;
      off|0|false) want=0 ;;
      *) echo "invalid value: $val" >&2; exit 2 ;;
    esac
    state_set "$item" "$want"
    case "$item" in
      wifi) apply_wifi "$want" ;;
      doze) apply_doze "$want" ;;
      lock) apply_wakelock "$want" ;;
    esac
    echo "$item=$want"
    ;;
  wifi)     apply_wifi "$(state_get wifi)" ;;
  doze)     apply_doze "$(state_get doze)" ;;
  wakelock) apply_wakelock "$(state_get lock)" ;;
  all)
    apply_wifi "$(state_get wifi)"
    apply_doze "$(state_get doze)"
    apply_wakelock "$(state_get lock)"
    ;;
  *)
    echo "usage: keepalive.sh [all|wifi|doze|wakelock|state|set <item> <on|off>]" >&2
    exit 2
    ;;
esac
exit 0
