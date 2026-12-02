package com.anant.fitbuddy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.ExpressiveMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Expressive loading indicator: star → snowflake → ornament → tree, morphing on a spring while
 * slowly spinning and shifting through the bulb colors.
 */
@Composable
fun FestiveMorphIndicator(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val shapes = FestivePolygons.Cycle
    val morphs = remember { shapes.indices.map { Morph(shapes[it], shapes[(it + 1) % shapes.size]) } }
    var index by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(360L)
            progress.animateTo(1f, ExpressiveMotion.slowSpatial())
            index = (index + 1) % morphs.size
            progress.snapTo(0f)
        }
    }
    val spin by rememberInfiniteTransition(label = "festiveSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7_000, easing = LinearEasing), RepeatMode.Restart),
        label = "festiveSpinAngle",
    )
    val bulbs = ChristmasColors.Bulbs
    val from = bulbs[index % bulbs.size]
    val to = bulbs[(index + 1) % bulbs.size]
    val morph = morphs[index]

    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { }
            .drawBehind {
                val p = progress.value
                val t = p.coerceIn(0f, 1f)
                val color = lerp(from, to, t)
                val pulse = 1f + 0.14f * sin(PI.toFloat() * t)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.40f), Color.Transparent),
                        center = center,
                        radius = this.size.minDimension * 0.7f,
                    ),
                    radius = this.size.minDimension * 0.7f,
                )
                val path = morph.toPath(t, android.graphics.Path()).asComposePath()
                val extent = this.size.minDimension * 0.78f * pulse
                withTransform({
                    rotate(spin + 72f * p, pivot = center)
                    translate(center.x - extent / 2f, center.y - extent / 2f)
                    scale(extent, extent, pivot = Offset.Zero)
                }) {
                    drawPath(path, color)
                }
            }
    )
}
