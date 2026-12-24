package com.localai.llamamanager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ModelItem(
    val name: String,
    val sizeBytes: Long,
    val current: Boolean,
    val catalogRepo: String? = null
)

data class ModelTask(
    val name: String,
    val state: String,
    val bytes: Long
)

data class ModelOverview(
    val models: List<ModelItem> = emptyList(),
    val tasks: List<ModelTask> = emptyList(),
    val freeBytes: Long = 0,
    val totalBytes: Long = 0,
    val loaded: Boolean = false
)

fun formatGb(bytes: Long): String = String.format("%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0)

/** 从 GGUF 文件名推断厂商家族，便于按设备配置选配 */
private fun vendorOf(name: String): String = when {
    name.startsWith("Qwen", ignoreCase = true) -> "Qwen"
    name.startsWith("Llama", ignoreCase = true) -> "Meta"
    name.startsWith("gemma", ignoreCase = true) -> "Google"
    name.startsWith("DeepSeek", ignoreCase = true) -> "DeepSeek"
    name.startsWith("Phi", ignoreCase = true) -> "Microsoft"
    name.startsWith("SmolLM", ignoreCase = true) -> "HF"
    else -> "GGUF"
}

fun parseModelList(text: String): ModelOverview {
    val items = mutableListOf<ModelItem>()
    val tasks = mutableListOf<ModelTask>()
    var free = 0L
    var total = 0L
    text.lineSequence().forEach { line ->
        val p = line.split("|")
        when (p.getOrNull(0)) {
            "M" -> if (p.size >= 4) {
                items.add(ModelItem(p[1], p[2].toLongOrNull() ?: 0L, p[3] == "1"))
            }
            "P" -> if (p.size >= 3) {
                val fn = p[1]
                if (items.none { it.name == fn }) {
                    items.add(ModelItem(fn, p[2].toLongOrNull() ?: 0L, false, p.getOrNull(3)))
                }
            }
            "D" -> if (p.size >= 3) {
                free = p[1].toLongOrNull() ?: 0L
                total = p[2].toLongOrNull() ?: 0L
            }
            "S" -> if (p.size >= 4) {
                tasks.add(ModelTask(p[1], p[2], p[3].toLongOrNull() ?: 0L))
            }
        }
    }
    return ModelOverview(items, tasks, free, total, loaded = true)
}

@Composable
fun ModelTab() {
    val scope = rememberCoroutineScope()
    var overview by remember { mutableStateOf(ModelOverview()) }
    var mirror by remember { mutableStateOf("ms") }
    var busyLabel by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf("") }
    var feedbackOk by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var confirmSelect by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        val r = withContext(Dispatchers.IO) {
            RootRunner.runTermux("~/ai/scripts/app-model.sh list", 25)
        }
        if (r.ok) overview = parseModelList(r.stdout)
        else { feedback = r.text.take(120); feedbackOk = false }
    }

    suspend fun runCmd(label: String, cmd: String, timeout: Long = 30) {
        busyLabel = label
        try {
            val r = withContext(Dispatchers.IO) { RootRunner.runTermux(cmd, timeout) }
            feedbackOk = r.ok
            feedback = r.stdout.trim().lineSequence().firstOrNull().orEmpty().ifBlank { r.text.take(160) }
            refresh()
        } finally {
            busyLabel = null
        }
    }

    LaunchedEffect(Unit) { refresh() }
    val hasActive = overview.tasks.any { it.state == "downloading" || it.state == "verifying" }
    LaunchedEffect(hasActive) {
        while (true) {
            delay(if (hasActive) 2000 else 6000)
            if (busyLabel == null) refresh()
        }
    }

    if (confirmDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("删除模型", fontSize = 15.sp) },
            text = { Text("确认删除 ${confirmDelete}？释放 ${formatGb(overview.models.firstOrNull { it.name == confirmDelete }?.sizeBytes ?: 0)} 磁盘空间。", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val fn = confirmDelete
                    confirmDelete = null
                    if (fn != null) scope.launch { runCmd("删除中", "~/ai/scripts/app-model.sh delete '$fn'") }
                }) { Text("删除", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("取消") } }
        )
    }

    if (confirmSelect != null) {
        AlertDialog(
            onDismissRequest = { confirmSelect = null },
            title = { Text("切换当前模型", fontSize = 15.sp) },
            text = { Text("将切换到 ${confirmSelect} 并重启服务（当前后端保持不变，约 10~20 秒不可用）。", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val fn = confirmSelect
                    confirmSelect = null
                    if (fn != null) scope.launch { runCmd("切换模型中", "~/ai/scripts/app-model.sh select '$fn'", 300) }
                }) { Text("切换并重启", color = Primary) }
            },
            dismissButton = { TextButton(onClick = { confirmSelect = null }) { Text("取消") } }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Ds.gutter),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Ds.radius),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(Modifier.padding(Ds.gutter + 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("模型管理", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    if (busyLabel != null) {
                        CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(busyLabel!!, fontSize = 11.sp, color = TextSub)
                    }
                    TextButton(onClick = { scope.launch { refresh() } }) { Text("刷新", fontSize = 11.sp) }
                }
                Text(
                    "可用磁盘 ${formatGb(overview.freeBytes)} · 多厂商多规格 GGUF，按体积升序选配",
                    fontSize = 11.sp, color = TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("下载源:", fontSize = 11.sp, color = TextSub)
                    listOf("ms" to "ModelScope (快)", "hf" to "HF 官方").forEach { (k, label) ->
                        FilterChip(
                            selected = mirror == k,
                            onClick = { mirror = k },
                            label = { Text(label, fontSize = 10.sp, maxLines = 1) },
                            modifier = Modifier.height(30.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Primary.copy(alpha = 0.25f),
                                selectedLabelColor = Primary,
                                containerColor = FieldBg,
                                labelColor = TextSub
                            )
                        )
                    }
                }
                AnimatedVisibility(
                    visible = feedback.isNotBlank(),
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(120))
                ) {
                    Text(feedback, modifier = Modifier.padding(top = 4.dp), fontSize = 11.sp, color = if (feedbackOk) Success else Danger, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 已下载模型
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Ds.radius),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(Modifier.padding(Ds.gutter + 2.dp)) {
                Text("已下载模型（${overview.models.count { it.catalogRepo == null }}）", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                val downloaded = overview.models.filter { it.catalogRepo == null }
                if (downloaded.isEmpty() && overview.loaded) {
                    Text("暂无模型", fontSize = 12.sp, color = TextSub)
                }
                downloaded.forEachIndexed { idx, m ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontSize = 12.sp, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatGb(m.sizeBytes), fontSize = 10.sp, color = TextSub)
                        }
                        if (m.current) {
                            Chip("当前", Success)
                        } else {
                            TextButton(
                                onClick = { confirmSelect = m.name },
                                enabled = busyLabel == null
                            ) { Text("切换", fontSize = 11.sp) }
                            TextButton(
                                onClick = { confirmDelete = m.name },
                                enabled = busyLabel == null
                            ) { Text("删除", fontSize = 11.sp, color = Danger) }
                        }
                    }
                    if (idx < downloaded.size - 1) HorizontalDivider(color = CardBorder)
                }
            }
        }

        // 可下载模型
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Ds.radius),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(Modifier.padding(Ds.gutter + 2.dp)) {
                Text("模型目录（多厂商 · SHA256 校验）", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                val tasksMap = overview.tasks.associateBy { it.name }
                overview.models.filter { it.catalogRepo != null }.forEach { m ->
                    val t = tasksMap[m.name]
                    val st = t?.state
                    val active = st == "downloading" || st == "verifying"
                    val total = m.sizeBytes
                    val frac = if (total > 0 && t != null) (t.bytes.toFloat() / total).coerceIn(0f, 1f) else 0f
                    val animFrac by animateFloatAsState(targetValue = frac, animationSpec = tween(450), label = "dlFrac")
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        vendorOf(m.name), fontSize = 9.sp, fontWeight = FontWeight.SemiBold,
                                        color = Primary, modifier = Modifier.padding(end = 5.dp)
                                    )
                                    Text(m.name, fontSize = 12.sp, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    "${formatGb(total)} · ${m.catalogRepo}" + if (st != null && st !in listOf("done")) " · $st" else "",
                                    fontSize = 10.sp, color = TextSub, maxLines = 1
                                )
                            }
                            when {
                                m.current -> Chip("当前", Success)
                                st == "done" -> Chip("已下载", Success)
                                active -> TextButton(onClick = {
                                    scope.launch { runCmd("取消中", "~/ai/scripts/app-model.sh cancel '${m.name}'") }
                                }) { Text("取消", fontSize = 11.sp, color = Danger) }
                                else -> TextButton(
                                    onClick = {
                                        scope.launch { runCmd("开始下载", "~/ai/scripts/app-model.sh download '${m.name}' $mirror") }
                                    },
                                    enabled = busyLabel == null
                                ) { Text("下载", fontSize = 11.sp, color = Primary) }
                            }
                        }
                        AnimatedVisibility(
                            visible = active,
                            enter = fadeIn(tween(150)),
                            exit = fadeOut(tween(120))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                LinearProgressIndicator(
                                    progress = { animFrac },
                                    modifier = Modifier.weight(1f).height(4.dp),
                                    color = Primary,
                                    trackColor = CardBorder
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (st == "verifying") "校验中" else "${(animFrac * 100).toInt()}%",
                                    fontSize = 10.sp, color = TextSub
                                )
                            }
                        }
                        HorizontalDivider(color = CardBorder, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "下载在后台运行（断点续传），完成后自动做 SHA256 校验再落盘；切换模型会改 MODEL 并重启当前后端服务。",
                    fontSize = 10.sp, color = TextSub, lineHeight = 14.sp
                )
            }
        }
    }
}
