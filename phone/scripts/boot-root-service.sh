#!/system/bin/sh
# APatch root 开机自启脚本（安装于 /data/adb/service.d/start-ai-server.sh，chmod 755）
# 设计原则（安全 / 不阻塞开机 / 不无限重启）：
#   1) 主脚本仅把实际逻辑放到后台子 shell 后立即 exit 0，绝不阻塞 APatch 开机流程
#   2) 等待 /data 解锁与 Termux 目录可读（最多 180s），未解锁则安静退出，不报错循环
#   3) 若服务已在运行（/health 200）则直接退出，避免重复启动
#   4) 默认 Turnip Vulkan，失败回退 CPU；看门狗由 start.sh 自行拉起（30 分钟最多 5 次）
#   5) 日志轮转（>2MB 归档），不打印 API Key
#   6) 卸载：rm /data/adb/service.d/start-ai-server.sh 即完全回退，不触碰任何系统分区/SELinux

LOG=/data/data/com.termux/files/home/ai/logs/boot-root.log
BACKUP=/data/data/com.termux/files/home/ai/logs/boot-root.log.1
HOME_T=/data/data/com.termux/files/home
PREFIX_T=/data/data/com.termux/files/usr
ENV_T="HOME=$HOME_T PREFIX=$PREFIX_T TMPDIR=$PREFIX_T/tmp PATH=$PREFIX_T/bin:/system/bin LD_LIBRARY_PATH=$PREFIX_T/lib LANG=en_US.UTF-8 TERM=xterm-256color"

# 主脚本后台化，立即返回给 APatch
(
  # 日志轮转
  mkdir -p "$HOME_T/ai/logs" 2>/dev/null || exit 0
  if [ -f "$LOG" ] && [ "$(wc -c < "$LOG" 2>/dev/null || echo 0)" -gt 2097152 ]; then
    mv -f "$LOG" "$BACKUP" 2>/dev/null
  fi
  echo "[$(date '+%F %T')] root boot hook fired" >> "$LOG"

  # 1) 等待 /data 解密且 Termux 脚本就绪（最多 180s）
  ready=0
  i=0
  while [ "$i" -lt 90 ]; do
    if [ -r "$HOME_T/ai/config/server.env" ] && [ -x "$HOME_T/ai/scripts/start.sh" ]; then
      ready=1
      break
    fi
    sleep 2
    i=$((i + 1))
  done
  if [ "$ready" != "1" ]; then
    echo "[$(date '+%F %T')] /data not unlocked or Termux scripts missing, abort" >> "$LOG"
    exit 0
  fi
  echo "[$(date '+%F %T')] /data unlocked, scripts ready" >> "$LOG"

  # 1.5) 息屏保活：禁止 Wi-Fi 息屏挂起优化 + 关闭 Doze + 拉起 Termux 前台唤醒锁
  #      （幂等；看门狗每轮还会复查一次，防止被 ColorOS 省电策略复位）
  if [ -x "$HOME_T/ai/scripts/keepalive.sh" ]; then
    AI_DIR="$HOME_T/ai" "$PREFIX_T/bin/bash" "$HOME_T/ai/scripts/keepalive.sh" all >> "$LOG" 2>&1 || true
    echo "[$(date '+%F %T')] keepalive applied" >> "$LOG"
  fi

  # 2) 等待 Wi-Fi 拿到 IPv4（最多 90s；服务监听 0.0.0.0，网络稍后就绪也可服务）
  i=0
  while [ "$i" -lt 45 ]; do
    ip=$(ifconfig wlan0 2>/dev/null | awk '/inet addr:/{split($2,a,":");print a[2]} /inet /{print $2}' | head -1)
    [ -n "$ip" ] && break
    sleep 2
    i=$((i + 1))
  done
  echo "[$(date '+%F %T')] wlan0 ip=${ip:-none}" >> "$LOG"

  # 等开机后系统稳定
  sleep 8

  # 3) 若已在运行则退出（避免重复启动）
  if su 10324 -c "env $ENV_T $PREFIX_T/bin/bash -c 'curl -sf -m 3 http://127.0.0.1:8080/health'" >/dev/null 2>&1; then
    echo "[$(date '+%F %T')] service already healthy, skip" >> "$LOG"
    exit 0
  fi

  # 3.5) 以 root 干净环境拉起 Termux 前台 WakeLock 服务，避免 ColorOS o-kill 把空闲 Termux 清掉并连带杀死 llama-server
  /system/bin/am startservice --user 0 -a com.termux.service_wake_lock com.termux/com.termux.app.TermuxService >> "$LOG" 2>&1 || true
  sleep 2

  # 4) 以 Termux 用户上下文执行 start.sh（start.sh 内部处理 OpenCL 的 su -c 启动）
  echo "[$(date '+%F %T')] launching start.sh (default/turnip(Vulkan))" >> "$LOG"
  if su 10324 -c "env $ENV_T $PREFIX_T/bin/bash $HOME_T/ai/scripts/start.sh" >> "$LOG" 2>&1; then
    echo "[$(date '+%F %T')] start.sh (turnip Vulkan) rc=0" >> "$LOG"
    exit 0
  fi
  echo "[$(date '+%F %T')] turnip Vulkan failed, fallback to cpu" >> "$LOG"
  su 10324 -c "env $ENV_T $PREFIX_T/bin/bash $HOME_T/ai/scripts/stop.sh" >> "$LOG" 2>&1
  su 10324 -c "env $ENV_T $PREFIX_T/bin/bash $HOME_T/ai/scripts/start.sh cpu" >> "$LOG" 2>&1
  echo "[$(date '+%F %T')] fallback start.sh cpu rc=$?" >> "$LOG"
) >/dev/null 2>&1 &
exit 0
