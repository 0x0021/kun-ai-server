package com.localai.llamamanager

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** 轻量入场：只改绘制层 alpha，不做布局测量与位移插值，避免掉帧 */
@Composable
fun Modifier.cardEntrance(delayMs: Int = 0): Modifier {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs.toLong())
        anim.animateTo(1f, animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing))
    }
    return Modifier.graphicsLayer { alpha = anim.value }
}

/** Tab 切换轻量淡入：仅 alpha 过渡，只组合一套目标页面 */
@Composable
fun Modifier.tabFadeIn(trigger: Any): Modifier {
    val anim = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        anim.animateTo(1f, animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing))
    }
    return Modifier.graphicsLayer { alpha = anim.value }
}


@Composable
fun SkeletonBar(width: androidx.compose.ui.unit.Dp = 64.dp) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "skel")
    val alpha by t.animateFloat(
        initialValue = 0.25f, targetValue = 0.75f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "skelAlpha"
    )
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .width(width)
            .height(12.dp)
            .graphicsLayer { this.alpha = alpha }
            .background(androidx.compose.ui.graphics.Color(0xFF98A2B8).copy(alpha = 0.55f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
    )
}
