# Kun AI Server

把 Android 手机变成 7×24 小时局域网 OpenAI 兼容推理服务器。基于 Termux + llama.cpp + GGUF，不刷机、不解锁 Bootloader、不改分区、不关 SELinux；配套原生管理 App。

## 特性

- **三种后端**：Turnip Vulkan（免 root）/ OpenCL / CPU，一键切换
- **模型目录**：14 款 Qwen / Llama / Gemma / DeepSeek / Phi / SmolLM（0.6B~9B），断点续传 + SHA256 校验
- **7×24 在线**：看门狗自愈、息屏保活、APatch 开机自启
- **管理 App**：状态 / 日志 / 参数 / API 测试 / 模型管理，亮暗主题，横竖屏适配
- **仅限局域网**：Bearer API Key 只存手机、不写日志，服务监听 `0.0.0.0:8080`

## 快速开始

需要 Android 10+ 手机（建议 ≥ 8GB RAM）、Termux、adb 与 root。

```bash
./scripts/sync-phone.sh                                        # 推送脚本到手机
adb shell 'echo -n "your-random-key" > ~/ai/config/api_key'    # 生成 API Key
adb shell '~/ai/scripts/start.sh turnip'                       # 启动（默认 Vulkan）
curl http://<手机IP>:8080/health                                # 健康检查

cd android-app && ./build.sh && adb install -r app/build/outputs/apk/debug/app-debug.apk
```

客户端接入：Base URL `http://<手机IP>:8080/v1`，API Key 即 `~/ai/config/api_key`，模型默认 `qwen3.5-4b`。

## 模型怎么选

| 内存 | 推荐 |
|---|---|
| 6–8 GB | Qwen3.5-2B / Llama-3.2-3B / SmolLM3-3B |
| 10 GB+ | Qwen3.5-4B（推荐主力） |
| 12 GB+ | Qwen3.5-9B / Qwen3-8B |

`CTX_SIZE` 默认 65536（约 3.3GB RSS），按可用内存调小。

## 安全边界

- 不刷机、不解锁 Bootloader、不改 `/vendor`、不关 SELinux
- 服务与看门狗以 root 常驻以抵御厂商后台清理
- API Key 仅存手机本地，App 内掩码显示，不写日志；请勿把 8080 映射到公网

## 许可

[MIT](LICENSE)
