package com.localai.llamamanager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class HighlightRule(val regex: Regex, val color: Color, val bg: Color? = null)

private val KW_ERROR get() = ThemeController.palette.kwError
private val KW_WARN get() = ThemeController.palette.kwWarn
private val KW_EVENT get() = ThemeController.palette.kwEvent
private val KW_PERF get() = ThemeController.palette.kwPerf
private val KW_SEARCH get() = ThemeController.palette.kwSearch

private fun highlightLog(text: String, keyword: String): AnnotatedString {
    val rules = listOf(
        HighlightRule(Regex("\\b(error|failed|abort|exception|fatal|refused|timeout|denied)\\b", RegexOption.IGNORE_CASE), KW_ERROR),
        HighlightRule(Regex("\\b(warn|warning|stale|retry)\\b", RegexOption.IGNORE_CASE), KW_WARN),
        HighlightRule(Regex("\\b(started|stopped|health ok|watchdog started|http 200|running|ready)\\b", RegexOption.IGNORE_CASE), KW_EVENT),
        HighlightRule(Regex("tokens per second|[0-9.]+ t/s|eval time|prompt eval|print_timing|slot release|slot stats", RegexOption.IGNORE_CASE), KW_PERF)
    )
    val spans = mutableListOf<Triple<Int, Int, Color>>()
    for (r in rules) {
        for (m in r.regex.findAll(text)) spans.add(Triple(m.range.first, m.range.last + 1, r.color))
    }
    if (keyword.isNotBlank()) {
        try {
            for (m in Regex(Regex.escape(keyword), RegexOption.IGNORE_CASE).findAll(text)) {
                spans.add(Triple(m.range.first, m.range.last + 1, KW_SEARCH))
            }
        } catch (_: Exception) { /* 忽略非法正则 */ }
    }
    // 按起点排序，长区间优先，关键词高亮覆盖普通规则
    val sorted = spans.sortedWith(compareBy<Triple<Int, Int, Color>> { it.first }.thenByDescending { it.second })
    return buildAnnotatedString {
        append(text)
        var lastEnd = 0
        for ((s, e, c) in sorted) {
            if (s >= text.length || e > text.length || s < lastEnd) continue
            addStyle(SpanStyle(color = c, fontWeight = FontWeight.SemiBold), s, e)
            if (c == KW_SEARCH) addStyle(SpanStyle(background = KW_SEARCH.copy(alpha = 0.22f)), s, e)
            lastEnd = e
        }
    }
}

@Composable
fun LogTab(
    status: ServerStatus,
    onAction: (String, String, Long) -> Unit,
    onCopy: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
    var live by remember { mutableStateOf(true) }
    var source by remember { mutableStateOf("全部") }
    var keyword by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val sources = listOf("全部", "service", "watchdog", "server-turnip", "server-opencl", "server-cpu", "boot")
    // 级别过滤：null 表示全部
    var levelFilter by remember { mutableStateOf<LogLevel?>(null) }
    val levels = listOf<Pair<String, LogLevel?>>(
        "全部" to null,
        "错误" to LogLevel.ERROR,
        "警告" to LogLevel.WARN,
        "性能" to LogLevel.TIMING,
        "事件" to LogLevel.EVENT,
        "信息" to LogLevel.INFO
    )

    suspend fun refresh(limit: Int = 300) {
        loading = true
        val list = withContext(Dispatchers.IO) { ApiClient.fetchLogs(limit) }
        entries = list
        loading = false
    }

    // 首次加载 + 实时自动刷新（每 3 秒）
    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(live) {
        while (live) {
            delay(3000)
            refresh()
        }
    }

    val filtered = remember(entries, source, levelFilter, keyword) {
        entries.filter { e ->
            (source == "全部" || e.source == source) &&
                (levelFilter == null || e.level == levelFilter) &&
                (keyword.isBlank() || e.text.contains(keyword, ignoreCase = true) || e.source.contains(keyword, ignoreCase = true))
        }
    }

    // 实时模式下自动滚到底部
    LaunchedEffect(filtered.size, live) {
        if (live && filtered.isNotEmpty()) {
            try { listState.animateScrollToItem(filtered.size - 1) } catch (_: Exception) {}
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        // 第一行：实时开关 + 关键词搜索 + 刷新
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = live, onClick = { live = !live },
                modifier = Modifier.height(34.dp),
                label = { Text(if (live) "● 实时" else "○ 暂停", fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Success.copy(alpha = 0.2f),
                    selectedLabelColor = Success,
                    containerColor = CardBg, labelColor = TextSub
                )
            )
            Spacer(Modifier.width(8.dp))
            CompactTextField(
                value = keyword, onValueChange = { keyword = it },
                placeholder = "搜索关键字高亮…",
                height = 34.dp,
                modifier = Modifier.weight(1f),
                trailing = {
                    if (keyword.isNotEmpty()) {
                        Icon(
                            Icons.Filled.Close, "清除",
                            modifier = Modifier.size(16.dp).clickable { keyword = "" },
                            tint = TextSub
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {})
            )
            Spacer(Modifier.width(2.dp))
            IconButton(onClick = { scope.launch { refresh() } }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Refresh, "刷新", tint = Primary, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        // 来源维度过滤
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            sources.forEach { s ->
                FilterChip(
                    selected = source == s, onClick = { source = s },
                    label = { Text(s, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Primary.copy(alpha = 0.25f),
                        selectedLabelColor = Primary,
                        containerColor = CardBg, labelColor = TextSub
                    )
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        // 级别维度过滤
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            levels.forEach { (label, lv) ->
                FilterChip(
                    selected = levelFilter == lv, onClick = { levelFilter = lv },
                    label = { Text(label, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = when (lv) {
                            LogLevel.ERROR -> KW_ERROR.copy(alpha = 0.22f)
                            LogLevel.WARN -> KW_WARN.copy(alpha = 0.22f)
                            else -> Success.copy(alpha = 0.2f)
                        },
                        selectedLabelColor = when (lv) {
                            LogLevel.ERROR -> KW_ERROR
                            LogLevel.WARN -> KW_WARN
                            else -> Success
                        },
                        containerColor = CardBg, labelColor = TextSub
                    )
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("共 ${entries.size} 条 · 显示 ${filtered.size} 条", fontSize = 10.sp, color = TextSub)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onCopy(filtered.joinToString("\n") { "[${it.source}] ${it.text}" }) }) {
                Text("复制结果", fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(4.dp))

        Card(
            modifier = Modifier.fillMaxSize(),
            colors = CardDefaults.cardColors(containerColor = LogBg),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(8.dp)) {
                itemsIndexed(filtered) { _, e ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(
                            "[${e.source}]",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = ThemeController.palette.sourceColors[e.source] ?: TextSub,
                            modifier = Modifier.padding(end = 5.dp)
                        )
                        Text(
                            remember(e.text, keyword, ThemeController.accent, ThemeController.isDark) { highlightLog(e.text, keyword) },
                            color = ThemeController.palette.logText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
