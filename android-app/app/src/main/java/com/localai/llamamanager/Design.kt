package com.localai.llamamanager

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 全局设计令牌：间距、圆角、字号层级 */
object Ds {
    val gutter = 12.dp
    val gap = 10.dp
    val radius = 16.dp
    val radiusSm = 10.dp
    val radiusXs = 8.dp
    val radiusPill = 20.dp
}

/** 统一卡片标题栏：图标方块 + 标题 + 副标题 + 右侧操作，所有 Tab 共用 */
@Composable
fun CardHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        if (icon != null) {
            Box(
                Modifier.size(26.dp).clip(RoundedCornerShape(Ds.radiusXs))
                    .background(Primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = Primary, modifier = Modifier.size(15.dp)) }
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
                color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle, fontSize = 10.sp, lineHeight = 13.sp, color = TextSub,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/** 卡片标题栏右侧的紧凑文字操作 */
@Composable
fun HeaderAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Primary
) {
    TextButton(
        onClick = onClick, enabled = enabled,
        modifier = modifier.height(26.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp)
    ) {
        Text(
            text, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            color = if (enabled) color else color.copy(alpha = 0.4f)
        )
    }
}

/** 统一筛选 / 选项胶囊（所有 Tab 共用同一高度、圆角、配色） */
@Composable
fun TabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Primary,
    enabled: Boolean = true,
    height: Int = 30
) {
    val bg by animateColorAsState(
        if (selected) color.copy(alpha = 0.20f) else FieldBg, tween(180), label = "chipBg"
    )
    val fg by animateColorAsState(
        if (selected) color else TextSub, tween(180), label = "chipFg"
    )
    val border by animateColorAsState(
        if (selected) color.copy(alpha = 0.55f) else CardBorder, tween(180), label = "chipBorder"
    )
    Box(
        modifier = modifier
            .height(height.dp)
            .clip(RoundedCornerShape(Ds.radiusPill))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(Ds.radiusPill))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = 1,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (enabled) fg else fg.copy(alpha = 0.45f)
        )
    }
}

/** 通用卡片：统一的圆角、描边、内边距与标题栏 */
@Composable
fun SectionCard(
    title: String? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Ds.radius),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            Modifier.padding(if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else Ds.gap)
        ) {
            if (title != null) {
                CardHeader(title = title, icon = icon, subtitle = subtitle, trailing = trailing)
            }
            content()
        }
    }
}

/** 指标方块：标签在上、数值在下 */
@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color? = null,
    icon: ImageVector? = null,
    placeholder: Boolean = false
) {
    val c = accent ?: TextMain
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Ds.radiusSm))
            .background(FieldBg)
            .border(1.dp, CardBorder, RoundedCornerShape(Ds.radiusSm))
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = TextSub, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(3.dp))
            }
            Text(
                label, fontSize = 9.sp, color = TextSub, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        if (placeholder) {
            Box(
                Modifier.fillMaxWidth().height(15.dp).clip(RoundedCornerShape(4.dp))
                    .background(CardBorder.copy(alpha = 0.5f))
            )
        } else {
            Text(
                value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 键值行：左标签、右值，可点击复制 */
@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TextMain,
    mono: Boolean = false,
    valueFontSize: androidx.compose.ui.unit.TextUnit = 12.sp,
    maxLines: Int = 1,
    compact: Boolean = false,
    onCopy: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onCopy != null) Modifier.clickable(onClick = onCopy) else Modifier)
            .padding(vertical = if (compact) 1.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, color = TextSub, modifier = Modifier.width(74.dp))
        Text(
            value, fontSize = valueFontSize, color = valueColor,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            maxLines = maxLines, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onCopy != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                androidx.compose.material.icons.Icons.Filled.ContentCopy, null,
                tint = TextSub, modifier = Modifier.size(13.dp)
            )
        }
    }
}

/** 状态胶囊 */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val anim by animateColorAsState(color, tween(300), label = "pillColor")
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Ds.radiusPill))
            .background(anim.copy(alpha = 0.16f))
            .border(1.dp, anim.copy(alpha = 0.55f), RoundedCornerShape(Ds.radiusPill))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = anim, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(3.dp))
        }
        Text(text, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, color = anim, maxLines = 1)
    }
}

