package com.localai.llamamanager

import android.util.Base64
import java.util.concurrent.TimeUnit

/**
 * 通过设备既有 root（APatch su）以 Termux 用户 uid 10324 执行手机端 ~/ai/scripts 脚本。
 * 命令经两层 base64 传递，避免多层 shell 引号转义问题；与 mac-scripts/tmx.sh 行为保持一致。
 */
object RootRunner {
    private const val TERMUX_HOME = "/data/data/com.termux/files/home"
    private const val TERMUX_PREFIX = "/data/data/com.termux/files/usr"
    private const val TERMUX_UID = "10324"

    data class Result(val exitCode: Int, val stdout: String, val stderr: String) {
        val ok: Boolean get() = exitCode == 0
        val text: String get() = buildString {
            append(stdout.trim())
            if (stderr.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append("[stderr] ").append(stderr.trim())
            }
        }
    }

    /** 检测 root 是否可用（App 是否已在 APatch/Magisk 中授权） */
    fun checkRoot(): Result = execRoot("id", 10)

    /** 以 Termux 用户身份执行 ~/ai 下脚本 */
    fun runTermux(cmd: String, timeoutSec: Long = 30): Result {
        val b64 = Base64.encodeToString(cmd.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val env = "HOME=$TERMUX_HOME PREFIX=$TERMUX_PREFIX " +
            "TMPDIR=$TERMUX_PREFIX/tmp " +
            "PATH=$TERMUX_PREFIX/bin:/system/bin " +
            "LD_LIBRARY_PATH=$TERMUX_PREFIX/lib " +
            "LANG=en_US.UTF-8 TERM=xterm-256color"
        val inner = "su $TERMUX_UID -c 'echo $b64 | base64 -d | env $env $TERMUX_PREFIX/bin/bash'"
        val b64Inner = Base64.encodeToString(inner.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return execRoot("echo $b64Inner | base64 -d | sh", timeoutSec)
    }

    private fun execRoot(script: String, timeoutSec: Long): Result {
        return try {
            // -M 切换到全局 mount namespace，使子进程能看到 Termux 目录与 /data/local/tmp 下的 OpenCL 二进制
            val pb = ProcessBuilder("su", "-M", "-c", script)
            pb.redirectErrorStream(false)
            val p = pb.start()
            val out = StringBuilder()
            val err = StringBuilder()
            val t1 = Thread {
                p.inputStream.bufferedReader(Charsets.UTF_8).use { r ->
                    r.forEachLine { out.append(it).append('\n') }
                }
            }
            val t2 = Thread {
                p.errorStream.bufferedReader(Charsets.UTF_8).use { r ->
                    r.forEachLine { err.append(it).append('\n') }
                }
            }
            t1.start(); t2.start()
            val finished = p.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!finished) {
                p.destroyForcibly()
                t1.join(1500); t2.join(1500)
                Result(-1, out.toString(), err.toString() + "\n[超时 ${timeoutSec}s]")
            } else {
                t1.join(2000); t2.join(2000)
                Result(p.exitValue(), out.toString(), err.toString())
            }
        } catch (e: Exception) {
            Result(-1, "", "执行 su 失败：${e.message}\n请确认已在 APatch/Magisk 中授权本应用 root 权限")
        }
    }
}
