package com.localai.llamamanager

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 状态页：紧凑一屏原则。
 * 竖屏 3 张高密度卡片纵向堆叠；横屏改为左右双列，充分利用宽度并保持一屏可见。
 */
@Composable
fun StatusTab(
    status: ServerStatus,
    rootOk: Boolean?,
    busy: String?,
    context: Context,
    onAction: (String, String, Long) -> Unit,
    onCheckRoot: () -> Unit,
    onCopy: (String, String) -> Unit,
    onNavigateLog: () -> Unit,
    onOpenSettings: () -> Unit,
    onKeepAlive: (String, Boolean) -> Unit,
    apiKey: String = "",
    statusLoaded: Boolean = true,
    landscape: Boolean = false
) {
    val pad = 8.dp
    val gap = 6.dp
    // 不跨配置保存滚动位置，避免横竖屏切换后偏移残留裁掉卡片顶部
    val leftScroll = remember(landscape) { ScrollState(0) }
    val rightScroll = remember(landscape) { ScrollState(0) }
    val mainScroll = remember(landscape) { ScrollState(0) }

    Column(modifier = Modifier.fillMaxSize().padding(pad)) {
        if (rootOk == false) {
            InfoBanner(
                icon = Icons.Filled.Security,
                text = "未获得 root 授权（仅 OpenCL 需要）。APatch → 超级用户 → 允许本应用",
                color = Warning,
                action = {
                    TextButton(onClick = onCheckRoot) { Text("检测", fontSize = 11.sp) }
                }
            )
            Spacer(Modifier.height(gap))
        }

        if (landscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                Column(
                    modifier = Modifier.weight(1.05f).fillMaxSize().verticalScroll(leftScroll)
                ) {
                    StatusControlCard(
                        status = status, busy = busy, statusLoaded = statusLoaded,
                        landscape = true, onAction = onAction, onOpenSettings = onOpenSettings
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxSize().verticalScroll(rightScroll),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    StatusResourcesCard(
                        status = status, statusLoaded = statusLoaded, onOpenSettings = onOpenSettings
                    )
                    StatusLanCard(
                        status = status, statusLoaded = statusLoaded, apiKey = apiKey,
                        onCopy = onCopy, onNavigateLog = onNavigateLog
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(mainScroll),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                StatusControlCard(
                    status = status, busy = busy, statusLoaded = statusLoaded,
                    landscape = false, onAction = onAction, onOpenSettings = onOpenSettings
                )
                StatusResourcesCard(
                    status = status, statusLoaded = statusLoaded, onOpenSettings = onOpenSettings
                )
                StatusLanCard(
                    status = status, statusLoaded = statusLoaded, apiKey = apiKey,
                    onCopy = onCopy, onNavigateLog = onNavigateLog
                )
                if (status.rawError.isNotBlank()) {
                    Text("状态采集错误：${status.rawError}", fontSize = 10.sp, color = Danger)
                }
            }
        }
    }
}

@Composable
private fun StatusControlCard(
    status: ServerStatus,
    busy: String?,
    statusLoaded: Boolean,
    landscape: Boolean,
    onAction: (String, String, Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val cardShape = RoundedCornerShape(14.dp)
    val cardBorder = BorderStroke(1.dp, CardBorder)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = cardBorder
    ) {
        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (!statusLoaded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp), strokeWidth = 2.2.dp, color = Primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("正在检测服务状态…", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Primary)
                    Spacer(Modifier.width(6.dp))
                    Pill("检测中", Primary)
                    Spacer(Modifier.weight(1f))
                    Text("请稍候", fontSize = 10.sp, color = TextSub)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { MetricCell("—", "", Modifier.weight(1f), placeholder = true) }
                }
            } else {
                val stateColor = when {
                    status.rawError.isNotBlank() -> Danger
                    status.running && status.healthy -> Success
                    status.running -> Warning
                    else -> TextSub
                }
                val stateText = when {
                    status.rawError.isNotBlank() -> "采集异常"
                    status.running && status.healthy -> "运行中"
                    status.running -> "健康异常"
                    else -> "已停止"
                }
                val animStateColor by animateColorAsState(stateColor, tween(350), label = "stateColor")
                val breath by rememberInfiniteTransition(label = "breath").animateFloat(
                    initialValue = 0.6f, targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
                    label = "breathAlpha"
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (status.running && status.healthy) Icons.Filled.CheckCircle else Icons.Filled.CloudOff,
                        contentDescription = null, tint = animStateColor,
                        modifier = Modifier.size(20.dp).graphicsLayer {
                            alpha = if (status.running && status.healthy) breath else 1f
                        }
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stateText, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = animStateColor, maxLines = 1)
                    Spacer(Modifier.width(6.dp))
                    Pill(backendLabel(status.backend), if (status.backend == "cpu") Warning else Primary)
                    Spacer(Modifier.weight(1f))
                    Pill(formatDuration(status.procSec), Primary)
                }
                HorizontalDivider(color = CardBorder)
                // 6 项关键状态：竖屏 2 列 × 3 行，横屏 3 列 × 2 行
                // 统一 2 列 × 3 行（横屏 3 列会把 HTTP 200 / 模型 ID 挤成省略号）；
                // 运行时长已由右上角 Pill 展示，这里补上模型 ID
                val info = listOf(
                    "健康检查" to "HTTP ${status.health}",
                    "看门狗" to if (status.watchdog) {
                        if (landscape) "运行中" else "运行中 · ${status.watchdogPid}"
                    } else "未运行",
                    "息屏保活" to if (status.keepAliveReady) "已就绪" else "待修复",
                    "GPU 层" to status.ngl,
                    "上下文" to status.ctx,
                    "模型" to status.alias
                )
                info.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (k, v) ->
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    k, fontSize = 10.sp, color = TextSub,
                                    modifier = Modifier.width(if (landscape) 46.dp else 56.dp)
                                )
                                Text(
                                    v, fontSize = 11.sp,
                                    color = when {
                                        k == "看门狗" && status.watchdog -> Success
                                        k == "看门狗" -> Danger
                                        k == "息屏保活" && status.keepAliveReady -> Success
                                        k == "息屏保活" -> Warning
                                        else -> TextMain
                                    },
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (!status.watchdog || !status.keepAliveReady) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "看门狗或保活异常，可一键修复",
                            fontSize = 10.sp, color = Warning,
                            modifier = Modifier.weight(1f), maxLines = 1
                        )
                        TextButton(onClick = onOpenSettings) { Text("去修复", fontSize = 10.sp) }
                    }
                }
            }
            HorizontalDivider(color = CardBorder)
            // 后端选择与启停：分两行，保证标签完整显示
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                BackendChips(status, busy, onAction)
            }
            if (busy != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("$busy 中…（GPU 首次启动约需 20 秒）", fontSize = 10.sp, color = TextSub)
                }
            }
            StartStopButtons(status, busy, onAction, landscape = landscape)
        }
    }
}

