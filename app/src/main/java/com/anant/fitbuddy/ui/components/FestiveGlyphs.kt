package com.anant.fitbuddy.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.anant.fitbuddy.ui.theme.ChristmasColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Brown = Color(0xFF8B5A2B)
private val Skin = Color(0xFFF1C9A5)
private val GreenDeep = Color(0xFF1E7A49)
private val RedDeep = Color(0xFFA81B2E)

/** Small vector keepsakes that drift down with the snow. */
enum class Tidbit { STAR, ORNAMENT, GIFT, CANDY_CANE, HOLLY, BELL, TREE }

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = (-90.0 + i * 36.0) * PI / 180.0
        val x = cx + (cos(a) * r).toFloat()
        val y = cy + (sin(a) * r).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Draws [kind] inside a square of side [s] centred on [center]. */
fun DrawScope.drawTidbit(kind: Tidbit, center: Offset, s: Float, alpha: Float = 1f) {
    fun p(x: Float, y: Float) = Offset(center.x + x * s, center.y + y * s)
    fun c(color: Color) = color.copy(alpha = alpha)
    when (kind) {
        Tidbit.STAR -> {
            drawPath(starPath(center.x, center.y, s * 0.5f, s * 0.22f), c(ChristmasColors.Gold))
        }
        Tidbit.ORNAMENT -> {
            drawCircle(c(ChristmasColors.Cranberry), s * 0.34f, p(0f, 0.13f))
            drawCircle(c(Color.White).copy(alpha = alpha * 0.55f), s * 0.07f, p(-0.12f, 0f))
            drawRoundRect(
                c(ChristmasColors.Gold), p(-0.1f, -0.3f), Size(s * 0.2f, s * 0.12f), CornerRadius(s * 0.03f),
            )
            drawCircle(
                c(ChristmasColors.Gold), s * 0.07f, p(0f, -0.38f),
                style = Stroke(s * 0.035f),
            )
        }
        Tidbit.GIFT -> {
            val w = s * 0.78f
            drawRoundRect(c(ChristmasColors.Evergreen), p(-0.39f, -0.02f), Size(w, s * 0.44f), CornerRadius(s * 0.05f))
            drawRoundRect(c(GreenDeep), p(-0.44f, -0.16f), Size(s * 0.88f, s * 0.18f), CornerRadius(s * 0.05f))
            drawRect(c(ChristmasColors.Gold), p(-0.06f, -0.16f), Size(s * 0.12f, s * 0.6f))
            for (side in intArrayOf(-1, 1)) {
                rotate(side * 28f, p(side * 0.09f, -0.24f)) {
                    drawOval(c(ChristmasColors.Gold), p(side * 0.09f - 0.1f, -0.3f), Size(s * 0.2f, s * 0.12f))
                }
            }
        }
        Tidbit.CANDY_CANE -> {
            val path = Path().apply {
                moveTo(p(0.14f, 0.5f).x, p(0.14f, 0.5f).y)
                lineTo(p(0.14f, -0.1f).x, p(0.14f, -0.1f).y)
                cubicTo(
                    p(0.14f, -0.58f).x, p(0.14f, -0.58f).y,
                    p(-0.3f, -0.58f).x, p(-0.3f, -0.58f).y,
                    p(-0.3f, -0.1f).x, p(-0.3f, -0.1f).y,
                )
            }
            drawPath(path, c(ChristmasColors.Snow), style = Stroke(s * 0.2f, cap = StrokeCap.Round))
            drawPath(
                path, c(ChristmasColors.Cranberry),
                style = Stroke(
                    s * 0.2f,
                    cap = StrokeCap.Butt,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.08f, s * 0.14f)),
                ),
            )
        }
        Tidbit.HOLLY -> {
            val pivot = p(0f, 0.02f)
            for (deg in floatArrayOf(28f, 152f)) {
                rotate(deg, pivot) {
                    val leaf = Path().apply {
                        moveTo(pivot.x, pivot.y)
                        quadraticTo(pivot.x + s * 0.26f, pivot.y - s * 0.3f, pivot.x + s * 0.5f, pivot.y)
                        quadraticTo(pivot.x + s * 0.26f, pivot.y + s * 0.3f, pivot.x, pivot.y)
                    }
                    drawPath(leaf, c(ChristmasColors.Evergreen))
                    drawLine(
                        c(GreenDeep), pivot, Offset(pivot.x + s * 0.44f, pivot.y), s * 0.03f, StrokeCap.Round,
                    )
                }
            }
            drawCircle(c(ChristmasColors.Cranberry), s * 0.1f, p(-0.09f, 0.04f))
            drawCircle(c(ChristmasColors.Cranberry), s * 0.1f, p(0.09f, 0.04f))
            drawCircle(c(RedDeep), s * 0.1f, p(0f, -0.1f))
        }
        Tidbit.BELL -> {
            val bell = Path().apply {
                moveTo(p(-0.4f, 0.26f).x, p(-0.4f, 0.26f).y)
                cubicTo(
                    p(-0.4f, 0.2f).x, p(-0.4f, 0.2f).y, p(-0.29f, 0.1f).x, p(-0.29f, 0.1f).y,
                    p(-0.29f, -0.1f).x, p(-0.29f, -0.1f).y,
                )
                cubicTo(
                    p(-0.29f, -0.4f).x, p(-0.29f, -0.4f).y, p(0.29f, -0.4f).x, p(0.29f, -0.4f).y,
                    p(0.29f, -0.1f).x, p(0.29f, -0.1f).y,
                )
                cubicTo(
                    p(0.29f, 0.1f).x, p(0.29f, 0.1f).y, p(0.4f, 0.2f).x, p(0.4f, 0.2f).y,
                    p(0.4f, 0.26f).x, p(0.4f, 0.26f).y,
                )
                close()
            }
            drawPath(bell, c(ChristmasColors.Gold))
            drawCircle(c(Brown), s * 0.08f, p(0f, 0.34f))
            drawCircle(c(ChristmasColors.Gold), s * 0.06f, p(0f, -0.43f))
            drawCircle(c(Color.White).copy(alpha = alpha * 0.5f), s * 0.05f, p(-0.12f, -0.14f))
        }
        Tidbit.TREE -> {
            drawRect(c(Brown), p(-0.06f, 0.36f), Size(s * 0.12f, s * 0.14f))
            for (tier in 0 until 3) {
                val top = -0.36f + tier * 0.22f
                val half = 0.2f + tier * 0.1f
                val path = Path().apply {
                    moveTo(p(0f, top).x, p(0f, top).y)
                    lineTo(p(half, top + 0.3f).x, p(half, top + 0.3f).y)
                    lineTo(p(-half, top + 0.3f).x, p(-half, top + 0.3f).y)
                    close()
                }
                drawPath(path, c(if (tier % 2 == 0) ChristmasColors.Evergreen else GreenDeep))
            }
            drawPath(starPath(center.x, center.y - s * 0.4f, s * 0.12f, s * 0.05f), c(ChristmasColors.Gold))
            drawCircle(c(ChristmasColors.Cranberry), s * 0.045f, p(-0.1f, 0.12f))
            drawCircle(c(ChristmasColors.Gold), s * 0.045f, p(0.12f, 0.28f))
        }
    }
}