/** 圆形状态徽标 */
@Composable
fun StatusBadge(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Int = 44) {
    val anim by animateColorAsState(color, tween(350), label = "badgeColor")
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(anim.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = anim, modifier = Modifier.size((size * 0.52).dp))
    }
}

/** 按钮风格 */
enum class BtnStyle { Filled, Tonal, Outline, Text }

/** 统一按钮 */
@Composable
fun AppButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = Primary,
    style: BtnStyle = BtnStyle.Tonal,
    enabled: Boolean = true,
    height: Int = 38,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled) 0.95f else 1f,
        spring(dampingRatio = 0.5f, stiffness = 700f), label = "btnScale"
    )
    val anim by animateColorAsState(color, tween(250), label = "btnColor")
    val label: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(15.dp), tint = when (style) {
                    BtnStyle.Filled -> Color.White
                    else -> anim
                })
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                color = when (style) {
                    BtnStyle.Filled -> Color.White
                    else -> anim
                }
            )
        }
    }
    val shape = RoundedCornerShape(Ds.radiusSm)
    val common = modifier
        .height(height.dp)
        .graphicsLayer { scaleX = scale; scaleY = scale }
    when (style) {
        BtnStyle.Filled -> Button(
            onClick = onClick, enabled = enabled, interactionSource = interactionSource,
            modifier = common, shape = shape, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = anim,
                contentColor = Color.White,
                disabledContainerColor = anim.copy(alpha = 0.3f),
                disabledContentColor = Color.White.copy(alpha = 0.6f)
            )
        ) { label() }
        BtnStyle.Outline -> OutlinedButton(
            onClick = onClick, enabled = enabled, interactionSource = interactionSource,
            modifier = common, shape = shape, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = anim,
                disabledContentColor = anim.copy(alpha = 0.4f)
            ),
            border = BorderStroke(1.dp, anim.copy(alpha = if (enabled) 0.55f else 0.2f))
        ) { label() }
        BtnStyle.Text -> TextButton(
            onClick = onClick, enabled = enabled, interactionSource = interactionSource,
            modifier = common, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
            colors = ButtonDefaults.textButtonColors(
                contentColor = anim, disabledContentColor = anim.copy(alpha = 0.4f)
            )
        ) { label() }
        BtnStyle.Tonal -> Button(
            onClick = onClick, enabled = enabled, interactionSource = interactionSource,
            modifier = common, shape = shape, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = anim.copy(alpha = if (enabled) 0.16f else 0.07f),
                contentColor = anim.copy(alpha = if (enabled) 1f else 0.4f)
            )
        ) { label() }
    }
}

/** 空状态 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    hint: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = TextSub.copy(alpha = 0.7f), modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, fontSize = 13.sp, color = TextSub)
        if (!hint.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                hint, fontSize = 11.sp, color = TextSub.copy(alpha = 0.75f),
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}

/** 提示条 */
@Composable
fun InfoBanner(
    icon: ImageVector,
    text: String,
    color: Color = Warning,
    background: Color = ThemeController.palette.warnBg,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Ds.radiusSm))
            .background(background)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(Ds.radiusSm))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text, fontSize = 11.sp, color = color, modifier = Modifier.weight(1f),
            maxLines = 3, overflow = TextOverflow.Ellipsis
        )
        action?.invoke(this)
    }
}

/** 开关行（设置页） */
@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, color = if (enabled) TextMain else TextSub, maxLines = 1)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle, fontSize = 10.sp, color = TextSub, maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = Primary,
                checkedBorderColor = Primary,
                uncheckedThumbColor = TextSub,
                uncheckedTrackColor = FieldBg,
                uncheckedBorderColor = CardBorder
            )
        )
    }
}

/** 分组小标题 */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Medium,
        color = TextSub.copy(alpha = 0.85f), modifier = modifier.padding(start = 2.dp, top = 2.dp)
    )
}