@Composable
private fun RowScope.BackendChips(
    status: ServerStatus,
    busy: String?,
    onAction: (String, String, Long) -> Unit
) {
    BACKENDS.forEach { (key, label) ->
        val selected = status.backend == key
        FilterChip(
            selected = selected,
            onClick = {
                if (!selected && busy == null) {
                    val cmd = if (status.running) {
                        "~/ai/scripts/stop.sh && ~/ai/scripts/start.sh $key"
                    } else "~/ai/scripts/start.sh $key"
                    onAction("切换到 $label", cmd, 240)
                }
            },
            label = { Text(label, fontSize = 11.sp, maxLines = 1) },
            enabled = busy == null,
            modifier = Modifier.weight(1f).height(30.dp),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Primary.copy(alpha = 0.26f),
                selectedLabelColor = Primary,
                containerColor = FieldBg,
                labelColor = TextSub
            )
        )
    }
}

@Composable
private fun StartStopButtons(
    status: ServerStatus,
    busy: String?,
    onAction: (String, String, Long) -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        if (status.running) {
            AppButton(
                "停止", icon = Icons.Filled.Stop, color = Danger,
                style = BtnStyle.Outline, enabled = busy == null,
                modifier = Modifier.weight(1f), height = 34
            ) { onAction("停止服务", "~/ai/scripts/stop.sh", 70) }
            AppButton(
                "重启当前", icon = Icons.Filled.SwapHoriz, color = Primary,
                style = BtnStyle.Filled, enabled = busy == null,
                modifier = Modifier.weight(1f), height = 34
            ) {
                val backend = status.backend.takeIf { it in listOf("turnip", "opencl", "cpu") } ?: "turnip"
                onAction("重启服务", "~/ai/scripts/stop.sh && ~/ai/scripts/start.sh $backend", 240)
            }
        } else {
            AppButton(
                "启动服务", icon = Icons.Filled.CheckCircle, color = Primary,
                style = BtnStyle.Filled, enabled = busy == null,
                modifier = Modifier.fillMaxWidth(), height = 34
            ) {
                val backend = status.backend.takeIf { it in listOf("turnip", "opencl", "cpu") } ?: "turnip"
                onAction("启动服务", "~/ai/scripts/start.sh $backend", 240)
            }
        }
        if (landscape && busy != null) {
            Text(
                "$busy 中…", fontSize = 9.sp, color = TextSub, maxLines = 1,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
private fun StatusResourcesCard(
    status: ServerStatus,
    statusLoaded: Boolean,
    onOpenSettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(Modifier.padding(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("资源与温度", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onOpenSettings) { Text("保活 · 设置 →", fontSize = 10.sp) }
            }
            Spacer(Modifier.height(3.dp))
            val cells = listOf(
                "进程 RSS" to "${status.rssMb} MB",
                "可用内存" to "${status.memAvailMb} MB",
                "CPU 温度" to "${status.cpuTempC} °C",
                "GPU 温度" to "${status.gpuTempC} °C",
                "电池温度" to "${status.batTempC} °C",
                "表面温度" to "${status.skinTempC} °C",
                "Load 1m" to status.load1,
                "端口" to status.port
            )
            cells.map { (k, v) -> k to if (!statusLoaded) "--" else v }.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { (k, v) -> MetricCell(k, v, Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(5.dp))
            }
        }
    }
}

@Composable
private fun StatusLanCard(
    status: ServerStatus,
    statusLoaded: Boolean,
    apiKey: String,
    onCopy: (String, String) -> Unit,
    onNavigateLog: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(Modifier.padding(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("局域网接入", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onNavigateLog) { Text("日志 →", fontSize = 10.sp) }
            }
            Spacer(Modifier.height(2.dp))
            InfoRow(
                "Base URL",
                if (!statusLoaded) "正在获取…" else status.baseUrl,
                onClick = if (!statusLoaded) null else ({ onCopy(status.baseUrl, "Base URL") })
            )
            InfoRow(
                "模型 ID",
                if (!statusLoaded) "…" else status.alias,
                onClick = if (!statusLoaded) null else ({ onCopy(status.alias, "模型 ID") })
            )
            InfoRow(
                "密钥",
                if (apiKey.isBlank()) (if (!statusLoaded) "读取中…" else "未读取到") else "****************",
                onClick = if (apiKey.isBlank() || !statusLoaded) null else ({ onCopy(apiKey, "密钥") })
            )
        }
    }
}
