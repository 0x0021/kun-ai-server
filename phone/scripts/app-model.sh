#!/data/data/com.termux/files/usr/bin/bash
# 供 Android 管理端 App 调用：模型管理（列出/下载/删除/切换当前模型）
# 用法:
#   app-model.sh list                        已下载模型 M|file|size|is_current + 目录 P|... + 磁盘 D|free|total + 任务 S|file|state|bytes
#   app-model.sh download <filename> [ms|hf]  从官方源后台下载（断点续传 + SHA256 校验），立即返回
#   app-model.sh cancel <filename>           取消下载（保留 .part 以便续传）
#   app-model.sh delete <filename>           删除已下载模型（不可删当前正在使用的模型）
#   app-model.sh select <filename>           切换 MODEL 并重启服务（保留当前后端）
set -u
AI="$HOME/ai"
MODELS="$AI/models"
CFG_DIR="$AI/config"
DL="$AI/logs/model-dl"
mkdir -p "$MODELS" "$DL"

# 多厂商多规格 GGUF 目录（按体积升序，方便不同内存设备选配；SHA256 与 HF LFS 一致）
# 格式：filename|size|sha256|repo
CATALOG="Qwen3-0.6B-Q4_K_M.gguf|396705472|ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a|unsloth/Qwen3-0.6B-GGUF
gemma-3-1b-it-Q4_K_M.gguf|806058272|8270790f3ab69fdfe860b7b64008d9a19986d8df7e407bb018184caa08798ebd|unsloth/gemma-3-1b-it-GGUF
Llama-3.2-1B-Instruct-Q4_K_M.gguf|807694368|3f5a22426976ab26cfe84dba63c1d08391717abb1af893e10f1b2968d862dcc1|unsloth/Llama-3.2-1B-Instruct-GGUF
Qwen3-1.7B-Q4_K_M.gguf|1107409472|b139949c5bd74937ad8ed8c8cf3d9ffb1e99c866c823204dc42c0d91fa181897|unsloth/Qwen3-1.7B-GGUF
DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf|1117321312|f3bdf9cf31dee4b57ae4e455a1cb0d01b5c2c1b50d72d3112141c195506c2840|unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF
Qwen3.5-2B-Q4_K_M.gguf|1280835840|aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223|unsloth/Qwen3.5-2B-GGUF
SmolLM3-3B-Q4_K_M.gguf|1915306528|4de907d2d388a5508fb7cb443a06effe14cce3518b0a78d3bdd9e74d9edce989|unsloth/SmolLM3-3B-GGUF
Llama-3.2-3B-Instruct-Q4_K_M.gguf|2019377600|6c99cc00ae910f6a532a80022cb4bc1939094527a089c29294b841c0bd87f74d|unsloth/Llama-3.2-3B-Instruct-GGUF
gemma-3-4b-it-Q4_K_M.gguf|2489894016|04a43a22e8d2003deda5acc262f68ec1005fa76c735a9962a8c77042a74a7d19|unsloth/gemma-3-4b-it-GGUF
Phi-4-mini-instruct-Q4_K_M.gguf|2491874272|88c00229914083cd112853aab84ed51b87bdf6b9ce42f532d8c85c7c63b1730a|unsloth/Phi-4-mini-instruct-GGUF
Qwen3-4B-Q4_K_M.gguf|2497281312|f6f851777709861056efcdad3af01da38b31223a3ba26e61a4f8bf3a2195813a|unsloth/Qwen3-4B-GGUF
Qwen3.5-4B-Q4_K_M.gguf|2740937888|00fe7986ff5f6b463e62455821146049db6f9313603938a70800d1fb69ef11a4|unsloth/Qwen3.5-4B-GGUF
Qwen3-8B-Q4_K_M.gguf|5027784512|120307ba529eb2439d6c430d94104dabd578497bc7bfe7e322b5d9933b449bd4|unsloth/Qwen3-8B-GGUF
Qwen3.5-9B-Q4_K_M.gguf|5680522464|03b74727a860a56338e042c4420bb3f04b2fec5734175f4cb9fa853daf52b7e8|unsloth/Qwen3.5-9B-GGUF"

ok_name() {
  local f="${1:-}"
  case "$f" in
    *.gguf) : ;; *) return 1 ;;
  esac
  case "$f" in
    *[/\\]*|*..*|"") return 1 ;;
  esac
  case "$f" in
    *[!A-Za-z0-9._-]*) return 1 ;;
  esac
  return 0
}

