package com.localai.llamamanager

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 设置页：外观 / 服务 / 接入 / 息屏保活 / 开机自启 / 维护 / 关于
 * 竖屏单列滚动；横屏双列分组，减少纵向滚动。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    status: ServerStatus,
    apiKey: String,
    busy: String?,
    onBack: () -> Unit,
    onCopy: (String, String) -> Unit,
    onAction: (String, String, Long) -> Unit,
    onKeepAlive: (String, Boolean) -> Unit,
    onSnackbar: (String) -> Unit,
    landscape: Boolean = false
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(ThemeController.mode) }
    var accent by remember { mutableStateOf(ThemeController.accent) }

    val sections: List<@Composable () -> Unit> = listOf(
        {
            // ---------- 外观 ----------
            SectionCard("外观", "主题模式与配色", Icons.Filled.Palette, compact = true) {
                GroupLabel("主题模式")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("auto" to "跟随系统", "light" to "浅色", "dark" to "深色").forEach { (key, label) ->
                        val selected = mode == key
                        FilterChip(
                            selected = selected,
                            onClick = {
                                mode = key
                                ThemeController.setMode(context, key)
                                onSnackbar("主题模式：$label")
                            },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Primary.copy(alpha = 0.26f),
                                selectedLabelColor = Primary,
                                containerColor = FieldBg,
                                labelColor = TextSub
                            )
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                GroupLabel("配色方案")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ACCENTS.forEach { opt ->
                        val selected = accent == opt.key
                        val dot = if (ThemeController.isDark) opt.darkColor else opt.lightColor
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(Ds.radiusSm))
                                .clickable {
                                    accent = opt.key
                                    ThemeController.setAccent(context, opt.key)
                                    onSnackbar("配色：${opt.name}")
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(if (selected) 22.dp else 18.dp)
                                    .clip(CircleShape)
                                    .background(dot)
                                    .border(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) TextMain else CardBorder,
                                        CircleShape
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                opt.name, fontSize = 10.sp,
                                color = if (selected) TextMain else TextSub, maxLines = 1
                            )
                        }
                    }
                }
            }
        },
        {
            // ---------- 服务 ----------
            SectionCard("服务", "推理后端与运行参数", Icons.Filled.Bolt, compact = true) {
                GroupLabel("推理后端（切换即重启）")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    BACKENDS.forEach { (key, label) ->
                        val selected = status.backend == key
                        FilterChip(
                            selected = selected,
                            enabled = busy == null,
                            onClick = {
                                if (!selected) {
                                    val cmd = if (status.running) {
                                        "~/ai/scripts/stop.sh && ~/ai/scripts/start.sh $key"
                                    } else "~/ai/scripts/start.sh $key"
                                    onAction("切换到 $label", cmd, 240)
                                }
                            },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Primary.copy(alpha = 0.26f),
                                selectedLabelColor = Primary,
                                containerColor = FieldBg,
                                labelColor = TextSub
                            )
                        )
                    }
                }
                HorizontalDivider(color = CardBorder)
                KeyValueRow("监听端口", status.port, mono = true)
                KeyValueRow("模型 ID", status.alias, mono = true, onCopy = { onCopy(status.alias, "模型 ID") })
                KeyValueRow("上下文长度", status.ctx)
                KeyValueRow("GPU 卸载层", status.ngl)
            }
        },
        {
            // ---------- 接入 ----------
            SectionCard("接入", "OpenAI 兼容接口", Icons.Filled.Dns, compact = true) {
                KeyValueRow("Base URL", status.baseUrl, mono = true, onCopy = { onCopy(status.baseUrl, "Base URL") })
                KeyValueRow("健康检查", status.healthUrl.ifBlank { "—" }, mono = true)
                KeyValueRow(
                    "密钥",
                    if (apiKey.isBlank()) "未读取到" else "****************",
                    mono = true,
                    valueColor = if (apiKey.isBlank()) Danger else TextMain,
                    onCopy = if (apiKey.isBlank()) null else ({ onCopy(apiKey, "密钥") })
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "密钥仅存于手机与本 App 内存，不写入任何日志或报告。",
                    fontSize = 10.sp, color = TextSub
                )
            }
        },
        {
            // ---------- 息屏保活 ----------
            SectionCard(
                "息屏保活", "让服务在息屏后仍然在线", Icons.Filled.Shield,
                compact = true,
                trailing = {
                    Pill(
                        if (status.keepAliveReady) "已就绪" else "待修复",
                        if (status.keepAliveReady) Success else Warning
                    )
                }
            ) {
                SwitchRow(
                    title = "禁止 Wi-Fi 息屏挂起",
                    subtitle = "息屏时驱动不进入低功耗挂起，连接不中断",
                    checked = status.kaWifi == "0",
                    onChange = { onKeepAlive("wifi", it) }
                )
                SwitchRow(
                    title = "关闭 Doze 深度空闲",
                    subtitle = "避免网络被限制、CPU 进入深睡导致请求迟响应",
                    checked = status.kaDoze == "false",
                    onChange = { onKeepAlive("doze", it) }
                )
                SwitchRow(
                    title = "持有前台唤醒锁",
                    subtitle = "息屏后 CPU 不休眠，推理请求可立即调度",
                    checked = status.kaLock,
                    onChange = { onKeepAlive("lock", it) }
                )
                Spacer(Modifier.height(2.dp))
                AppButton(
                    "一键应用保活设置", icon = Icons.Filled.Security, color = Primary,
                    style = BtnStyle.Tonal, enabled = busy == null, modifier = Modifier.fillMaxWidth()
                ) {
                    onAction("应用保活设置", "~/ai/scripts/keepalive.sh all", 30)
                }
            }
        },
        {
            // ---------- 开机自启 ----------
            SectionCard(
                "开机自启", "APatch root 开机脚本", Icons.Filled.RestartAlt,
                compact = true,
                trailing = {
                    Pill(
                        if (status.kaAutostart) "已安装" else "未安装",
                        if (status.kaAutostart) Success else Warning
                    )
                }
            ) {
                Text(
                    "安装后每次开机自动拉起推理服务与看门狗；卸载仅删除脚本，不触碰系统分区与 SELinux。",
                    fontSize = 11.sp, color = TextSub
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppButton(
                        "安装", icon = Icons.Filled.RestartAlt, color = Success,
                        style = BtnStyle.Tonal, enabled = busy == null, modifier = Modifier.weight(1f)
                    ) { onAction("安装开机自启", "~/ai/scripts/app-autostart.sh install", 30) }
                    AppButton(
                        "卸载", icon = Icons.Filled.CloudOff, color = Danger,
                        style = BtnStyle.Outline, enabled = busy == null, modifier = Modifier.weight(1f)
                    ) { onAction("卸载开机自启", "~/ai/scripts/app-autostart.sh remove", 30) }
                }
            }
        },
        {
            // ---------- 维护 ----------
            SectionCard("维护", "服务与看门狗维护", Icons.Filled.Tune, compact = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppButton(
                        "重启看门狗", icon = Icons.Filled.Security, color = Primary,
                        style = BtnStyle.Tonal, enabled = busy == null, modifier = Modifier.weight(1f)
                    ) { onAction("重启看门狗", "~/ai/scripts/watchdog-restart.sh restart", 40) }
                    AppButton(
                        "停止服务", icon = Icons.Filled.CloudOff, color = Danger,
                        style = BtnStyle.Outline, enabled = busy == null, modifier = Modifier.weight(1f)
                    ) { onAction("停止服务", "~/ai/scripts/stop.sh", 70) }
                }
                Spacer(Modifier.height(2.dp))
                AppButton(
                    "恢复默认参数并重启", icon = Icons.Filled.RestartAlt, color = Warning,
                    style = BtnStyle.Outline, enabled = busy == null, modifier = Modifier.fillMaxWidth()
                ) {
                    val backend = status.backend.takeIf { it in listOf("turnip", "opencl", "cpu") } ?: "turnip"
                    onAction(
                        "恢复默认参数并重启",
                        "~/ai/scripts/app-config.sh reset $backend && ~/ai/scripts/stop.sh && ~/ai/scripts/start.sh $backend",
                        260
                    )
                }
            }
        },
        {
            // ---------- 关于 ----------
            SectionCard("关于", "版本与运行环境", Icons.Filled.Info, compact = true) {
                KeyValueRow("应用", "Kun AI Server", compact = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))
                                )
                            }.onFailure { onSnackbar("无法打开浏览器，请手动访问 $REPO_URL") }
                        }
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("项目地址", fontSize = 11.sp, color = TextSub, modifier = Modifier.width(74.dp))
                    Icon(GitHubIcon, "GitHub 开源仓库", tint = TextMain, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("开源仓库", fontSize = 12.sp, color = Primary)
                }
                KeyValueRow("版本", "1.1.1", compact = true)
                KeyValueRow("设备", android.os.Build.MODEL, compact = true)
                KeyValueRow("推理引擎", "llama.cpp · Vulkan / OpenCL / CPU", compact = true)
                KeyValueRow("模型", status.alias.ifBlank { "—" }, mono = true, compact = true)
                KeyValueRow("本机 IP", status.ip.ifBlank { "—" }, mono = true, compact = true)
                KeyValueRow("内存", "${status.memAvailMb} / ${status.memTotalMb} MB 可用", compact = true)
            }
        }
    )

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("设置", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                        if (landscape) {
                            Text("Kun AI Server · 边缘 AI 推理与模型管理平台", fontSize = 10.sp, color = TextSub, maxLines = 1)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = TextMain)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg, titleContentColor = TextMain)
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Ds.gutter),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (landscape) {
                sections.chunked(2).forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { section ->
                            Box(Modifier.weight(1f)) { section() }
                        }
                    }
                }
            } else {
                sections.forEach { section -> section() }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private const val REPO_URL = "https://github.com/0x0021/kun-ai-server"

/** GitHub Octocat 矢量图标（开源仓库入口） */
private val GitHubIcon: ImageVector by lazy {
    val nodes = PathParser().parsePathString(
        "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 " +
        "0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7" +
        "c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998" +
        ".108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22" +
        "-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405" +
        " 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22" +
        " 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286" +
        " 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12"
    ).toNodes()
    ImageVector.Builder(
        name = "GitHub", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).addPath(pathData = nodes, fill = SolidColor(Color.Black)).build()
}
