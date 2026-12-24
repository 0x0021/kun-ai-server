#!/data/data/com.termux/files/usr/bin/bash
# 开机自启脚本（APatch root，/data/adb/service.d/）的安装/卸载/状态查询
# 用法: app-autostart.sh [status|install|remove]
set -u
TERMUX_HOME=/data/data/com.termux/files/home
if [ -z "${AI_DIR:-}" ]; then
  if [ -d "$TERMUX_HOME/ai" ]; then
    AI_DIR="$TERMUX_HOME/ai"
  else
    AI_DIR="${HOME:-/root}/ai"
  fi
fi
SRC="$AI_DIR/scripts/boot-root-service.sh"
DST=/data/adb/service.d/start-ai-server.sh

case "${1:-status}" in
  status)
    if [ -f "$DST" ]; then
      echo "installed"
    else
      echo "missing"
    fi
    ;;
  install)
    if [ ! -r "$SRC" ]; then
      echo "source missing: $SRC" >&2
      exit 1
    fi
    # cat > 覆盖可保留目标文件的 SELinux 上下文（adb_data_file）
    if su -c "cat $SRC > $DST && chmod 755 $DST && chown root:root $DST" 2>/dev/null; then
      echo "installed"
    else
      echo "install failed" >&2
      exit 1
    fi
    ;;
  remove)
    if su -c "rm -f $DST" 2>/dev/null; then
      echo "removed"
    else
      echo "remove failed" >&2
      exit 1
    fi
    ;;
  *)
    echo "usage: app-autostart.sh [status|install|remove]" >&2
    exit 2
    ;;
esac
exit 0