/** Santa hat on a (w × h) box at [topLeft]: red cone, white band, pompom flopped to the right. */
fun DrawScope.drawSantaHat(topLeft: Offset, size: Size) {
    val w = size.width
    val h = size.height
    fun p(x: Float, y: Float) = Offset(topLeft.x + x * w, topLeft.y + y * h)
    val body = Path().apply {
        moveTo(p(0.06f, 0.86f).x, p(0.06f, 0.86f).y)
        cubicTo(p(0.08f, 0.34f).x, p(0.08f, 0.34f).y, p(0.46f, 0.02f).x, p(0.46f, 0.02f).y, p(0.8f, 0.3f).x, p(0.8f, 0.3f).y)
        lineTo(p(0.94f, 0.86f).x, p(0.94f, 0.86f).y)
        close()
    }
    drawPath(body, ChristmasColors.Cranberry)
    drawRoundRect(
        ChristmasColors.Snow, p(0f, 0.7f), Size(w, h * 0.3f), CornerRadius(h * 0.15f),
    )
    drawCircle(ChristmasColors.Snow, h * 0.17f, p(0.84f, 0.26f))
}

/**
 * Santa's sleigh and one red-nosed reindeer, [u] px per unit (≈27u × 10u). [gallop] advances the legs.
 * Returns the nose position so callers can add a glow.
 */
