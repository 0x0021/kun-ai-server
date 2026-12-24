#!/bin/bash
# 从 Mac 端到端验证手机 API。用法: api_test.sh [host]
HOST="${1:-127.0.0.1}"
PORT=8080
BASE="http://$HOST:$PORT"
KEY_FILE="$(dirname "$0")/../config/api_key"
KEY=$(cat "$KEY_FILE")
CURL=(curl --noproxy "*" -s -m 120)

echo "===== API 端到端测试 $(date '+%F %T') -> $BASE ====="
echo -n "[1] 无认证访问 /v1/models 应 401: "
echo "HTTP $("${CURL[@]}" -o /dev/null -w '%{http_code}' $BASE/v1/models)"
echo -n "[2] 错误 Key 应 401:          "
echo "HTTP $("${CURL[@]}" -o /dev/null -w '%{http_code}' -H 'Authorization: Bearer invalid-key' $BASE/v1/models)"
echo -n "[3] 正确 Key /v1/models 应 200: "
"${CURL[@]}" -o /tmp/models.json -w 'HTTP %{http_code}\n' -H "Authorization: Bearer $KEY" $BASE/v1/models
python3 -c "import json;d=json.load(open('/tmp/models.json'));print('    模型:',[m['id'] for m in d.get('data',[])])"
echo -n "[4] /health: "
"${CURL[@]}" $BASE/health

echo "[5] 非流式 chat completion:"
"${CURL[@]}" -H "Authorization: Bearer $KEY" -H 'Content-Type: application/json' \
  -d '{"model":"qwen3.5-4b","messages":[{"role":"user","content":"用一句话回答：1+1等于几？"}],"max_tokens":48,"chat_template_kwargs":{"enable_thinking":false}}' \
  $BASE/v1/chat/completions | python3 -c "
import json,sys
d=json.load(sys.stdin)
c=d['choices'][0]
print('    回答:',c['message']['content'][:120].replace('\n',' '))
print('    usage:',d.get('usage'))
"

echo "[6] 流式 chat completion:"
"${CURL[@]}" -N -H "Authorization: Bearer $KEY" -H 'Content-Type: application/json' \
  -d '{"model":"qwen3.5-4b","messages":[{"role":"user","content":"从1数到10"}],"max_tokens":64,"stream":true,"chat_template_kwargs":{"enable_thinking":false}}' \
  $BASE/v1/chat/completions > /tmp/stream.txt
python3 - <<'EOF'
import json
chunks=[]; text=""; t0=None
for line in open('/tmp/stream.txt'):
    line=line.strip()
    if not line.startswith('data:'): continue
    p=line[5:].strip()
    if p=='[DONE]': break
    try: d=json.loads(p)
    except: continue
    chunks.append(d)
    delta=d['choices'][0].get('delta',{})
    if delta.get('content'): text+=delta['content']
print('    SSE chunks:',len(chunks),'| 文本:',text[:80].replace('\n',' '))
EOF
echo "===== 测试结束 ====="
