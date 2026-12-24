#!/usr/bin/env python3
"""API 端到端性能测试（真实流式计时）：
   - TTFT：从发出请求到收到第一个 content token 的时间
   - 生成速度：content token 数 / (最后 token 时间 - 第一个 token 时间)
用法: perf_test.py [host] [runs]
"""
import json
import sys
import time
import http.client
import statistics

HOST = sys.argv[1] if len(sys.argv) > 1 else "127.0.0.1"
RUNS = int(sys.argv[2]) if len(sys.argv) > 2 else 3
KEY = open(__file__.rsplit("/", 2)[0] + "/config/api_key").read().strip()
BASE_DIR = __file__.rsplit("/", 2)[0]


def stream_once(prompt, max_tokens):
    conn = http.client.HTTPConnection(HOST, 8080, timeout=300)
    body = json.dumps({
        "model": "qwen3.5-4b",
        "messages": [{"role": "user", "content": prompt}],
        "max_tokens": max_tokens,
        "stream": True,
        "stream_options": {"include_usage": True},
        "chat_template_kwargs": {"enable_thinking": False},
    })
    headers = {"Authorization": "Bearer " + KEY, "Content-Type": "application/json"}
    t0 = time.time()
    conn.request("POST", "/v1/chat/completions", body=body, headers=headers)
    resp = conn.getresponse()
    if resp.status != 200:
        return {"error": resp.status, "body": resp.read()[:200]}
    first = None
    last = None
    ntok = 0
    chars = 0
    usage = None
    while True:
        line = resp.readline()
        if not line:
            break
        line = line.strip()
        if not line.startswith(b"data:"):
            continue
        payload = line[5:].strip()
        if payload == b"[DONE]":
            break
        try:
            d = json.loads(payload)
        except Exception:
            continue
        if d.get("usage"):
            usage = d["usage"]
        ch = d.get("choices") or []
        if not ch:
            continue
        delta = ch[0].get("delta") or {}
        txt = delta.get("content") or ""
        if txt:
            now = time.time()
            if first is None:
                first = now
            last = now
            ntok += 1
            chars += len(txt)
    t_end = time.time()
    conn.close()
    return {
        "ttft": (first - t0) if first else None,
        "total": t_end - t0,
        "gen_tps": (ntok - 1) / (last - first) if (first and last and last > first and ntok > 1) else None,
        "chunks": ntok,
        "chars": chars,
        "usage": usage,
    }


def fmt(r):
    if "error" in r:
        return f"  ERROR http={r['error']} {r.get('body')}"
    ttft = f"{r['ttft']*1000:.0f}ms" if r["ttft"] is not None else "n/a"
    tps = f"{r['gen_tps']:.2f}" if r["gen_tps"] else "n/a"
    out = f"  TTFT={ttft} total={r['total']:.2f}s gen={tps} tok/s chunks={r['chunks']} chars={r['chars']}"
    if r.get("usage"):
        out += f" usage={r['usage']}"
    return out


def main():
    stamp = time.strftime("%Y-%m-%d-%H%M%S")
    out_path = f"{BASE_DIR}/logs/api-perf-{stamp}.txt"
    lines = []

    def emit(s):
        print(s, flush=True)
        lines.append(s)

    emit(f"===== API 性能测试 {time.strftime('%F %T')} -> http://{HOST}:8080 =====")
    emit("--- 短问题 (max_tokens=128) ---")
    short = []
    for _ in range(RUNS):
        r = stream_once("请用三句话介绍杭州。", 128)
        emit(fmt(r))
        short.append(r)
    emit("--- 长问题 (max_tokens=256) ---")
    long_ = []
    for _ in range(2):
        r = stream_once("请详细解释什么是量子纠缠，以及它在量子计算中的作用。", 256)
        emit(fmt(r))
        long_.append(r)

    def stat(name, rs):
        ok = [r for r in rs if r.get("ttft") is not None]
        if not ok:
            return
        tt = [r["ttft"] * 1000 for r in ok]
        tot = [r["total"] for r in ok]
        tp = [r["gen_tps"] for r in ok if r.get("gen_tps")]
        emit(f"SUMMARY {name}: n={len(ok)} TTFT_avg={statistics.mean(tt):.0f}ms "
             f"TTFT_min={min(tt):.0f}ms total_avg={statistics.mean(tot):.2f}s "
             f"gen_avg={statistics.mean(tp):.2f} tok/s" if tp else
             f"SUMMARY {name}: n={len(ok)} TTFT_avg={statistics.mean(tt):.0f}ms")

    stat("short", short)
    stat("long", long_)
    open(out_path, "w").write("\n".join(lines) + "\n")
    print("saved:", out_path)


if __name__ == "__main__":
    main()
