package com.localai.llamamanager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ConfigTab(
    status: ServerStatus,
    infer: InferParams,
    onInferChange: (InferParams) -> Unit,
    onApplyService: (List<String>, String) -> Unit,
    onResetService: (String) -> Unit,
    onSnackbar: (String) -> Unit,
    busy: String?
) {
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf(ServerConfig()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        cfg = withContext(Dispatchers.IO) { ApiClient.fetchConfig() }
        loading = false
    }

    val scroll = rememberScrollState()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ===== 服务启动参数 =====
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Ds.radius),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(Modifier.padding(Ds.gutter + 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Save, null, tint = Primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("服务启动参数", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    Chip("需重启生效", Primary)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "修改 server.env 等配置后需重启服务生效；参数带范围校验，可一键恢复推荐默认。",
                    fontSize = 11.sp, color = TextSub
                )
                Spacer(Modifier.height(10.dp))

                if (loading) {
                    Text("读取配置中…", fontSize = 12.sp, color = TextSub)
                } else {
                    NumField("上下文长度 CTX_SIZE", cfg.ctxSize, "512 ~ 65536", 512..65536) { cfg = cfg.copy(ctxSize = it) }
                    NumField("计算线程 THREADS", cfg.threads, "1 ~ 8", 1..8) { cfg = cfg.copy(threads = it) }
                    NumField("批处理线程 THREADS_BATCH", cfg.threadsBatch, "1 ~ 8", 1..8) { cfg = cfg.copy(threadsBatch = it) }
                    NumField("并发槽 PARALLEL", cfg.parallel, "1 ~ 4", 1..4) { cfg = cfg.copy(parallel = it) }
                    NumField("GPU 卸载层数 N_GPU_LAYERS", cfg.nGpuLayers, "0 ~ 99（CPU 填 0）", 0..99) { cfg = cfg.copy(nGpuLayers = it) }

                    Spacer(Modifier.height(6.dp))
                    Text("Flash Attention（-fa）", fontSize = 11.sp, color = TextSub)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("-fa 1", "-fa 0", "").forEach { fa ->
                            FilterChip(
                                selected = cfg.extraArgs == fa,
                                onClick = { cfg = cfg.copy(extraArgs = fa) },
                                label = { Text(if (fa.isEmpty()) "关闭" else fa, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Primary.copy(alpha = 0.25f),
                                    selectedLabelColor = Primary,
                                    containerColor = FieldBg, labelColor = TextSub
                                )
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = cfg.extraArgs == "-fa 0",
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(120))
                    ) {
                        Text(
                            if (status.backend == "opencl")
                                "⚠ 实测 Adreno 730 OpenCL 驱动 -fa 0 会输出乱码，请谨慎"
                            else "⚠ -fa 0 仅在 Vulkan(Turnip) 下实测正常；OpenCL 下会输出乱码",
                            fontSize = 10.sp, color = Warning
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    if (cfg.rawError.isNotBlank()) {
                        Text(cfg.rawError, fontSize = 11.sp, color = Danger)
                        Spacer(Modifier.height(6.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val err = validateConfig(cfg)
                                if (err != null) {
                                    onSnackbar(err)
                                } else {
                                    val args = listOf(
                                        "CTX_SIZE=${cfg.ctxSize}",
                                        "THREADS=${cfg.threads}",
                                        "THREADS_BATCH=${cfg.threadsBatch}",
                                        "PARALLEL=${cfg.parallel}",
                                        "N_GPU_LAYERS=${cfg.nGpuLayers}",
                                        "EXTRA_ARGS=${cfg.extraArgs}"
                                    )
                                    val b = status.backend.takeIf { it in listOf("turnip", "opencl", "cpu") } ?: "turnip"
                                    onApplyService(args, b)
                                }
                            },
                            enabled = busy == null,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary.copy(alpha = 0.22f), contentColor = Primary)
                        ) {
                            Icon(Icons.Filled.RestartAlt, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("保存并重启生效", fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            val b = status.backend.takeIf { it in listOf("turnip", "opencl", "cpu") } ?: "turnip"
                            onResetService(b)
                            onSnackbar("正在恢复推荐默认并重启服务…")
                        },
                        enabled = busy == null
                    ) { Text("恢复推荐默认并重启", fontSize = 11.sp) }
                }
            }
        }

        // ===== 推理请求参数 =====
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Ds.radius),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(Modifier.padding(Ds.gutter + 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = Success, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("推理请求参数", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    Chip("即时生效", Success)
                }
                Spacer(Modifier.height(4.dp))
                Text("仅作用于 App 内「API 测试 → Chat 补全」的请求体，不改变服务端进程。", fontSize = 11.sp, color = TextSub)
                Spacer(Modifier.height(10.dp))

                NumField("Temperature 温度", infer.temperature.toString(), "0.0 ~ 2.0", null) { v ->
                    v.toFloatOrNull()?.let { if (it in 0f..2f) onInferChange(infer.copy(temperature = it)) }
                }
                NumField("Top P 核采样", infer.topP.toString(), "0.1 ~ 1.0", null) { v ->
                    v.toFloatOrNull()?.let { if (it in 0.1f..1f) onInferChange(infer.copy(topP = it)) }
                }
                NumField("Max Tokens 最大输出", infer.maxTokens.toString(), "16 ~ 2048", 16..2048) { v ->
                    v.toIntOrNull()?.let { if (it in 16..2048) onInferChange(infer.copy(maxTokens = it)) }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("enable_thinking 思考模式", fontSize = 12.sp, color = TextMain)
                        Text("关闭可显著降低首 token 延迟", fontSize = 10.sp, color = TextSub)
                    }
                    Switch(
                        checked = infer.enableThinking,
                        onCheckedChange = { onInferChange(infer.copy(enableThinking = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Primary, checkedTrackColor = Primary.copy(alpha = 0.4f))
                    )
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { onInferChange(InferParams()) }) { Text("恢复默认推理参数", fontSize = 11.sp) }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

private fun validateConfig(cfg: ServerConfig): String? {
    val ctx = cfg.ctxSize.toIntOrNull() ?: return "CTX_SIZE 必须为整数"
    if (ctx !in 512..65536) return "CTX_SIZE 需在 512~65536"
    val t = cfg.threads.toIntOrNull() ?: return "THREADS 必须为整数"
    if (t !in 1..8) return "THREADS 需在 1~8"
    val tb = cfg.threadsBatch.toIntOrNull() ?: return "THREADS_BATCH 必须为整数"
    if (tb !in 1..8) return "THREADS_BATCH 需在 1~8"
    val p = cfg.parallel.toIntOrNull() ?: return "PARALLEL 必须为整数"
    if (p !in 1..4) return "PARALLEL 需在 1~4"
    val n = cfg.nGpuLayers.toIntOrNull() ?: return "N_GPU_LAYERS 必须为整数"
    if (n !in 0..99) return "N_GPU_LAYERS 需在 0~99"
    return null
}

@Composable
private fun NumField(
    label: String, value: String, hint: String, range: IntRange?, onValue: (String) -> Unit
) {
    CompactTextField(
        value = value, onValueChange = onValue,
        label = label, placeholder = hint, height = 34.dp,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
        )
    )
}
