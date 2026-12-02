package com.anant.fitbuddy.ui.components

import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()

private enum class FlakeKind { CRYSTAL, FLURRY, SPARKLE }

private class Flake(
    val kind: FlakeKind,
    val x: Float,
    val y: Float,
    /** Screen heights per second. */
    val speed: Float,
    val sway: Float,
    val swayHz: Float,
    val phase: Float,
    /** 0.35 (far, slow, faint) .. 1 (near, fast, bright). */
    val depth: Float,
    /** Radius in dp. */
    val size: Float,
    val alpha: Float,
    /** Degrees per second. */
    val spin: Float,
)

private fun buildFlakes(count: Int): List<Flake> {
    val rng = Random(0x5A0F_2026)
    return List(count) {
        val roll = rng.nextFloat()
        val depth = 0.35f + rng.nextFloat() * 0.65f
        val kind = when {
            roll < 0.5f -> FlakeKind.CRYSTAL
            roll < 0.86f -> FlakeKind.FLURRY
            else -> FlakeKind.SPARKLE
        }
        Flake(
            kind = kind,
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            speed = 0.014f + depth * 0.04f,
            sway = 0.006f + rng.nextFloat() * 0.02f,
            swayHz = 0.12f + rng.nextFloat() * 0.3f,
            phase = rng.nextFloat() * TAU,
            depth = depth,
            size = when (kind) {
                FlakeKind.CRYSTAL -> 2.6f + depth * 2.6f
                FlakeKind.FLURRY -> 1.6f + depth * 1.6f
                FlakeKind.SPARKLE -> 2f + depth * 2f
            },
            alpha = 0.22f + depth * 0.45f,
            spin = (if (rng.nextBoolean()) 1f else -1f) * (6f + rng.nextFloat() * 18f),
        )
    }.sortedBy { it.depth }
}

/**
 * Christmas weather: small six-armed crystals, flurries and twinkling sparkles, wind gusts that
 * lean the whole storm, and (full screen only) Santa's sleigh crossing every so often.
 * Draw-phase only and skipped entirely when the system animator scale is 0. With reduced
 * motion there are fewer, slower flakes, no twinkle and no sleigh.
 */
@Composable
fun SnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 40,
    /** Defaults to snow white on dark backgrounds and icy blue on light ones. */
    color: Color? = null,
    sleigh: Boolean = false,
) {
    val context = LocalContext.current
    val animationsOff = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    if (animationsOff) return

    val reduce = LocalReduceMotion.current
    val flakes = remember(flakeCount, reduce) {
        buildFlakes(if (reduce) flakeCount * 2 / 5 else flakeCount)
    }
    val timeScale = if (reduce) 0.5f else 1f
    val clockMs = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) {
            withInfiniteAnimationFrameMillis { now -> clockMs.longValue = now - start }
        }
    }
    val lightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val snow = color ?: if (lightBackground) Color(0xFF8FAFCB) else ChristmasColors.Snow

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = clockMs.longValue / 1000f
        val ft = t * timeScale
        val margin = 24.dp.toPx()
        val wind = sin(ft * 0.37f) * 0.6f + sin(ft * 0.13f + 1.7f) * 0.4f
        flakes.forEach { f ->
            val travel = f.y + ft * f.speed
            val y = (travel - floor(travel)) * (size.height + margin * 2f) - margin
            val x = (f.x + sin(ft * f.swayHz * TAU + f.phase) * f.sway + wind * f.depth * 0.05f) * size.width
            val flakeColor = snow.copy(alpha = f.alpha)
            val r = f.size.dp.toPx()
            val degrees = ft * f.spin + f.phase * 57f
            when (f.kind) {
                FlakeKind.CRYSTAL -> drawCrystal(Offset(x, y), r, degrees, flakeColor, (0.7f + f.depth * 0.5f).dp.toPx())
                FlakeKind.FLURRY -> drawFlurry(Offset(x, y), r, degrees, flakeColor, (0.7f + f.depth * 0.3f).dp.toPx())
                FlakeKind.SPARKLE -> {
                    val twinkle = if (reduce) 0.8f else 0.35f + 0.65f * (0.5f + 0.5f * sin(t * 2.4f + f.phase * 3f))
                    drawSparkle(Offset(x, y), r * (0.6f + 0.4f * twinkle), snow.copy(alpha = f.alpha * twinkle))
                }
            }
        }
        if (sleigh && !reduce) drawSleighPass(t, 2.4.dp.toPx())
    }
}

