package com.localai.llamamanager

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class ApiResult(val code: Int, val elapsedMs: Long, val body: String) {
    val ok: Boolean get() = code == 200
}

object ApiClient {
    private const val LOCAL = "http://127.0.0.1"

    fun fetchStatus(): ServerStatus {
        val r = RootRunner.runTermux("~/ai/scripts/app-status.sh", 25)
        return if (r.ok) {
            ServerStatus.parse(r.stdout)
        } else {
            ServerStatus(rawError = r.text.ifBlank { "状态采集失败" })
        }
    }

    /** 聚合全部日志：LOG|<来源>|<原始行> */
    fun fetchLogs(limitPerFile: Int = 300): List<LogEntry> {
        val r = RootRunner.runTermux("~/ai/scripts/app-logs.sh $limitPerFile", 30)
        if (!r.ok) return listOf(LogEntry("error", LogLevel.ERROR, r.text.ifBlank { "日志读取失败" }))
        return r.stdout.lineSequence().mapNotNull { line ->
            if (!line.startsWith("LOG|")) return@mapNotNull null
            val parts = line.split("|", limit = 3)
            if (parts.size < 3) return@mapNotNull null
            val source = parts[1]
            val text = parts[2]
            val level = detectLevel(text)
            LogEntry(source, level, text)
        }.toList()
    }

    private fun detectLevel(text: String): LogLevel {
        val low = text.lowercase()
        return when {
            low.contains("error") || low.contains("failed") || low.contains("abort") ||
                low.contains("exception") || low.contains("fatal") -> LogLevel.ERROR
            low.contains("warn") || low.contains("stale") || low.contains("timeout") ||
                low.contains("refused") -> LogLevel.WARN
            low.contains("print_timing") || low.contains("tokens per second") ||
                low.contains("eval time") || low.contains("prompt eval") ||
                low.contains("slot release") || low.contains("slot stats") -> LogLevel.TIMING
            low.contains("started") || low.contains("stopped") || low.contains("health ok") ||
                low.contains("watchdog") || low.contains("http 200") -> LogLevel.EVENT
            else -> LogLevel.INFO
        }
    }

    fun fetchConfig(): ServerConfig {
        val r = RootRunner.runTermux("~/ai/scripts/app-config.sh get", 15)
        return if (r.ok) ServerConfig.parse(r.stdout)
        else ServerConfig(rawError = r.text.ifBlank { "配置读取失败" })
    }

    /** 写入启动参数并返回最新配置 */
    fun applyConfig(args: List<String>): ServerConfig {
        val cmd = "~/ai/scripts/app-config.sh set " + args.joinToString(" ") { "'$it'" }
        val r = RootRunner.runTermux(cmd, 20)
        return if (r.ok) ServerConfig.parse(r.stdout)
        else ServerConfig(rawError = r.text.ifBlank { "参数写入失败" })
    }

    fun resetConfig(backend: String): ServerConfig {
        val b = backend.takeIf { it in listOf("turnip", "opencl", "cpu") } ?: "turnip"
        val r = RootRunner.runTermux("~/ai/scripts/app-config.sh reset $b", 20)
        return if (r.ok) ServerConfig.parse(r.stdout)
        else ServerConfig(rawError = r.text.ifBlank { "恢复默认失败" })
    }

    fun readApiKey(): String =
        RootRunner.runTermux("cat ~/ai/config/api_key", 10).stdout.trim()

    fun health(port: String = "8080"): ApiResult =
        request("GET", "$LOCAL:$port/health", null, null)

    fun models(port: String, key: String): ApiResult =
        request("GET", "$LOCAL:$port/v1/models", key, null)

    fun chat(port: String, key: String, prompt: String, p: InferParams, model: String = "qwen3.5-4b"): ApiResult {
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", org.json.JSONArray().apply {
                put(JSONObject().put("role", "user").put("content", prompt))
            })
            put("temperature", p.temperature.toDouble())
            put("top_p", p.topP.toDouble())
            put("max_tokens", p.maxTokens)
            put("chat_template_kwargs", JSONObject().put("enable_thinking", p.enableThinking))
        }.toString()
        return request("POST", "$LOCAL:$port/v1/chat/completions", key, payload)
    }

    private fun request(method: String, url: String, key: String?, body: String?): ApiResult {
        val t0 = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 5000
            conn.readTimeout = 120000
            if (!key.isNullOrBlank()) conn.setRequestProperty("Authorization", "Bearer $key")
            if (body != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { readLimited(it, 1200) } ?: ""
            ApiResult(code, System.currentTimeMillis() - t0, text)
        } catch (e: Exception) {
            ApiResult(0, System.currentTimeMillis() - t0, "请求失败：${e.message}")
        } finally {
            conn?.disconnect()
        }
    }

    private fun readLimited(reader: BufferedReader, limit: Int): String {
        val sb = StringBuilder()
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            sb.append(line).append('\n')
            if (sb.length >= limit) {
                sb.append("…（已截断）")
                break
            }
        }
        return sb.toString().trim()
    }
}