cat_field() { # filename -> 输出整行目录记录；不在目录则返回 1
  printf '%s\n' "$CATALOG" | awk -F'|' -v f="$1" '$1==f {print; found=1} END{exit !found}'
}

current_model_path() {
  local m
  m=$(grep -E '^MODEL=' "$CFG_DIR/server.env" 2>/dev/null | tail -1 | cut -d= -f2- | tr -d '"')
  m="${m//\$HOME/$HOME}"
  printf '%s' "$m"
}

cur_base=$(basename "$(current_model_path)")

cmd="${1:-list}"
case "$cmd" in
  list)
    cur_model=$(current_model_path)
    for f in "$MODELS"/*.gguf; do
      [ -e "$f" ] || continue
      bn=$(basename "$f")
      sz=$(stat -c %s "$f" 2>/dev/null || echo 0)
      ic=0; [ "$f" = "$cur_model" ] && ic=1
      echo "M|$bn|$sz|$ic"
    done
    printf '%s\n' "$CATALOG" | while IFS='|' read -r fn sz sha repo; do
      echo "P|$fn|$sz|$repo"
    done
    read -r kfree ktot < <(df -k "$MODELS" 2>/dev/null | awk 'NR==2 {print $4, $2}')
    fsz=$(( ${kfree:-0} * 1024 )); ftot=$(( ${ktot:-0} * 1024 ))
    echo "D|${fsz:-0}|${ftot:-0}"
    for s in "$DL"/*.state; do
      [ -e "$s" ] || continue
      bn=$(basename "$s" .state)
      st=$(cat "$s" 2>/dev/null)
      part="$MODELS/$bn.part"
      done_f="$MODELS/$bn"
      if [ "$st" = "done" ] && [ -f "$done_f" ]; then
        b=$(stat -c %s "$done_f" 2>/dev/null || echo 0)
      elif [ -f "$part" ]; then
        b=$(stat -c %s "$part" 2>/dev/null || echo 0)
      else
        b=0
      fi
      echo "S|$bn|$st|$b"
    done
    ;;
  download)
    fn="${2:-}"
    mirror="${3:-ms}"
    ok_name "$fn" || { echo "非法文件名"; exit 1; }
    row=$(cat_field "$fn") || { echo "不在官方目录内，拒绝下载"; exit 1; }
    [ -f "$MODELS/$fn" ] && { echo "已存在该模型"; exit 1; }
    IFS='|' read -r _ csize csha repo <<< "$row"
    st=$(cat "$DL/$fn.state" 2>/dev/null || true)
    if [ "$st" = "downloading" ] || [ "$st" = "verifying" ]; then
      # 检查进程是否真活着；不在则允许重启
      pid=$(cat "$DL/$fn.pid" 2>/dev/null || true)
      if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
        echo "下载已在进行"; exit 0
      fi
    fi
    # 磁盘空间预检：可用空间需 > 文件大小 + 1GB
    need=$((csize + 1073741824))
    avail_kb=$(df -k "$MODELS" 2>/dev/null | awk 'NR==2 {print $4}'); avail=$(( ${avail_kb:-0} * 1024 ))
    if [ -n "$avail" ] && [ "$avail" -lt "$need" ]; then
      echo "磁盘空间不足（需要约 $((need/1073741824)) GB 含余量）"; exit 1
    fi
    if [ "$mirror" = "hf" ]; then
      url="https://huggingface.co/$repo/resolve/main/$fn"
    else
      mirror="ms"
      url="https://modelscope.cn/models/$repo/resolve/master/$fn"
    fi
    # 后台下载子脚本（脱离 App 会话运行）
    cat > "$DL/$fn.worker.sh" <<WORKER_EOF
#!/data/data/com.termux/files/usr/bin/bash
export HOME="$HOME" PREFIX="$PREFIX" TMPDIR="$PREFIX/tmp" PATH="$PREFIX/bin" LD_LIBRARY_PATH="$PREFIX/lib"
MODELS="$MODELS"; DL="$DL"
echo \$\$ > "$DL/$fn.pid"
echo "downloading" > "$DL/$fn.state"
url="$url"; part="$MODELS/$fn.part"; final="$MODELS/$fn"
for try in 1 2 3; do
  curl -L -C - --connect-timeout 20 -o "\$part" "\$url"
  rc=\$?
  if [ \$rc -eq 0 ]; then break; fi
  echo "downloading" > "$DL/$fn.state"
  sleep 3
done
if [ \$rc -ne 0 ]; then echo "error:下载失败(rc=\$rc)" > "$DL/$fn.state"; exit 1; fi
echo "verifying" > "$DL/$fn.state"
got=\$(sha256sum "\$part" 2>/dev/null | awk '{print \$1}')
if [ "\$got" = "$csha" ]; then
  mv -f "\$part" "\$final"
  echo "done" > "$DL/$fn.state"
  exit 0
else
  echo "error:SHA256 校验不一致，已保留临时文件可重试" > "$DL/$fn.state"
  exit 2
fi
WORKER_EOF
    chmod 700 "$DL/$fn.worker.sh"
    if [ "${4:-}" = "dry" ]; then
      bash -n "$DL/$fn.worker.sh" && { echo "dry: worker 语法正确 ($url)"; rm -f "$DL/$fn.worker.sh"; exit 0; }
      echo "dry: worker 语法错误"; exit 1
    fi
    nohup "$DL/$fn.worker.sh" >/dev/null 2>&1 < /dev/null &
    echo "started: $fn (mirror=$mirror)"
    ;;
  cancel)
    fn="${2:-}"
    ok_name "$fn" || { echo "非法文件名"; exit 1; }
    pid=$(cat "$DL/$fn.pid" 2>/dev/null || true)
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      pkill -P "$pid" 2>/dev/null
      kill "$pid" 2>/dev/null
      sleep 1
      kill -9 "$pid" 2>/dev/null
      # 兜底杀子 curl（按 part 路径匹配，避免误杀）
      pkill -f "$fn.part" 2>/dev/null
    fi
    echo "cancelled" > "$DL/$fn.state"
    echo "cancelled"
    ;;
  delete)
    fn="${2:-}"
    ok_name "$fn" || { echo "非法文件名"; exit 1; }
    [ -f "$MODELS/$fn" ] || { echo "文件不存在"; exit 1; }
    [ "$fn" = "$cur_base" ] && { echo "该模型正在使用，不能删除（请先切换到其他模型）"; exit 1; }
    st=$(cat "$DL/$fn.state" 2>/dev/null || true)
    [ "$st" = "downloading" ] && { echo "该模型正在下载，请先取消"; exit 1; }
    rm -f "$MODELS/$fn" "$DL/$fn.state"
    echo "deleted: $fn"
    ;;
  select)
    fn="${2:-}"
    ok_name "$fn" || { echo "非法文件名"; exit 1; }
    [ -f "$MODELS/$fn" ] || { echo "模型文件不存在"; exit 1; }
    # 生成别名：取小写、去掉量化后缀，如 Qwen3.5-4B-Q4_K_M.gguf -> qwen3.5-4b
    alias_name=$(printf '%s' "$fn" | sed 's/\.gguf$//' | sed -E 's/-(Q[0-9A-Z_]+|[0-9]+bit)(-.+)?$//I' | tr 'A-Z' 'a-z')
    mpath="$MODELS/$fn"
    for envf in server.env server-opencl.env server-turnip.env server-cpu.env; do
      f="$CFG_DIR/$envf"
      [ -f "$f" ] || continue
      tmp="${f}.tmp"
      awk -v m="$mpath" -v a="$alias_name" '
        /^MODEL=/ {print "MODEL=\"" m "\""; next}
        /^ALIAS=/ {print "ALIAS=\"" a "\""; next}
        {print}
      ' "$f" > "$tmp" && mv -f "$tmp" "$f"
      chmod 644 "$f"
    done
    cur_backend=$(grep -E '^BACKEND=' "$CFG_DIR/server.env" | tail -1 | cut -d= -f2- | tr -d '"')
    [ -z "$cur_backend" ] && cur_backend="turnip"
    "$AI/scripts/stop.sh" >/dev/null 2>&1
    if out=$("$AI/scripts/start.sh" "$cur_backend" 2>&1); then
      echo "switched: $fn (backend=$cur_backend, alias=$alias_name)"
      echo "$out" | tail -2
    else
      echo "模型已切换但重启失败，尝试 CPU 回退"
      "$AI/scripts/start.sh" cpu 2>&1 | tail -3
      exit 1
    fi
    ;;
  *)
    echo "未知命令: $cmd"; exit 1
    ;;
esac
