# Kun AI Server

> 边缘 AI 推理与模型管理平台 — 把 Android 手机变成 7×24 小时局域网 OpenAI 兼容推理服务器。

基于 Termux + llama.cpp + GGUF，无需刷机、解锁 Bootloader、改动分区或关闭 SELinux；配套原生 Android 管理 App，可在局域网内为 Cherry Studio、Open WebUI 等客户端提供 `/v1` 接口。

## 特性

- **三种推理后端**：Turnip Vulkan（免 root）、OpenCL、纯 CPU，一键切换；按设备能力选配
- **多厂商模型目录**：内置 Qwen / Llama / Gemma / DeepSeek / Phi / SmolLM 等 0.6B~9B GGUF，按体积升序，断点续传 + SHA256 校验
- **7×24 在线**：看门狗自检自愈、息屏保活（Wi-Fi / Doze / WakeLock）、APatch root 开机自启
- **产品级管理 App**：状态 / 日志 / 参数 / API 测试 / 模型管理，亮暗主题与配色，横竖屏适配，逐级返回
- **局域网鉴权**：Bearer API Key 仅存于手机，不写日志；服务仅监听局域网，不暴露公网

## 目录结构

```
├── android-app/       # 原生管理 App（Kotlin + Jetpack Compose / Material 3）
├── phone/
│   ├── config/        # 服务端 env 模板（turnip / opencl / cpu）
│   ├── patches/       # 编译期 shaderc CMake 补丁
│   └── scripts/       # 服务启停、看门狗、保活、模型管理、状态采集等
├── patches/           # Termux Vulkan 编译补丁
└── scripts/           # 电脑端部署与测试辅助脚本
```

## 快速开始

### 前置条件

- 一部 Android 10+ 手机（推荐 ≥ 8GB RAM，骁龙 Adreno GPU 可启用 Vulkan / OpenCL 加速）
- 安装 [Termux](https://github.com/termux/termux-app)、[Termux:Boot](https://github.com/termux/termux-boot)
- 在 Termux 内安装 `llama.cpp`（Turnip 后端需 `mesa-vulkan-icd-freedreno`、`vulkan-loader-generic`）

### 部署

```bash
# 1. 推送配置与脚本到手机（需 adb 与 root）
./scripts/sync-phone.sh

# 2. 生成 API Key（仅存手机，勿提交）
adb shell 'echo -n "your-random-key" > ~/ai/config/api_key'

# 3. 启动服务（默认 Turnip Vulkan）
adb shell '~/ai/scripts/start.sh turnip'
```

服务默认监听 `0.0.0.0:8080`，健康检查 `http://<手机IP>:8080/health`。

### 安装管理 App

```bash
cd android-app && ./build.sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`build.sh` 使用项目内便携工具链（JDK 17 / Android SDK / Gradle 8.14.9）；若本机已配置 `JAVA_HOME` 与 `ANDROID_HOME`，可直接运行 `gradle assembleDebug`。

## 客户端接入

任意 OpenAI 兼容客户端：

- Base URL：`http://<手机IP>:8080/v1`
- API Key：手机 `~/ai/config/api_key` 的内容
- 模型 ID：默认 `qwen3.5-4b`（切换模型后自动更新）

## 模型选配

`phone/scripts/app-model.sh` 内置多厂商 GGUF 目录，按体积升序排列，可在 App「模型」页直接下载与切换：

| 体积 | 代表模型 | 适用设备 |
|---|---|---|
| ~0.4–1.1 GB | Qwen3-0.6B / gemma-3-1b / Llama-3.2-1B / DeepSeek-R1-Distill-1.5B | 低内存 / 尝鲜 |
| ~1.2–2.5 GB | Qwen3.5-2B / Qwen3-1.7B / SmolLM3-3B / Llama-3.2-3B / gemma-3-4b / Phi-4-mini / Qwen3-4B | 主流手机 |
| ~2.6–5.3 GB | Qwen3.5-4B / Qwen3-8B / Qwen3.5-9B | ≥ 12GB RAM |

上下文长度 `CTX_SIZE` 会线性增加 KV cache 与内存占用，请按设备可用内存调整。

## 安全说明

- 服务与看门狗以 root 常驻以抵御厂商后台清理；不修改 `/vendor`、不关闭 SELinux、不刷机
- API Key 仅保存在手机本地 `~/ai/config/api_key`，App 内默认掩码显示，不写入日志或报告
- 请勿将 8080 端口映射到公网；仅在可信局域网内使用

## 许可

[MIT](LICENSE)
