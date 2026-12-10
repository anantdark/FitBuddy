package com.anant.fitbuddy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.ui.haptics.rememberAppHaptics
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** Looping 0..2π clock read in the draw phase only. */
@Composable
fun rememberTwinkleClock(durationMillis: Int = 2600): State<Float> {
    if (LocalReduceMotion.current) return remember { mutableFloatStateOf(1.2f) }
    return rememberInfiniteTransition(label = "twinkle").animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "twinkleClock",
    )
}

/** Per-bulb brightness 0.35..1 with a hashed phase so neighbours never blink together. */
fun bulbTwinkle(index: Int, phase: Float): Float {
    val seed = sin(index * 12.9898 + 78.233) * 43758.5453
    val offset = (seed - floor(seed)).toFloat() * 6.28f
    val speed = 1f + (index % 3) * 0.5f
    return 0.35f + 0.65f * (0.5f + 0.5f * sin(phase * speed + offset))
}

/**
 * A sagging string of glowing teardrop bulbs that twinkle in cranberry, gold, evergreen and ice.
 * A bright wave chases along the wire every ~14s, or immediately when tapped.
 */
@Composable
fun ChristmasLightsGarland(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    spacing: Dp = 30.dp,
    interactive: Boolean = true,
) {
    val clock = rememberTwinkleClock()
    val wireColor = MaterialTheme.colorScheme.outlineVariant
    val chase = remember { Animatable(-1f) }
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHaptics()
    suspend fun runChase(durationMillis: Int) {
        chase.snapTo(-0.2f)
        chase.animateTo(1.2f, tween(durationMillis, easing = LinearEasing))
    }
    val reduce = LocalReduceMotion.current
    LaunchedEffect(reduce) {
        if (reduce) return@LaunchedEffect
        while (true) {
            delay(14_000L)
            runChase(1_100)
        }
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics { }
            .then(
                if (interactive) {
                    Modifier.pointerInput(reduce) {
                        detectTapGestures {
                            haptics.click()
                            if (!reduce) scope.launch { runChase(900) }
                        }
                    }
                } else Modifier
            )
    ) {
        val pitch = spacing.toPx()
        val count = (size.width / pitch).roundToInt().coerceAtLeast(2)
        val step = size.width / count
        val sag = size.height * 0.35f
        val wireY = 2.dp.toPx()

        val wire = Path().apply {
            moveTo(0f, wireY)
            for (i in 0 until count) {
                val x0 = i * step
                quadraticTo(x0 + step / 2f, wireY + sag * 2f, x0 + step, wireY)
            }
        }
        drawPath(wire, wireColor, style = Stroke(width = 1.5.dp.toPx()))

        val bulb = 6.dp.toPx()
        val cap = 2.dp.toPx()
        val phase = clock.value
        val wave = chase.value
        for (i in 0 until count) {
            val pos = (i + 0.5f) / count
            val d = (pos - wave) / 0.07f
            val boost = exp(-d * d)
            val sway = if (reduce) 0f else sin(phase * 0.8f + i * 1.3f) * 0.8.dp.toPx()
            val cx = i * step + step / 2f + sway
            val top = wireY + sag + boost * 2.5.dp.toPx()
            val glow = maxOf(bulbTwinkle(i, phase), boost)
            val base = ChristmasColors.Bulbs[i % ChristmasColors.Bulbs.size]
            val color = lerp(base, ChristmasColors.Snow, boost * 0.55f)
            val bulbSize = bulb * (1f + 0.45f * boost)
            val centre = Offset(cx, top + cap + bulbSize / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = (0.45f + 0.4f * boost) * glow), Color.Transparent),
                    center = centre,
                    radius = bulb * (1.6f + boost),
                ),
                radius = bulb * (1.6f + boost),
                center = centre,
            )
            drawRoundRect(wireColor, Offset(cx - cap, top), Size(cap * 2f, cap * 1.3f), CornerRadius(cap * 0.5f))
            drawOval(
                color = lerp(color.copy(alpha = 0.5f), color, glow),
                topLeft = Offset(cx - bulbSize * 0.42f, top + cap),
                size = Size(bulbSize * 0.84f, bulbSize * 1.2f),
            )
        }
    }
}
