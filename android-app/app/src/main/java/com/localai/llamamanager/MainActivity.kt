package com.localai.llamamanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Key
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemeController.init(this)
        setContent {
            ThemeController.systemDark = isSystemInDarkTheme()
            val view = LocalView.current
            SideEffect {
                if (!view.isInEditMode) {
                    val window = (view.context as Activity).window
                    val ctrl = WindowCompat.getInsetsController(window, view)
                    ctrl.isAppearanceLightStatusBars = !ThemeController.isDark
                    ctrl.isAppearanceLightNavigationBars = !ThemeController.isDark
                }
            }
            MaterialTheme(colorScheme = AppColors) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    ManagerScreen()
                }
            }
        }
    }
}

/** 页面路由：主导航 tab 与设置页共用一条返回栈，保证逐级回退 */
private sealed interface Route {
    data class Tab(val index: Int) : Route
    data object Settings : Route
}

private val RouteListSaver = listSaver<List<Route>, String>(
    save = { list -> list.map { if (it is Route.Tab) "t${it.index}" else "s" } },
    restore = { list -> list.map { if (it.startsWith("t")) Route.Tab(it.removePrefix("t").toInt()) else Route.Settings } }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagerScreen() {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val config = LocalConfiguration.current
    val landscape = config.screenWidthDp > config.screenHeightDp

    var status by remember { mutableStateOf(ServerStatus()) }
    var rootOk by remember { mutableStateOf<Boolean?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var autoRefresh by remember { mutableStateOf(true) }
    var backStack by rememberSaveable(stateSaver = RouteListSaver) {
        mutableStateOf(listOf<Route>(Route.Tab(0)))
    }
    var showExitConfirm by remember { mutableStateOf(false) }
    val route = backStack.last()
    val showSettings = route is Route.Settings
    // 设置页为覆盖层，回退时仍需知道其下方的 tab（用于自动刷新与顶栏状态）
    val tab = (route as? Route.Tab)?.index
        ?: (backStack.getOrNull(backStack.lastIndex - 1) as? Route.Tab)?.index
        ?: 0
    var infer by remember { mutableStateOf(InferParams()) }
    var apiKey by remember { mutableStateOf("") }
    var refreshSpin by remember { mutableStateOf(0f) }
    var statusLoaded by remember { mutableStateOf(false) }
    val spinAngle by animateFloatAsState(refreshSpin, tween(420), label = "refreshSpin")

    var apiResult by remember { mutableStateOf<ApiResult?>(null) }
    var apiBusy by remember { mutableStateOf<String?>(null) }

    suspend fun refreshStatus() {
        var s = withContext(Dispatchers.IO) { ApiClient.fetchStatus() }
        if (s.rawError.isNotBlank()) {
            delay(800)
            s = withContext(Dispatchers.IO) { ApiClient.fetchStatus() }
        }
        status = s
        if (s.rawError.contains("root", ignoreCase = true)) rootOk = false
        else if (rootOk == null) rootOk = withContext(Dispatchers.IO) { RootRunner.checkRoot().ok }
    }

    fun runKeepAlive(item: String, on: Boolean) {
        scope.launch {
            val v = if (on) "on" else "off"
            val r = withContext(Dispatchers.IO) {
                RootRunner.runTermux("~/ai/scripts/keepalive.sh set $item $v", 30)
            }
            snackbar.showSnackbar(if (r.ok) "已${if (on) "开启" else "关闭"}保活项：$item" else "设置失败：${r.text.take(120)}")
            refreshStatus()
        }
    }

    suspend fun runAction(label: String, cmd: String, timeoutSec: Long) {
        busy = label
        try {
            val r = withContext(Dispatchers.IO) { RootRunner.runTermux(cmd, timeoutSec) }
            snackbar.showSnackbar(
                if (r.ok) "$label 完成：${r.stdout.trim().take(120)}"
                else "$label 失败：${r.text.take(160)}"
            )
        } finally {
            busy = null
            refreshStatus()
        }
    }

    fun copy(text: String, label: String) {
        if (text.isBlank()) return
        clipboard.setText(AnnotatedString(text))
        scope.launch { snackbar.showSnackbar("已复制$label") }
    }

    /** 进入某个 tab：回首页折叠栈，其余按访问顺序入栈 */
    fun navigateTab(idx: Int) {
        if (idx == 0) {
            backStack = listOf(Route.Tab(0))
            return
        }
        val current = backStack.last()
        if (current is Route.Tab && current.index == idx) return
        val base = if (backStack.size >= 16) listOf(Route.Tab(0)) else backStack
        backStack = base + Route.Tab(idx)
    }

    fun openSettings() {
        if (backStack.last() is Route.Settings) return
        backStack = backStack + Route.Settings
    }

    /** 逐级回退：栈顶出栈；已到首页则弹窗确认是否退出 */
    fun goBack() {
        if (backStack.size > 1) backStack = backStack.dropLast(1)
        else showExitConfirm = true
    }

    BackHandler(enabled = !showExitConfirm) { goBack() }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("退出控制台？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextMain) },
            text = {
                Text(
                    "退出后手机上的 AI 服务与看门狗仍会继续运行，不会中断。确定离开吗？",
                    fontSize = 13.sp, color = TextSub
                )
            },
            confirmButton = {
                TextButton(onClick = { (context as? Activity)?.finish() }) {
                    Text("退出", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("取消", fontSize = 13.sp, color = TextMain)
                }
            },
            containerColor = CardBg,
            titleContentColor = TextMain,
            textContentColor = TextSub,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(Ds.radius)
        )
    }

    // 首次加载 + 自动刷新
    LaunchedEffect(Unit) {
        var attempt = 0
        while (!statusLoaded && attempt < 4) {
            refreshStatus()
            if (status.rawError.isBlank() && status.backend != "unknown") {
                statusLoaded = true
            } else {
                attempt++
                delay(1200)
            }
        }
        statusLoaded = true
        apiKey = withContext(Dispatchers.IO) { ApiClient.readApiKey() }
    }
    LaunchedEffect(autoRefresh, tab, busy) {
        while (autoRefresh && tab == 0 && busy == null) {
            delay(5000)
            refreshStatus()
        }
    }

    if (showSettings) {
        SettingsScreen(
            status = status,
            apiKey = apiKey,
            busy = busy,
            onBack = { goBack() },
            onCopy = { text, label -> copy(text, label) },
            onAction = { label, cmd, t -> scope.launch { runAction(label, cmd, t) } },
            onKeepAlive = { item, on -> runKeepAlive(item, on) },
            onSnackbar = { scope.launch { snackbar.showSnackbar(it) } },
            landscape = landscape
        )
        return
    }

    val navItems = listOf(
        Triple("状态", Icons.Filled.Dashboard, "状态"),
        Triple("日志", Icons.Filled.Terminal, "日志"),
        Triple("参数", Icons.Filled.Tune, "参数"),
        Triple("API", Icons.Filled.Bolt, "API"),
        Triple("模型", Icons.Filled.Storage, "模型")
    )

    Scaffold(
            containerColor = Bg,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (tab != 0) {
                            IconButton(onClick = { goBack() }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack, "返回上一级",
                                    tint = TextMain, modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    },
                    title = {
                        val dotColor = when {
                            status.rawError.isNotBlank() -> Danger
                            status.running && status.healthy -> Success
                            status.running -> Warning
                            else -> TextSub
                        }
                        val statusText = when {
                            status.running && status.healthy -> "在线 · ${backendLabel(status.backend)}"
                            status.running -> "服务存活 · 健康异常"
                            status.rawError.isNotBlank() -> "状态采集异常"
                            else -> "离线"
                        }
                        val dot: @Composable () -> Unit = {
                            Box(
                                Modifier.size(6.dp).clip(CircleShape)
                                    .background(animateColorAsState(dotColor, tween(300), label = "dot").value)
                            )
                        }
                        if (landscape) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                dot()
                                Spacer(Modifier.width(7.dp))
                                Text("Kun AI Server", fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "边缘 AI 推理与模型管理平台", fontSize = 11.sp,
                                    color = TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(statusText, fontSize = 11.sp, color = dotColor, maxLines = 1)
                            }
                        } else {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    dot()
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kun AI Server", fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Text(
                                    "边缘 AI 推理与模型管理平台", fontSize = 10.sp,
                                    color = TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { autoRefresh = !autoRefresh }) {
                            Icon(
                                if (autoRefresh) Icons.Filled.Sync else Icons.Filled.SyncDisabled,
                                contentDescription = if (autoRefresh) "自动刷新已开启" else "自动刷新已关闭",
                                tint = if (autoRefresh) Primary else TextSub,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(onClick = { refreshSpin += 360f; scope.launch { refreshStatus() } }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "刷新", modifier = Modifier.size(19.dp).rotate(spinAngle))
                        }
                        IconButton(onClick = { openSettings() }) {
                            Icon(Icons.Filled.Settings, contentDescription = "设置", tint = TextMain, modifier = Modifier.size(19.dp))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Bg,
                        titleContentColor = TextMain,
                        actionIconContentColor = TextMain
                    )
                )
            },
            bottomBar = {
                if (!landscape) {
                    val border = CardBorder
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = border)
                        NavigationBar(
                            containerColor = CardBg,
                            tonalElevation = 0.dp,
                            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
                        ) {
                            navItems.forEachIndexed { idx, (label, icon, _) ->
                                NavigationBarItem(
                                    selected = tab == idx,
                                    onClick = { navigateTab(idx) },
                                    icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp)) },
                                    label = { Text(label, fontSize = 10.sp, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Primary,
                                        selectedTextColor = Primary,
                                        indicatorColor = Primary.copy(alpha = 0.14f),
                                        unselectedIconColor = TextSub,
                                        unselectedTextColor = TextSub
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { pad ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .imePadding()
            ) {
                if (landscape) {
                    NavigationRail(
                        containerColor = CardBg,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState())
                    ) {
                        navItems.forEachIndexed { idx, (label, icon, _) ->
                            NavigationRailItem(
                                selected = tab == idx,
                                onClick = { navigateTab(idx) },
                                modifier = Modifier.height(42.dp),
                                icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp)) },
                                label = { Text(label, fontSize = 8.sp, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Primary,
                                    selectedTextColor = Primary,
                                    indicatorColor = Primary.copy(alpha = 0.14f),
                                    unselectedIconColor = TextSub,
                                    unselectedTextColor = TextSub
                                )
                            )
                        }
                    }
                    VerticalDivider(thickness = 1.dp, color = CardBorder)
                }
                Box(Modifier.weight(1f).fillMaxHeight().tabFadeIn(tab)) {
            when (tab) {
                0 -> StatusTab(
                    status = status, rootOk = rootOk, busy = busy, context = context,
                    onAction = { label, cmd, t -> scope.launch { runAction(label, cmd, t) } },
                    onCheckRoot = { scope.launch { rootOk = withContext(Dispatchers.IO) { RootRunner.checkRoot().ok }; refreshStatus() } },
                    onCopy = { text, label -> copy(text, label) },
                    onNavigateLog = { navigateTab(1) },
                    onOpenSettings = { openSettings() },
                    onKeepAlive = { item, on -> runKeepAlive(item, on) },
                    apiKey = apiKey,
                    statusLoaded = statusLoaded,
                    landscape = landscape
                )
                1 -> LogTab(
                    status = status,
                    onAction = { label, cmd, t -> scope.launch { runAction(label, cmd, t) } },
                    onCopy = { copy(it, "日志") }
                )
                2 -> ConfigTab(
                    status = status, infer = infer, onInferChange = { infer = it },
                    onApplyService = { args, backend ->
                        scope.launch {
                            val kv = args.joinToString(" ") { "'$it'" }
                            val cmd = "~/ai/scripts/app-config.sh set $kv && ~/ai/scripts/stop.sh && ~/ai/scripts/start.sh $backend"
                            runAction("保存参数并重启", cmd, 260)
                        }
                    },
                    onResetService = { backend ->
                        scope.launch {
                            val cmd = "~/ai/scripts/app-config.sh reset $backend && ~/ai/scripts/stop.sh && ~/ai/scripts/start.sh $backend"
                            runAction("恢复默认并重启", cmd, 260)
                        }
                    },
                    onSnackbar = { scope.launch { snackbar.showSnackbar(it) } },
                    busy = busy
                )
                4 -> ModelTab()
                3 -> ApiTab(
                    port = status.port, result = apiResult, busy = apiBusy, infer = infer,
                    onTest = { name ->
                        scope.launch {
                            apiBusy = name
                            apiResult = withContext(Dispatchers.IO) {
                                when (name) {
                                    "health" -> ApiClient.health(status.port)
                                    "models" -> ApiClient.models(status.port, ApiClient.readApiKey())
                                    else -> ApiClient.chat(status.port, ApiClient.readApiKey(), "用一句话介绍你自己", infer)
                                }
                            }
                            apiBusy = null
                        }
                    },
                    onCopy = { copy(apiResult?.body ?: "", "响应内容") }
                )
            }
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, lineHeight = 16.sp, color = TextSub, modifier = Modifier.width(64.dp))
        Text(
            value, fontSize = 12.sp, lineHeight = 16.sp, color = TextMain,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onClick != null) {
            Icon(Icons.Filled.ContentCopy, null, tint = TextSub, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
fun MetricCell(label: String, value: String, modifier: Modifier = Modifier, placeholder: Boolean = false) {
    Column(
        modifier = modifier
            .background(FieldBg, RoundedCornerShape(9.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(9.dp))
            .padding(horizontal = 5.dp, vertical = 3.dp)
    ) {
        Text(label, fontSize = 9.sp, lineHeight = 12.sp, color = TextSub, maxLines = 1)
        Spacer(Modifier.height(1.dp))
        if (placeholder) {
            Box(
                Modifier.fillMaxWidth().height(13.dp)
                    .background(CardBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            )
        } else {
            Text(value, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = TextMain, maxLines = 1)
        }
    }
}

@Composable
fun Chip(text: String, color: Color) {
    val animColor by animateColorAsState(color, tween(350), label = "chipColor")
    Box(
        modifier = Modifier
            .background(animColor.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            .border(1.dp, animColor.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = animColor)
    }
}

@Composable
fun ActionButton(
    text: String, icon: ImageVector, color: Color,
    enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.94f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "btnScale")
    val btnColor by animateColorAsState(color, tween(300), label = "btnColor")
    Button(
        onClick = onClick, enabled = enabled, interactionSource = interactionSource,
        modifier = modifier.height(40.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = btnColor.copy(alpha = 0.2f), contentColor = btnColor)
    ) {
        Icon(icon, null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ApiTab(
    port: String, result: ApiResult?, busy: String?, infer: InferParams,
    onTest: (String) -> Unit, onCopy: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Ds.gutter, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(Ds.gap)
    ) {
        SectionCard(
            title = "本地 API 测试",
            subtitle = "127.0.0.1:$port · temp=${infer.temperature} · top_p=${infer.topP} · max=${infer.maxTokens}",
            icon = Icons.Filled.Terminal
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AppButton("health", icon = Icons.Filled.CheckCircle, color = Success,
                    style = BtnStyle.Tonal, enabled = busy == null, modifier = Modifier.weight(1f)) { onTest("health") }
                AppButton("models", icon = Icons.Filled.PlayArrow, color = Primary,
                    style = BtnStyle.Tonal, enabled = busy == null, modifier = Modifier.weight(1f)) { onTest("models") }
                AppButton("Chat", icon = Icons.Filled.Terminal, color = Warning,
                    style = BtnStyle.Tonal, enabled = busy == null, modifier = Modifier.weight(1f)) { onTest("chat") }
            }
            if (busy != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("正在请求 $busy …", fontSize = 11.sp, color = TextSub)
                }
            }
        }

        if (result == null) {
            SectionCard {
                EmptyState(
                    icon = Icons.Filled.Terminal,
                    title = "尚无测试结果",
                    hint = "点击上方 health / models / Chat 发起本地接口测试，响应会显示在这里"
                )
            }
        } else {
            val r = result
            SectionCard(
                title = "响应结果",
                icon = if (r.ok) Icons.Filled.CheckCircle else Icons.Filled.CloudOff,
                trailing = {
                    Pill("HTTP ${r.code}", if (r.ok) Success else Danger)
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("耗时 ${r.elapsedMs} ms", Primary)
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = onCopy) {
                        Text("复制响应", fontSize = 11.sp)
                    }
                }
                HorizontalDivider(color = CardBorder)
                Text(
                    r.body, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                    color = ThemeController.palette.codeText, lineHeight = 16.sp
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