fun DrawScope.drawSleigh(origin: Offset, u: Float, gallop: Float): Offset {
    fun p(x: Float, y: Float) = Offset(origin.x + x * u, origin.y + y * u)
    val line = Stroke(0.7f * u, cap = StrokeCap.Round)

    // runner + struts
    val runner = Path().apply {
        moveTo(p(0.4f, 8.8f).x, p(0.4f, 8.8f).y)
        lineTo(p(11.4f, 8.8f).x, p(11.4f, 8.8f).y)
        quadraticTo(p(14.2f, 8.8f).x, p(14.2f, 8.8f).y, p(13.6f, 6.6f).x, p(13.6f, 6.6f).y)
    }
    drawPath(runner, ChristmasColors.Gold, style = line)
    drawLine(Brown, p(3f, 8.6f), p(3f, 7.2f), 0.5f * u, StrokeCap.Round)
    drawLine(Brown, p(10f, 8.6f), p(10f, 7.2f), 0.5f * u, StrokeCap.Round)

    // reins
    drawLine(Brown, p(13.4f, 5f), p(17.5f, 5.6f), 0.28f * u, StrokeCap.Round)

    // sack + Santa
    drawCircle(Brown, 2.1f * u, p(3.3f, 3f))
    drawCircle(ChristmasColors.Cranberry, 2.3f * u, p(7.8f, 3.4f))
    drawCircle(Skin, 1.15f * u, p(8f, 1.3f))
    drawCircle(ChristmasColors.Snow, 0.85f * u, p(8.15f, 2.0f))
    val hat = Path().apply {
        moveTo(p(6.8f, 1.0f).x, p(6.8f, 1.0f).y)
        lineTo(p(9.2f, 1.0f).x, p(9.2f, 1.0f).y)
        lineTo(p(9.7f, -1.1f).x, p(9.7f, -1.1f).y)
        close()
    }
    drawPath(hat, ChristmasColors.Cranberry)
    drawCircle(ChristmasColors.Snow, 0.5f * u, p(9.8f, -1.2f))

    // body
    val body = Path().apply {
        moveTo(p(0.5f, 3.8f).x, p(0.5f, 3.8f).y)
        lineTo(p(0.5f, 6.6f).x, p(0.5f, 6.6f).y)
        quadraticTo(p(0.5f, 7.6f).x, p(0.5f, 7.6f).y, p(1.6f, 7.6f).x, p(1.6f, 7.6f).y)
        lineTo(p(11f, 7.6f).x, p(11f, 7.6f).y)
        quadraticTo(p(14f, 7.4f).x, p(14f, 7.4f).y, p(13.6f, 3.6f).x, p(13.6f, 3.6f).y)
        close()
    }
    drawPath(body, ChristmasColors.Cranberry)
    drawLine(ChristmasColors.Snow, p(0.5f, 3.8f), p(13.6f, 3.6f), 0.6f * u, StrokeCap.Round)

    // reindeer
    for ((i, lx) in floatArrayOf(17.6f, 18.8f, 22.2f, 23.4f).withIndex()) {
        val swing = sin(gallop + i * 1.7f) * 1.3f
        drawLine(Brown, p(lx, 7f), p(lx + swing, 9.7f), 0.55f * u, StrokeCap.Round)
    }
    drawOval(Brown, p(16.8f, 4.3f), Size(7f * u, 3.4f * u))
    drawLine(Brown, p(22.6f, 5f), p(24.6f, 3.4f), 1.3f * u, StrokeCap.Round)
    drawCircle(Brown, 1.2f * u, p(25.3f, 3.1f))
    val antler = ChristmasColors.Gold
    val aw = 0.3f * u
    drawLine(antler, p(24.9f, 2.2f), p(24.4f, 0.1f), aw, StrokeCap.Round)
    drawLine(antler, p(24.6f, 1.2f), p(23.6f, 0.8f), aw, StrokeCap.Round)
    drawLine(antler, p(25.7f, 2.2f), p(26.3f, 0.3f), aw, StrokeCap.Round)
    drawLine(antler, p(26.0f, 1.2f), p(26.9f, 0.9f), aw, StrokeCap.Round)
    val nose = p(26.4f, 3.4f)
    drawCircle(Color(0xFFFF3B3B), 0.6f * u, nose)
    return nose
}
