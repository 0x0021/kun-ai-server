package com.localai.llamamanager

data class ServerStatus(
    val pid: String = "",
    val running: Boolean = false,
    val watchdog: Boolean = false,
    val watchdogPid: String = "",
    val backend: String = "unknown",
    val ngl: String = "0",
    val port: String = "8080",
    val alias: String = "—",
    val ctx: String = "65536",
    val ip: String = "",
    val health: String = "000",
    val rssMb: Int = 0,
    val memAvailMb: Int = 0,
    val memTotalMb: Int = 0,
    val cpuTempC: Int = 0,
    val gpuTempC: Int = 0,
    val batTempC: Int = 0,
    val skinTempC: Int = 0,
    val load1: String = "",
    val procSec: Long = 0,
    val keyOk: Boolean = false,
    val kaWifi: String = "null",
    val kaDoze: String = "unknown",
    val kaLock: Boolean = false,
    val kaAutostart: Boolean = false,
    val rawError: String = ""
) {
    val baseUrl: String get() = if (ip.isBlank()) "（未获取 IP）" else "http://$ip:$port/v1"
    val healthUrl: String get() = if (ip.isBlank()) "" else "http://$ip:$port/health"
    val healthy: Boolean get() = health == "200"

    /** 息屏保活三道保险是否全部就绪 */
    val keepAliveReady: Boolean
        get() = kaWifi == "0" && kaDoze == "false" && kaLock

    companion object {
        fun parse(text: String): ServerStatus {
            val m = mutableMapOf<String, String>()
            text.lineSequence().forEach { line ->
                val i = line.indexOf('=')
                if (i > 0) m[line.substring(0, i).trim()] = line.substring(i + 1).trim()
            }
            return ServerStatus(
                pid = m["pid"] ?: "",
                running = m["running"] == "1",
                watchdog = m["watchdog"] == "1",
                watchdogPid = m["watchdog_pid"] ?: "",
                backend = m["backend"] ?: "unknown",
                ngl = m["ngl"] ?: "0",
                port = m["port"] ?: "8080",
                alias = m["alias"] ?: "—",
                ctx = m["ctx"] ?: "65536",
                ip = m["ip"] ?: "",
                health = m["health"] ?: "000",
                rssMb = m["rss_mb"]?.toIntOrNull() ?: 0,
                memAvailMb = m["mem_avail_mb"]?.toIntOrNull() ?: 0,
                memTotalMb = m["mem_total_mb"]?.toIntOrNull() ?: 0,
                cpuTempC = m["cpu_temp_c"]?.toIntOrNull() ?: 0,
                gpuTempC = m["gpu_temp_c"]?.toIntOrNull() ?: 0,
                batTempC = m["bat_temp_c"]?.toIntOrNull() ?: 0,
                skinTempC = m["skin_temp_c"]?.toIntOrNull() ?: 0,
                load1 = m["load1"] ?: "",
                procSec = m["proc_sec"]?.toLongOrNull() ?: 0,
                keyOk = m["key_ok"] == "1",
                kaWifi = m["ka_wifi"] ?: "null",
                kaDoze = m["ka_doze"] ?: "unknown",
                kaLock = m["ka_lock"] == "1",
                kaAutostart = m["ka_autostart"] == "1"
            )
        }
    }
}

fun formatDuration(sec: Long): String {
    if (sec <= 0) return "—"
    val d = sec / 86400
    val h = (sec % 86400) / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return when {
        d > 0 -> "${d}天 ${h}小时 ${m}分"
        h > 0 -> "${h}小时 ${m}分 ${s}秒"
        m > 0 -> "${m}分 ${s}秒"
        else -> "${s}秒"
    }
}

/** 允许的日志文件白名单，防止拼接任意路径 */
val LOG_FILES = listOf(
    "service.log", "watchdog.log", "server-opencl.log", "server-turnip.log",
    "server-cpu.log", "server-opencl.stdout.log", "boot.log"
)

/** 后端显示名（App 内统一） */
fun backendLabel(backend: String): String = when (backend) {
    "turnip", "vulkan" -> "VULKAN (TURNIP)"
    "opencl" -> "OPENCL"
    "cpu" -> "CPU"
    else -> backend.uppercase()
}

/** 已知可切换的后端（Vulkan 为默认，OpenCL/CPU 为回退） */
val BACKENDS = listOf(
    "turnip" to "Vulkan",
    "opencl" to "OpenCL",
    "cpu" to "CPU"
)

/** 聚合日志条目：来源 + 级别 + 原始文本 */
data class LogEntry(
    val source: String,
    val level: LogLevel,
    val text: String
)

enum class LogLevel(val label: String) {
    ERROR("错误"), WARN("警告"), TIMING("性能"), EVENT("事件"), INFO("信息")
}

/** 服务启动参数（对应 server.env，需重启生效） */
data class ServerConfig(
    val ctxSize: String = "65536",
    val threads: String = "4",
    val threadsBatch: String = "4",
    val parallel: String = "1",
    val nGpuLayers: String = "99",
    val extraArgs: String = "-fa 1",
    val rawError: String = ""
) {
    companion object {
        fun parse(text: String): ServerConfig {
            val m = mutableMapOf<String, String>()
            text.lineSequence().forEach { line ->
                val i = line.indexOf('=')
                if (i > 0) m[line.substring(0, i).trim()] = line.substring(i + 1).trim()
            }
            return ServerConfig(
                ctxSize = m["CTX_SIZE"] ?: "65536",
                threads = m["THREADS"] ?: "4",
                threadsBatch = m["THREADS_BATCH"] ?: "4",
                parallel = m["PARALLEL"] ?: "1",
                nGpuLayers = m["N_GPU_LAYERS"] ?: "99",
                extraArgs = m["EXTRA_ARGS"] ?: "-fa 1"
            )
        }
    }
}

/** 推理请求级参数（仅影响 App 内 Chat 测试） */
data class InferParams(
    val temperature: Float = 0.6f,
    val topP: Float = 0.95f,
    val maxTokens: Int = 128,
    val enableThinking: Boolean = false
)
