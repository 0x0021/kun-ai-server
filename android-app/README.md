# Kun AI Server · 管理端 App

原生 Android 管理端（Kotlin + Jetpack Compose / Material 3），用于管理手机上的 `llama.cpp` 推理服务。

## 功能

- **状态**：运行状态、健康检查、看门狗、息屏保活、资源与温度、局域网接入（含密钥掩码复制）
- **日志**：服务端日志实时查看与关键字搜索
- **参数**：服务启动参数（CTX_SIZE / 线程 / GPU 层等，带范围校验）与推理请求参数
- **API**：本地 health / models / Chat 快速测试
- **模型**：多厂商多规格 GGUF 目录、下载（断点续传 + SHA256 校验）、切换与删除
- **设置**：亮/暗/自动主题与配色、后端切换、保活开关、开机自启、维护、关于

## 构建

```bash
./build.sh                 # 使用项目内便携工具链
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

若本机已有 `JAVA_HOME` 与 `ANDROID_HOME`，可直接运行 `gradle assembleDebug`。

详见项目根目录 [README.md](../README.md)。