/** Six arms, each with a pair of side branches. */
private fun DrawScope.drawCrystal(center: Offset, radius: Float, degrees: Float, color: Color, stroke: Float) {
    rotate(degrees, center) {
        for (i in 0 until 6) {
            val a = i * (TAU / 6f)
            val dx = cos(a)
            val dy = sin(a)
            val tip = Offset(center.x + dx * radius, center.y + dy * radius)
            drawLine(color, center, tip, stroke, StrokeCap.Round)
            val bx = center.x + dx * radius * 0.6f
            val by = center.y + dy * radius * 0.6f
            for (side in intArrayOf(-1, 1)) {
                val ba = a + side * 0.9f
                val len = radius * 0.34f
                drawLine(
                    color,
                    Offset(bx, by),
                    Offset(bx + cos(ba) * len, by + sin(ba) * len),
                    stroke * 0.85f,
                    StrokeCap.Round,
                )
            }
        }
    }
}

/** Plain six-armed asterisk for the small far-away flakes. */
private fun DrawScope.drawFlurry(center: Offset, radius: Float, degrees: Float, color: Color, stroke: Float) {
    rotate(degrees, center) {
        for (i in 0 until 3) {
            val a = i * (TAU / 6f)
            val d = Offset(cos(a) * radius, sin(a) * radius)
            drawLine(color, center - d, center + d, stroke, StrokeCap.Round)
        }
    }
}

/** Four-point twinkle. */
private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        val k = radius * 0.2f
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + k, center.y - k, center.x + radius, center.y)
        quadraticTo(center.x + k, center.y + k, center.x, center.y + radius)
        quadraticTo(center.x - k, center.y + k, center.x - radius, center.y)
        quadraticTo(center.x - k, center.y - k, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}

private const val SLEIGH_FIRST_AT = 6f
private const val SLEIGH_PERIOD = 52f
private const val SLEIGH_DURATION = 10f

private fun DrawScope.drawSleighPass(t: Float, u: Float) {
    val local = t - SLEIGH_FIRST_AT
    if (local < 0f) return
    val cycle = local % SLEIGH_PERIOD
    if (cycle > SLEIGH_DURATION) return
    val p = cycle / SLEIGH_DURATION
    val width = 28f * u
    val x = -width + p * (size.width + width * 2f)
    val y = size.height * 0.14f + sin(p * TAU * 3f) * u * 2f
    for (i in 1..16) {
        val tx = x - i * u * 1.9f
        val ty = y + 5.8f * u + sin(t * 9f + i * 0.9f) * u * 1.1f + i * u * 0.12f
        val twinkle = 0.5f + 0.5f * sin(t * 12f + i * 1.7f)
        val a = (1f - i / 17f) * (0.45f + 0.55f * twinkle)
        drawSparkle(
            Offset(tx, ty),
            u * (1.5f - i * 0.05f),
            ChristmasColors.Bulbs[i % ChristmasColors.Bulbs.size].copy(alpha = a),
        )
    }
    val nose = Offset(x + 26.4f * u, y + 3.4f * u)
    val glow = 0.3f + 0.25f * sin(t * 8f)
    drawCircle(Color(0xFFFF3B3B).copy(alpha = glow), u * 5f, nose)
    drawSleigh(Offset(x, y), u, t * 14f)
}
