package com.localai.llamamanager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ThemeSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val curMode = ThemeController.mode
    val curAccent = ThemeController.accent

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        titleContentColor = TextMain,
        textContentColor = TextMain,
        title = { Text("外观设置", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("主题模式", fontSize = 12.sp, color = TextSub)
                Spacer(Modifier.padding(top = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("auto" to "跟随系统", "light" to "亮色", "dark" to "暗色").forEach { (k, label) ->
                        FilterChip(
                            selected = curMode == k,
                            onClick = { ThemeController.setMode(context, k) },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Primary.copy(alpha = 0.22f),
                                selectedLabelColor = Primary,
                                containerColor = FieldBg, labelColor = TextSub
                            )
                        )
                    }
                }
                Spacer(Modifier.padding(top = 14.dp))
                Text("主题配色", fontSize = 12.sp, color = TextSub)
                Spacer(Modifier.padding(top = 8.dp))
                ACCENTS.chunked(3).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        rowItems.forEach { spec ->
                            val selected = curAccent == spec.key
                            val dotColor = if (ThemeController.isDark) spec.darkColor else spec.lightColor
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) Primary.copy(alpha = 0.14f) else FieldBg)
                                    .border(1.dp, if (selected) Primary else CardBorder, RoundedCornerShape(10.dp))
                                    .clickable { ThemeController.setAccent(context, spec.key) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Box(modifier = Modifier.size(14.dp).background(dotColor, CircleShape))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    spec.name, fontSize = 11.sp,
                                    color = if (selected) TextMain else TextSub, maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(Icons.Filled.Check, null, tint = Primary, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                        // 补齐每行 3 个占位，保持宽度一致
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.padding(top = 8.dp))
                Text("当前为${if (ThemeController.isDark) "暗色" else "亮色"}外观，设置会自动保存。", fontSize = 10.sp, color = TextSub)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成", fontSize = 12.sp) }
        }
    )
}
