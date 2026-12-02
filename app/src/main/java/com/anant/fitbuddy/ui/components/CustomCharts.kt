package com.anant.fitbuddy.ui.components

import com.anant.fitbuddy.R

import androidx.compose.ui.res.stringResource

import com.anant.fitbuddy.util.formatMacro
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import com.anant.fitbuddy.ui.theme.appCornerRadiusPx
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.isChristmasStyle
import com.anant.fitbuddy.ui.theme.appShape
import com.anant.fitbuddy.ui.theme.isMakoStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anant.fitbuddy.data.database.ExerciseDailySummary
import com.anant.fitbuddy.data.database.FoodDailySummary
import com.anant.fitbuddy.util.DateUtils
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.PI
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.roundToInt
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
/** Soft Material palette accents for P/C/F (Red 200 / Teal 200 / Orange 200). */
val MacroProteinColor = Color(0xFFEF9A9A)
val MacroCarbsColor = Color(0xFF80CBC4)
val MacroFatsColor = Color(0xFFFFCC80)

/**
 * Christmas macro meter: a short wire of round baubles. Lit bulbs glow steadily up to [progress];
 * the rest stay dim in the same colour so the macro is still readable.
 */
@Composable
fun FestiveMacroMeter(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val count = (size.width / 16.dp.toPx()).toInt().coerceIn(5, 10)
        val step = size.width / count
        val radius = min(step * 0.34f, size.height * 0.4f)
        val y = size.height * 0.62f
        val wireY = y - radius * 1.15f
        drawLine(
            color.copy(alpha = 0.4f),
            Offset(step * 0.5f, wireY),
            Offset(size.width - step * 0.5f, wireY),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        val lit = progress.coerceIn(0f, 1f) * count
        for (i in 0 until count) {
            val cx = step * (i + 0.5f)
            val fill = (lit - i).coerceIn(0f, 1f)
            drawLine(color.copy(alpha = 0.45f), Offset(cx, wireY), Offset(cx, y - radius), 1.dp.toPx())
            val bulb = if (fill > 0.05f) {
                color.copy(alpha = 0.55f + 0.45f * fill)
            } else {
                color.copy(alpha = 0.16f)
            }
            drawCircle(bulb, radius * (0.82f + 0.18f * fill), Offset(cx, y))
            if (fill > 0.2f) {
                drawCircle(
                    Color.White.copy(alpha = 0.5f),
                    radius * 0.28f,
                    Offset(cx - radius * 0.3f, y - radius * 0.3f),
                )
            }
        }
    }
}

@Composable
fun CalorieRing(
    progress: Float, // 0.0f to 1.0f or more if exceeding
    centerText: String,
    subText: String,
    modifier: Modifier = Modifier,
    topText: String? = null,
    strokeWidth: Float = 36f,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    // Faint fill color — not surfaceVariant (Catppuccin mapped that equal to the
    // calorie card's surfaceContainerHigh, so an empty ring vanished into the card).
    trackColor: Color = progressColor.copy(alpha = 0.22f),
    /** Target minus net kcal. Within ±100 = green, over by >100 = error, else [progressColor]. */
    remainingKcal: Int? = null,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceAtLeast(0f),
        animationSpec = tween(durationMillis = 800),
        label = "progress"
    )
    val mako = isMakoStyle()
    val festive = isChristmasStyle()
    val twinklePhase = rememberTwinkleClock()
    val onTarget = remainingKcal != null && kotlin.math.abs(remainingKcal) <= 100
    val goalReached = remainingKcal != null && remainingKcal <= 100
    val ringFull = goalReached
    val shimmerPhase = rememberLedShimmerPhase(enabled = !goalReached || ringFull)
    val shimmerStyle = GlyphShimmerCycle.style
    val scheme = MaterialTheme.colorScheme
    val ringColor = when {
        onTarget -> TrendGreen
        remainingKcal != null && remainingKcal < -100 -> scheme.error
        else -> progressColor
    }
    val glyphSubstrate = scheme.surfaceContainerLowest
    val glyphOn = ringColor
    val glyphOff = androidx.compose.ui.graphics.lerp(scheme.surfaceContainerHighest, ringColor, 0.16f)
    // Green ring: the top-center box is a more saturated green than the other cells.
    val glyphEnd = when {
        festive -> ChristmasColors.Gold
        onTarget && ringFull -> androidx.compose.ui.graphics.lerp(TrendGreen, Color(0xFF00FF55), 0.7f)
        onTarget -> TrendGreen
        else -> GlyphLedRed
    }
    // Over target keeps the single error color so the warning still reads.
    val bulbPalette = if (festive && ringColor != scheme.error) ChristmasColors.Bulbs else null

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val available = size.minDimension
            val center = Offset(size.width / 2, size.height / 2)
            val frac = animatedProgress.coerceAtMost(1f)

            if (festive) {
                drawWreathRing(
                    center = center,
                    available = available,
                    width = strokeWidth,
                    frac = if (ringFull) 1f else frac,
                    ringColor = ringColor,
                    palette = bulbPalette,
                    headColor = glyphEnd,
                    phase = twinklePhase.value,
                )
                return@Canvas
            }

            if (!mako) {
                drawRoundedCalorieRing(
                    center = center,
                    available = available,
                    width = strokeWidth,
                    frac = frac,
                    ringColor = ringColor,
                    trackColor = trackColor,
                    headColor = glyphEnd,
                )
                return@Canvas
            }

            // Equal square boxes resized to tile corner→corner (or full circle).
            val (box, cells) = if (mako) {
                buildSquareGlyphCells(center, available, strokeWidth)
            } else {
                buildCircleGlyphCells(center, available, strokeWidth)
            }
            val half = available * 0.5f - box * 0.5f
            val stroke = Stroke(width = box, cap = StrokeCap.Butt)

            // Centerline path matching the Glyph box spine.
            val trackPath = Path()
            if (mako) {
                val left = center.x - half
                val top = center.y - half
                val right = center.x + half
                val bottom = center.y + half
                trackPath.apply {
                    moveTo(left, top)
                    lineTo(right, top)
                    lineTo(right, bottom)
                    lineTo(left, bottom)
                    close()
                }
            } else {
                val oval = androidx.compose.ui.geometry.Rect(
                    left = center.x - half,
                    top = center.y - half,
                    right = center.x + half,
                    bottom = center.y + half,
                )
                trackPath.addOval(oval)
            }

            drawPath(path = trackPath, color = glyphSubstrate.copy(alpha = 0.92f), style = stroke)
            drawPath(path = trackPath, color = trackColor.copy(alpha = 0.18f), style = stroke)
            if (frac > 0f) {
                drawPath(
                    path = trackPath,
                    color = progressColor.copy(alpha = 0.12f * frac),
                    style = stroke,
                )
            }

            drawGlyphBoxes(
                cells = cells,
                fillFrac = if (ringFull) 1f else frac,
                phase = shimmerPhase,
                onColor = glyphOn,
                offColor = glyphOff,
                endColor = glyphEnd,
                shimmerEnabled = !goalReached || ringFull,
                style = shimmerStyle,
                pinnedEnd = ringFull,
            )
        }

        // Labels in center
        Box(
            modifier = Modifier.padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (topText != null) {
                    Text(
                        text = topText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = centerText,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Christmas ring: a wreath of pine needles strung with round bulbs. Lit bulbs twinkle through
 * the festive palette (or [ringColor] when [palette] is null) up to [frac]; the head bulb is gold.
 */
private fun DrawScope.drawWreathRing(
    center: Offset,
    available: Float,
    width: Float,
    frac: Float,
    ringColor: Color,
    palette: List<Color>?,
    headColor: Color,
    phase: Float,
) {
    val w = width.coerceAtLeast(10f)
    val r = available / 2f - w / 2f
    val tau = (2.0 * PI).toFloat()
    val count = (tau * r / (w * 0.95f)).toInt().coerceIn(24, 56)
    val needle = ChristmasColors.Evergreen.copy(alpha = 0.4f)

    for (j in 0 until count * 2) {
        val a = -tau / 4f + j * tau / (count * 2f)
        val tilt = if (j % 2 == 0) 0.35f else -0.35f
        val inner = r - w * 0.12f
        val outer = r + w * 0.46f
        drawLine(
            needle,
            Offset(center.x + cos(a) * inner, center.y + sin(a) * inner),
            Offset(center.x + cos(a + tilt * 0.12f) * outer, center.y + sin(a + tilt * 0.12f) * outer),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(needle, r, center, style = Stroke(w * 0.07f))

    val lit = (frac.coerceIn(0f, 1f) * count).toInt().coerceAtMost(count)
    for (i in 0 until count) {
        val a = -tau / 4f + i * tau / count
        val pos = Offset(center.x + cos(a) * r, center.y + sin(a) * r)
        if (i >= lit) {
            drawCircle(ringColor.copy(alpha = 0.16f), w * 0.2f, pos)
            continue
        }
        val isHead = i == lit - 1 && frac < 1f
        val base = if (isHead) headColor else palette?.get(i % palette.size) ?: ringColor
        val glow = if (isHead) 0.75f + 0.25f * sin(phase * 2f) else bulbTwinkle(i, phase)
        val bulbR = w * (if (isHead) 0.46f else 0.34f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(base.copy(alpha = 0.5f * glow), Color.Transparent),
                center = pos,
                radius = bulbR * 2.3f,
            ),
            radius = bulbR * 2.3f,
            center = pos,
        )
        drawCircle(androidx.compose.ui.graphics.lerp(base.copy(alpha = 0.55f), base, glow), bulbR, pos)
        drawCircle(Color.White.copy(alpha = 0.55f * glow), bulbR * 0.28f, pos + Offset(-bulbR * 0.3f, -bulbR * 0.3f))
    }
}

/**
 * Material ring: soft round-capped arc with a darker-to-brighter gradient and a glowing head knob.
 * No boxes — Mako keeps the square Glyph cells.
 */
private fun DrawScope.drawRoundedCalorieRing(
    center: Offset,
    available: Float,
    width: Float,
    frac: Float,
    ringColor: Color,
    trackColor: Color,
    headColor: Color,
) {
    val w = width.coerceAtLeast(8f)
    val r = available / 2f - w / 2f
    val topLeft = Offset(center.x - r, center.y - r)
    val arcSize = Size(r * 2f, r * 2f)
    val tau = (2.0 * PI).toFloat()

    drawCircle(trackColor.copy(alpha = 0.2f), radius = r, center = center, style = Stroke(width = w))

    if (frac > 0.002f) {
        val f = frac.coerceAtLeast(0.02f)
        // Opaque stops: a translucent start would let the wrapped end colour show through the
        // round start cap. The cap is repainted below in the start colour.
        val startColor = androidx.compose.ui.graphics.lerp(ringColor, Color.Black, 0.35f)
        val brush = Brush.sweepGradient(
            colorStops = arrayOf(
                0f to startColor,
                f to ringColor,
                1f to ringColor,
            ),
            center = center,
        )
        rotate(-90f, center) {
            if (frac >= 0.999f) {
                drawCircle(ringColor, radius = r, center = center, style = Stroke(width = w))
            } else {
                drawArc(
                    brush = brush,
                    startAngle = 0f,
                    sweepAngle = 360f * frac,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = w, cap = StrokeCap.Round),
                )
            }
        }
        if (frac < 0.999f) {
            drawCircle(startColor, radius = w / 2f, center = Offset(center.x, center.y - r))
        }
    }

    if (frac > 0.002f && frac < 0.999f) {
        val rad = (-PI / 2.0 + frac * tau).toFloat()
        val head = Offset(center.x + r * cos(rad), center.y + r * sin(rad))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(headColor.copy(alpha = 0.45f), Color.Transparent),
                center = head,
                radius = w * 1.1f,
            ),
            radius = w * 1.1f,
            center = head,
        )
        drawCircle(headColor, radius = w * 0.42f, center = head)
        drawCircle(Color.White.copy(alpha = 0.85f), radius = w * 0.16f, center = head)
    }
}

/**
 * True when shortfall vs the calorie target is the bad side (GAIN_MUSCLE / RECOMP).
 * LOSE_WEIGHT (and unknown) treat the target as a ceiling — surplus is bad.
 */
fun calorieTargetPrefersSurplus(goal: String): Boolean =
    when (goal.trim().uppercase()) {
        "GAIN_MUSCLE", "RECOMP" -> true
        else -> false
    }

/**
 * Food calories vs the full-day target. Equidistant points, no X labels; scrub for date + vs-target.
 *
 * Values within ±100 kcal are green. Beyond that range, [preferSurplus] makes overages yellow
 * and shortfalls red; loss goals make shortfalls yellow and overages red.
 *
 * [targetCaloriesForDate] supplies the target that was in force on each summary day so history
 * is not rewritten when the live profile target changes.
 */
@Composable
fun CustomLineChart(
    foodSummaries: List<FoodDailySummary>,
    targetCaloriesForDate: (String) -> Int,
    modifier: Modifier = Modifier,
    /** True for GAIN_MUSCLE / RECOMP; false for LOSE_WEIGHT. */
    preferSurplus: Boolean = false,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val context = LocalContext.current
    var selectedIndex by remember(foodSummaries) { mutableIntStateOf(-1) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val dataPoints = remember(foodSummaries) {
        foodSummaries.map { summary ->
            summary.dateString to summary.totalCalories
        }.asReversed()
    }
    val dayTargets = remember(foodSummaries) {
        dataPoints.map { (date, _) -> targetCaloriesForDate(date) }
    }

    if (dataPoints.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.charts_no_log_data_available_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val rawMax = max(
        dayTargets.maxOrNull() ?: 0,
        dataPoints.maxOf { it.second.coerceAtLeast(0) }
    )
    val maxVal = (rawMax * 1.18f).coerceAtLeast(1f)
    val minVal = 0f

    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val targetLineColor = MaterialTheme.colorScheme.outline
    val markerCoreColor = MaterialTheme.colorScheme.surface
    val goodColor = TrendGreen
    val badColor = TrendRed
    val fillTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val fillBottom = MaterialTheme.colorScheme.primary.copy(alpha = 0.02f)

    val leftPadPx = with(density) { 44.dp.toPx() }
    val rightPadPx = with(density) { 8.dp.toPx() }
    val topPadPx = with(density) { 16.dp.toPx() }
    val bottomPadPx = with(density) { 8.dp.toPx() }

    fun indexForX(x: Float): Int {
        val count = dataPoints.size
        if (count <= 1) return 0
        val plotW = (canvasSize.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
        val t = ((x - leftPadPx) / plotW).coerceIn(0f, 1f)
        return (t * (count - 1)).roundToInt().coerceIn(0, count - 1)
    }

    fun pointOffset(index: Int): Offset {
        val count = dataPoints.size
        val plotW = (canvasSize.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
        val plotH = (canvasSize.height - topPadPx - bottomPadPx).coerceAtLeast(1f)
        val range = (maxVal - minVal).coerceAtLeast(1f)
        val value = dataPoints[index].second.coerceAtLeast(0).toFloat()
        val x = if (count <= 1) {
            leftPadPx + plotW / 2f
        } else {
            leftPadPx + plotW * (index.toFloat() / (count - 1).toFloat())
        }
        val y = topPadPx + plotH * (1f - ((value - minVal) / range)).coerceIn(0f, 1f)
        return Offset(x, y)
    }

    fun dayColor(net: Int, target: Int): Color {
        val difference = net - target
        val cautionColor = Color(0xFFF59E0B)
        return when {
            difference in -100..100 -> goodColor
            preferSurplus && difference > 100 -> cautionColor
            !preferSurplus && difference < -100 -> cautionColor
            else -> badColor
        }
    }
    Box(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(dataPoints) {
                detectTapGestures { pos -> selectedIndex = indexForX(pos.x) }
            }
            .pointerInput(dataPoints) {
                detectDragGestures(
                    onDragStart = { pos -> selectedIndex = indexForX(pos.x) },
                    onDrag = { change, _ ->
                        selectedIndex = indexForX(change.position.x)
                        change.consume()
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val leftPad = leftPadPx
            val rightPad = rightPadPx
            val topPad = topPadPx
            val bottomPad = bottomPadPx
            val graphWidth = size.width - leftPad - rightPad
            val graphHeight = size.height - topPad - bottomPad
            if (graphWidth <= 0f || graphHeight <= 0f) return@Canvas

            val range = (maxVal - minVal).coerceAtLeast(1f)
            val stepX = if (dataPoints.size <= 1) 0f else graphWidth / (dataPoints.size - 1)

            val gridCount = 4
            for (i in 0..gridCount) {
                val ratio = i.toFloat() / gridCount
                val y = topPad + graphHeight * (1f - ratio)
                val valueLabel = (minVal + range * ratio).roundToInt().toString()
                drawLine(
                    color = gridLineColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = valueLabel,
                    topLeft = Offset(8f, y - 14f),
                    style = TextStyle(color = textColor, fontSize = 10.sp),
                )
            }

            fun targetY(target: Int): Float =
                topPad + graphHeight *
                    (1f - ((target - minVal) / range)).coerceIn(0f, 1f)

            for (i in dataPoints.indices) {
                val target = dayTargets[i]
                val x0 = if (dataPoints.size <= 1) leftPad else leftPad + i * stepX
                val x1 = when {
                    dataPoints.size <= 1 -> size.width - rightPad
                    i == dataPoints.lastIndex -> size.width - rightPad
                    else -> leftPad + (i + 1) * stepX
                }
                val y = targetY(target)
                drawLine(
                    color = targetLineColor,
                    start = Offset(x0, y),
                    end = Offset(x1, y),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                )
                if (i < dataPoints.lastIndex && dayTargets[i + 1] != target) {
                    drawLine(
                        color = targetLineColor,
                        start = Offset(x1, y),
                        end = Offset(x1, targetY(dayTargets[i + 1])),
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                    )
                }
            }
            val labelTarget = dayTargets.lastOrNull() ?: dayTargets.first()
            val labelY = targetY(labelTarget)
            val targetLabel = if (dayTargets.distinct().size <= 1) {
                context.getString(R.string.chart_target, labelTarget.toString())
            } else {
                context.getString(R.string.chart_target_varies)
            }
            drawText(
                textMeasurer = textMeasurer,
                text = targetLabel,
                topLeft = Offset(leftPad + 6f, labelY - 28f),
                style = TextStyle(
                    color = targetLineColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )

            val pts = dataPoints.mapIndexed { idx, pair ->
                val x = if (dataPoints.size <= 1) {
                    leftPad + graphWidth / 2f
                } else {
                    leftPad + idx * stepX
                }
                val value = pair.second.coerceAtLeast(0).toFloat()
                val y = topPad + graphHeight * (1f - ((value - minVal) / range)).coerceIn(0f, 1f)
                Offset(x, y)
            }

            if (pts.isNotEmpty()) {
                val curve = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        val pPrev = pts[i - 1]
                        val pCurr = pts[i]
                        val midX = (pPrev.x + pCurr.x) / 2f
                        cubicTo(midX, pPrev.y, midX, pCurr.y, pCurr.x, pCurr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(curve)
                    lineTo(pts.last().x, topPad + graphHeight)
                    lineTo(pts.first().x, topPad + graphHeight)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(fillTop, fillBottom),
                        startY = topPad,
                        endY = topPad + graphHeight,
                    ),
                )

                for (i in 1 until pts.size) {
                    val endNet = dataPoints[i].second
                    drawLine(
                        color = dayColor(endNet, dayTargets[i]),
                        start = pts[i - 1],
                        end = pts[i],
                        strokeWidth = 7f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            pts.forEachIndexed { idx, point ->
                val net = dataPoints[idx].second
                val color = dayColor(net, dayTargets[idx])
                val isSelected = idx == selectedIndex
                if (isSelected) {
                    drawLine(
                        color = color.copy(alpha = 0.35f),
                        start = Offset(point.x, topPad),
                        end = Offset(point.x, topPad + graphHeight),
                        strokeWidth = 3f,
                    )
                }
                drawCircle(color = color, radius = if (isSelected) 14f else 8f, center = point)
                drawCircle(
                    color = markerCoreColor,
                    radius = if (isSelected) 5f else 3f,
                    center = point,
                )
            }
        }

        if (selectedIndex in dataPoints.indices && canvasSize.width > 0) {
            val pair = dataPoints[selectedIndex]
            val pos = pointOffset(selectedIndex)
            val net = pair.second
            val dayTarget = dayTargets[selectedIndex]
            val vsTarget = net - dayTarget
            val statusColor = dayColor(net, dayTarget)
            val statusText = when {
                vsTarget > 0 -> context.getString(R.string.chart_over_kcal, vsTarget.toString())
                vsTarget < 0 -> context.getString(R.string.chart_under_kcal, (-vsTarget).toString())
                else -> context.getString(R.string.chart_target_2)
            }
            val bubbleMaxWidth = with(density) { 220.dp.toPx() }
            val bubbleApproxHeight = with(density) { 78.dp.toPx() }
            val x = (pos.x - bubbleMaxWidth / 2f)
                .coerceIn(0f, (canvasSize.width - bubbleMaxWidth).coerceAtLeast(0f))
            val y = (pos.y - bubbleApproxHeight - with(density) { 10.dp.toPx() })
                .coerceAtLeast(0f)

            Surface(
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .padding(horizontal = 4.dp),
                shape = appShape(12.dp),
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        pair.first,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(R.string.chart_kcal_target, net.toString(), dayTarget.toString()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/**
 * One day of the Christmas week chart: macro shares stacked as wrapped gifts with a gold ribbon,
 * a bow and a little snow on the lid. A star marks the selected day.
 */
private fun DrawScope.drawGiftColumn(
    left: Float,
    baseY: Float,
    width: Float,
    height: Float,
    segments: List<Pair<Float, Color>>,
    selected: Boolean,
    snow: Boolean,
) {
    val presents = segments.filter { it.first > 0.02f }
    if (height <= 1f || presents.isEmpty()) {
        val stub = 8f
        drawRoundRect(
            ChristmasColors.Snow.copy(alpha = 0.22f),
            Offset(left, baseY - stub),
            Size(width, stub),
            CornerRadius(3f, 3f),
        )
        return
    }
    val gap = 3.5f
    val usable = (height - gap * (presents.size - 1)).coerceAtLeast(4f)
    var bottom = baseY
    var lid = baseY
    presents.forEach { (frac, color) ->
        val h = (usable * frac).coerceAtLeast(3f)
        val top = bottom - h
        val radius = min(width, h) * 0.22f
        drawRoundRect(color, Offset(left, top), Size(width, h), CornerRadius(radius, radius))
        val ribbon = (width * 0.16f).coerceIn(2.5f, 7f)
        drawRect(
            ChristmasColors.Gold,
            Offset(left + width / 2f - ribbon / 2f, top),
            Size(ribbon, h),
        )
        val band = (h * 0.18f).coerceIn(2f, 5f)
        drawRect(
            ChristmasColors.Gold.copy(alpha = 0.95f),
            Offset(left, top + h / 2f - band / 2f),
            Size(width, band),
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.22f),
            Offset(left + width * 0.12f, top + h * 0.12f),
            Size(width * 0.16f, h * 0.28f),
            CornerRadius(radius * 0.4f, radius * 0.4f),
        )
        lid = top
        bottom = top - gap
    }
    val cx = left + width / 2f
    val cap = Path().apply {
        moveTo(left + 1f, lid + 1.5f)
        quadraticTo(cx, lid - width * 0.22f, left + width - 1f, lid + 1.5f)
        close()
    }
    if (snow) drawPath(cap, ChristmasColors.Snow.copy(alpha = 0.95f))
    val bow = width * 0.2f
    val bowY = lid - bow * 0.55f
    drawCircle(ChristmasColors.Gold, bow, Offset(cx - bow * 0.8f, bowY))
    drawCircle(ChristmasColors.Gold, bow, Offset(cx + bow * 0.8f, bowY))
    drawCircle(ChristmasColors.Cranberry, bow * 0.42f, Offset(cx, bowY + bow * 0.2f))
    if (selected) {
        val starY = bowY - bow * 1.7f
        if (starY > width * 0.3f) {
            drawTidbit(Tidbit.STAR, Offset(cx, starY), width * 0.78f)
        }
    }
}

/** One day of macros for the week-history stacked bar chart. */
@Immutable
data class WeekDayMacroBar(
    val date: String,
    val weekdayLabel: String,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatsG: Double
)

/**
 * Interactive macro chart: each bar’s height is total calories, colored by P/C/F share.
 * Scrub horizontally to select a day and show a floating macro popup.
 */
@Composable
fun WeekMacroBarChart(
    days: List<WeekDayMacroBar>,
    selectedDate: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier,
    showDayLabels: Boolean = true,
    proteinColor: Color = MacroProteinColor,
    carbsColor: Color = MacroCarbsColor,
    fatsColor: Color = MacroFatsColor
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    var chartSize by remember { mutableStateOf(Size.Zero) }
    var popupDay by remember { mutableStateOf<WeekDayMacroBar?>(null) }

    val festive = isChristmasStyle()
    val snowing = LocalSnowfallEnabled.current
    val chartPaddingTop = if (festive) 46f else 28f
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val selectedHue = if (festive) ChristmasColors.Gold else MaterialTheme.colorScheme.primary
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
    val barCornerPx = appCornerRadiusPx(12f)
    val glowCornerPx = appCornerRadiusPx(18f)
    val glowInnerCornerPx = appCornerRadiusPx(14f)
    val stubCornerPx = appCornerRadiusPx(6f)

    val maxCalories = remember(days) {
        days.maxOfOrNull { it.calories }?.coerceAtLeast(1)?.toFloat()?.times(1.15f) ?: 2000f
    }
    val paddingBottom = if (showDayLabels) 56f else 20f

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged {
                    chartSize = Size(it.width.toFloat(), it.height.toFloat())
                }
                .pointerInput(days) {
                    val paddingLeft = 56f
                    val paddingRight = 24f
                    fun selectAt(x: Float) {
                        val graphWidth = size.width - paddingLeft - paddingRight
                        if (days.isEmpty() || graphWidth <= 0f) return
                        val stepX = graphWidth / days.size
                        val index = ((x - paddingLeft) / stepX)
                            .toInt()
                            .coerceIn(0, days.lastIndex)
                        val day = days[index]
                        onSelectDate(day.date)
                        popupDay = day
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        selectAt(down.position.x)
                        drag(down.id) { change ->
                            selectAt(change.position.x)
                            change.consume()
                        }
                    }
                }
        ) {
            if (days.isEmpty()) return@Canvas

            val paddingLeft = 56f
            val paddingRight = 24f
            val paddingTop = chartPaddingTop
            val graphWidth = size.width - paddingLeft - paddingRight
            val graphHeight = size.height - paddingTop - paddingBottom
            val stepX = graphWidth / days.size
            val barWidth = (stepX * 0.55f).coerceIn(8f, 56f)
            val corner = CornerRadius(barCornerPx, barCornerPx)
            val barAlpha = 0.88f

            // Y-axis grid (calories)
            val gridCount = 3
            for (i in 0..gridCount) {
                val ratio = i.toFloat() / gridCount
                val y = paddingTop + graphHeight * (1f - ratio)
                drawLine(
                    color = gridColor,
                    start = Offset(paddingLeft, y),
                    end = Offset(size.width - paddingRight, y),
                    strokeWidth = 2f
                )
                val label = "${(maxCalories * ratio).toInt()}"
                drawText(
                    textMeasurer = textMeasurer,
                    text = label,
                    topLeft = Offset(8f, y - 14f),
                    style = TextStyle(color = textColor, fontSize = 10.sp)
                )
            }

            if (festive && snowing) {
                val ground = paddingTop + graphHeight
                val drift = Path().apply {
                    moveTo(paddingLeft, ground + 8f)
                    val mounds = 9
                    val mound = graphWidth / mounds
                    for (i in 0 until mounds) {
                        val x0 = paddingLeft + i * mound
                        quadraticTo(x0 + mound * 0.5f, ground - 2f, x0 + mound, ground + 8f)
                    }
                    lineTo(size.width - paddingRight, ground + 11f)
                    lineTo(paddingLeft, ground + 11f)
                    close()
                }
                drawPath(drift, ChristmasColors.Snow.copy(alpha = 0.85f))
            }

            days.forEachIndexed { idx, day ->
                val centerX = paddingLeft + idx * stepX + stepX / 2
                val isSelected = day.date == selectedDate
                val barHeight = if (day.calories <= 0) {
                    0f
                } else {
                    (day.calories / maxCalories) * graphHeight
                }
                val baseY = paddingTop + graphHeight
                val left = centerX - barWidth / 2

                if (isSelected) {
                    val glowH = barHeight.coerceAtLeast(6f)
                    drawRoundRect(
                        color = selectedHue.copy(alpha = 0.10f),
                        topLeft = Offset(left - 10f, baseY - glowH - 10f),
                        size = Size(barWidth + 20f, glowH + 20f),
                        cornerRadius = CornerRadius(glowCornerPx, glowCornerPx)
                    )
                    drawRoundRect(
                        color = selectedHue.copy(alpha = 0.18f),
                        topLeft = Offset(left - 5f, baseY - glowH - 5f),
                        size = Size(barWidth + 10f, glowH + 10f),
                        cornerRadius = CornerRadius(glowInnerCornerPx, glowInnerCornerPx)
                    )
                }

                if (festive) {
                    val pCal = (day.proteinG * 4.0).toFloat()
                    val cCal = (day.carbsG * 4.0).toFloat()
                    val fCal = (day.fatsG * 9.0).toFloat()
                    val macroSum = (pCal + cCal + fCal).coerceAtLeast(1f)
                    drawGiftColumn(
                        left = left,
                        baseY = baseY,
                        width = barWidth,
                        height = barHeight,
                        segments = listOf(
                            (pCal / macroSum) to proteinColor,
                            (cCal / macroSum) to carbsColor,
                            (fCal / macroSum) to fatsColor,
                        ),
                        selected = isSelected,
                        snow = snowing,
                    )
                } else if (barHeight <= 0f) {
                    val stub = 6f
                    drawRoundRect(
                        color = emptyBarColor.copy(alpha = barAlpha),
                        topLeft = Offset(left, baseY - stub),
                        size = Size(barWidth, stub),
                        cornerRadius = CornerRadius(stubCornerPx, stubCornerPx)
                    )
                } else {
                    val pCal = (day.proteinG * 4.0).toFloat()
                    val cCal = (day.carbsG * 4.0).toFloat()
                    val fCal = (day.fatsG * 9.0).toFloat()
                    val macroSum = (pCal + cCal + fCal).coerceAtLeast(1f)

                    val clip = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = left,
                                top = baseY - barHeight,
                                right = left + barWidth,
                                bottom = baseY,
                                cornerRadius = corner
                            )
                        )
                    }
                    clipPath(clip) {
                        var currentY = baseY
                        val segments = listOf(
                            (pCal / macroSum) to proteinColor.copy(alpha = barAlpha),
                            (cCal / macroSum) to carbsColor.copy(alpha = barAlpha),
                            (fCal / macroSum) to fatsColor.copy(alpha = barAlpha)
                        )
                        segments.forEach { (frac, color) ->
                            val h = barHeight * frac
                            if (h <= 0f) return@forEach
                            val top = currentY - h
                            drawRect(
                                color = color,
                                topLeft = Offset(left, top),
                                size = Size(barWidth, h)
                            )
                            currentY = top
                        }
                    }
                }

                if (showDayLabels) {
                    val labelLayout = textMeasurer.measure(day.weekdayLabel)
                    drawText(
                        textMeasurer = textMeasurer,
                        text = day.weekdayLabel,
                        topLeft = Offset(
                            centerX - labelLayout.size.width / 2,
                            size.height - paddingBottom + 14f
                        ),
                        style = TextStyle(
                            color = if (isSelected) selectedHue else textColor,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                }
            }
        }

        popupDay?.let { day ->
            val index = days.indexOfFirst { it.date == day.date }.coerceAtLeast(0)
            val paddingLeft = 56f
            val paddingRight = 24f
            val graphWidth = (chartSize.width - paddingLeft - paddingRight).coerceAtLeast(1f)
            val stepX = graphWidth / days.size.coerceAtLeast(1)
            val centerX = paddingLeft + index * stepX + stepX / 2
            val popupWidthPx = with(density) { 108.dp.toPx() }
            val x = (centerX - popupWidthPx / 2)
                .coerceIn(8f, (chartSize.width - popupWidthPx - 8f).coerceAtLeast(8f))
            val barH = if (day.calories <= 0 || maxCalories <= 0f) {
                0f
            } else {
                (day.calories / maxCalories) * (chartSize.height - chartPaddingTop - paddingBottom)
            }
            val y = (chartPaddingTop + (chartSize.height - chartPaddingTop - paddingBottom) - barH - with(density) { 52.dp.toPx() })
                .coerceAtLeast(4f)

            MacroFloatPopup(
                calories = day.calories,
                proteinG = day.proteinG,
                carbsG = day.carbsG,
                fatsG = day.fatsG,
                proteinColor = proteinColor,
                carbsColor = carbsColor,
                fatsColor = fatsColor,
                dateLabel = day.date.substringAfter("-"),
                onDismiss = { popupDay = null },
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            )
        }
    }
}

@Composable
private fun MacroFloatPopup(
    calories: Int,
    proteinG: Double,
    carbsG: Double,
    fatsG: Double,
    proteinColor: Color,
    carbsColor: Color,
    fatsColor: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dateLabel: String? = null
) {
    Surface(
        modifier = modifier.clickable(onClick = onDismiss),
        shape = appShape(10.dp),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (dateLabel != null) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = "$calories kcal",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MacroSwatch(proteinColor, "${proteinG.formatMacro()}g")
                MacroSwatch(carbsColor, "${carbsG.formatMacro()}g")
                MacroSwatch(fatsColor, "${fatsG.formatMacro()}g")
            }
        }
    }
}

@Composable
private fun MacroSwatch(color: Color, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(8.dp)
                .height(8.dp)
                .background(color, appShape(2.dp))
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Generic single-series line chart for a body metric over time.
 * Points are spaced evenly; X labels are omitted. Scrub to see date + trend.
 * Line segments are green/red for improvement vs decline vs the previous reading.
 *
 * @param points chronological (dateLabel, value) pairs
 * @param decreaseIsPositive true when a drop is healthier (e.g. fat); false when a rise is
 *   healthier (e.g. muscle)
 */
@Composable
fun MetricLineChart(
    points: List<Pair<String, Double>>,
    unit: String,
    modifier: Modifier = Modifier,
    decreaseIsPositive: Boolean = true,
    targetValue: Double? = null,
    targetPreferHigher: Boolean = false,
    targetTolerance: Double = 1.0,
    lineColor: Color = MaterialTheme.colorScheme.primary,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val context = LocalContext.current
    var selectedIndex by remember(points) { mutableIntStateOf(-1) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    if (points.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.charts_no_readings_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val chartTarget = targetValue?.takeIf { it.isFinite() && it > 0.0 }
    val values = points.map { it.second }
    val boundsValues = chartTarget?.let { values + it } ?: values
    val rawMin = boundsValues.min()
    val rawMax = boundsValues.max()
    val span = (rawMax - rawMin).takeIf { it > 0.0 } ?: (if (rawMax != 0.0) rawMax * 0.1 else 1.0)
    val minVal = rawMin - span * 0.15
    val maxVal = rawMax + span * 0.15

    val gridLineColor = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val markerCoreColor = MaterialTheme.colorScheme.surface
    val targetLineColor = MaterialTheme.colorScheme.outline
    val cautionColor = Color(0xFFF59E0B)

    fun targetColor(value: Double): Color {
        val difference = value - (chartTarget ?: return lineColor)
        return when {
            kotlin.math.abs(difference) <= targetTolerance -> TrendGreen
            targetPreferHigher && difference > targetTolerance -> cautionColor
            !targetPreferHigher && difference < -targetTolerance -> cautionColor
            else -> TrendRed
        }
    }

    val leftPadPx = with(density) { 44.dp.toPx() }
    val rightPadPx = with(density) { 8.dp.toPx() }
    val topPadPx = with(density) { 12.dp.toPx() }
    val bottomPadPx = with(density) { 8.dp.toPx() }

    fun indexForX(x: Float): Int {
        val count = points.size
        if (count <= 1) return 0
        val plotW = (canvasSize.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
        val t = ((x - leftPadPx) / plotW).coerceIn(0f, 1f)
        return (t * (count - 1)).roundToInt().coerceIn(0, count - 1)
    }

    fun pointOffset(index: Int): Offset {
        val count = points.size
        val plotW = (canvasSize.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
        val plotH = (canvasSize.height - topPadPx - bottomPadPx).coerceAtLeast(1f)
        val range = (maxVal - minVal).coerceAtLeast(0.0001)
        val x = if (count <= 1) {
            leftPadPx + plotW / 2f
        } else {
            leftPadPx + plotW * (index.toFloat() / (count - 1).toFloat())
        }
        val y = topPadPx + plotH *
            (1f - ((points[index].second - minVal) / range).toFloat()).coerceIn(0f, 1f)
        return Offset(x, y)
    }

    Box(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(points) {
                detectTapGestures { pos -> selectedIndex = indexForX(pos.x) }
            }
            .pointerInput(points) {
                detectDragGestures(
                    onDragStart = { pos -> selectedIndex = indexForX(pos.x) },
                    onDrag = { change, _ ->
                        selectedIndex = indexForX(change.position.x)
                        change.consume()
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val leftPad = leftPadPx
            val rightPad = rightPadPx
            val topPad = topPadPx
            val bottomPad = bottomPadPx
            val graphWidth = size.width - leftPad - rightPad
            val graphHeight = size.height - topPad - bottomPad
            if (graphWidth <= 0f || graphHeight <= 0f) return@Canvas

            val range = (maxVal - minVal).coerceAtLeast(0.0001)
            val stepX = if (points.size <= 1) 0f else graphWidth / (points.size - 1)

            val gridCount = 4
            for (i in 0..gridCount) {
                val ratio = i.toFloat() / gridCount
                val y = topPad + graphHeight * (1f - ratio)
                val valueLabel = formatMetric(minVal + range * ratio)
                drawLine(
                    color = gridLineColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = valueLabel,
                    topLeft = Offset(10f, y - 20f),
                    style = TextStyle(color = textColor, fontSize = 10.sp),
                )
            }

            chartTarget?.let { target ->
                val targetY = topPad + graphHeight *
                    (1f - ((target - minVal) / range).toFloat()).coerceIn(0f, 1f)
                drawLine(
                    color = targetLineColor,
                    start = Offset(leftPad, targetY),
                    end = Offset(size.width - rightPad, targetY),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = context.getString(R.string.chart_target_kg, formatMetric(target), unit),
                    topLeft = Offset(leftPad + 6f, targetY - 28f),
                    style = TextStyle(
                        color = targetLineColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }

            val pts = points.mapIndexed { idx, pair ->
                val x = if (points.size <= 1) leftPad + graphWidth / 2f else leftPad + idx * stepX
                val y = topPad + graphHeight *
                    (1f - ((pair.second - minVal) / range).toFloat()).coerceIn(0f, 1f)
                Offset(x, y)
            }

            val fillPath = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                lineTo(pts.last().x, topPad + graphHeight)
                lineTo(pts.first().x, topPad + graphHeight)
                close()
            }
            drawPath(
                path = fillPath,
                color = lineColor.copy(alpha = 0.14f),
            )

            val strokeWidth = 8f
            for (i in 1 until pts.size) {
                val segmentColor = if (chartTarget != null) {
                    targetColor(points[i].second)
                } else {
                    metricStepTrend(
                        points[i - 1].second,
                        points[i].second,
                        decreaseIsPositive,
                    )?.color() ?: lineColor
                }
                drawLine(
                    color = segmentColor,
                    start = pts[i - 1],
                    end = pts[i],
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }

            pts.forEachIndexed { idx, point ->
                val isSelected = idx == selectedIndex
                val pointColor = if (chartTarget != null) {
                    targetColor(points[idx].second)
                } else {
                    lineColor
                }
                if (isSelected) {
                    drawLine(
                        color = pointColor.copy(alpha = 0.35f),
                        start = Offset(point.x, topPad),
                        end = Offset(point.x, topPad + graphHeight),
                        strokeWidth = 3f,
                    )
                }
                drawCircle(
                    color = pointColor,
                    radius = if (isSelected) 14f else 8f,
                    center = point
                )
                drawCircle(
                    color = markerCoreColor,
                    radius = if (isSelected) 5f else 3f,
                    center = point,
                )
            }
        }

        if (selectedIndex in points.indices && canvasSize.width > 0) {
            val pair = points[selectedIndex]
            val pos = pointOffset(selectedIndex)
            val prev = points.getOrNull(selectedIndex - 1)
            val delta = prev?.let { pair.second - it.second }
            val trend = prev?.let {
                metricStepTrend(it.second, pair.second, decreaseIsPositive)
            }
            val targetDifference = chartTarget?.let { pair.second - it }
            val targetStatusColor = chartTarget?.let { targetColor(pair.second) }
            val targetStatusText = targetDifference?.let { difference ->
                when {
                    kotlin.math.abs(difference) < 0.05 -> context.getString(R.string.chart_target_2)
                    difference > 0.0 -> context.getString(
                        R.string.chart_above_target_kg,
                        formatMetric(difference),
                        unit,
                    )
                    else -> context.getString(
                        R.string.chart_below_target_kg,
                        formatMetric(-difference),
                        unit,
                    )
                }
            }
            val valueText = "${formatMetric(pair.second)}$unit"
            val bubbleMaxWidth = with(density) { 220.dp.toPx() }
            val bubbleApproxHeight = with(density) { 78.dp.toPx() }
            val x = (pos.x - bubbleMaxWidth / 2f)
                .coerceIn(0f, (canvasSize.width - bubbleMaxWidth).coerceAtLeast(0f))
            val y = (pos.y - bubbleApproxHeight - with(density) { 10.dp.toPx() })
                .coerceAtLeast(0f)

            Surface(
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .padding(horizontal = 4.dp),
                shape = appShape(12.dp),
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        pair.first,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        valueText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (targetStatusText != null && targetStatusColor != null) {
                        Text(
                            targetStatusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = targetStatusColor,
                            fontWeight = FontWeight.Medium,
                        )
                    } else if (delta != null && trend != null) {
                        val rose = delta > 0.0
                        // Direction of change (not health judgment — color carries that).
                        val hint = if (rose) {
                            context.getString(R.string.chart_increased)
                        } else {
                            context.getString(R.string.chart_decreased)
                        }
                        val sign = if (delta > 0) "+" else ""
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = if (rose) {
                                    Icons.Filled.ArrowDropUp
                                } else {
                                    Icons.Filled.ArrowDropDown
                                },
                                contentDescription = null,
                                tint = trend.color(),
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                "$hint · $sign${formatMetric(delta)}$unit",
                                style = MaterialTheme.typography.labelMedium,
                                color = trend.color(),
                            )
                        }
                    } else if (selectedIndex == 0) {
                        Text(
                            stringResource(R.string.charts_first_reading_in_range),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private val TrendGreen = Color(0xFF22C55E)
private val TrendRed = Color(0xFFEF4444)

private enum class MetricStepTrend { Improved, Worsened }

private fun MetricStepTrend.color(): Color = when (this) {
    MetricStepTrend.Improved -> TrendGreen
    MetricStepTrend.Worsened -> TrendRed
}

private fun metricStepTrend(
    prev: Double,
    curr: Double,
    decreaseIsPositive: Boolean,
): MetricStepTrend? {
    val delta = curr - prev
    if (kotlin.math.abs(delta) < 1e-4) return null
    val improved = if (delta < 0.0) decreaseIsPositive else !decreaseIsPositive
    return if (improved) MetricStepTrend.Improved else MetricStepTrend.Worsened
}

/** Trims trailing ".0" so whole numbers read cleanly while decimals keep one place. */
private fun formatMetric(value: Double): String {
    val rounded = (value * 10).toInt() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

/** A calendar day rendered in the contribution-style calories-burned heatmap. */
@Immutable
private data class CaloriesHeatmapDay(
    val date: String,
    val calories: Int,
    val level: Int
)

@Immutable
private data class CaloriesHeatmapMonthLabel(
    val weekIndex: Int,
    val label: String
)

@Immutable
private data class CaloriesHeatmapGrid(
    val cells: List<CaloriesHeatmapDay?>,
    val days: List<CaloriesHeatmapDay>,
    val weekCount: Int,
    val monthLabels: List<CaloriesHeatmapMonthLabel>
)

private fun buildCaloriesHeatmapGrid(
    summaries: List<ExerciseDailySummary>,
    rangeStart: String,
    rangeEnd: String
): CaloriesHeatmapGrid {
    if (rangeStart > rangeEnd || rangeStart.length < 7 || rangeEnd.length < 7) {
        return CaloriesHeatmapGrid(emptyList(), emptyList(), 0, emptyList())
    }

    val caloriesByDate = summaries
        .asSequence()
        .filter { it.dateString in rangeStart..rangeEnd }
        .associate { it.dateString to it.totalBurned.coerceAtLeast(0) }
    val positiveValues = caloriesByDate.values.filter { it > 0 }.distinct().sorted()

    fun levelFor(calories: Int): Int {
        if (calories <= 0) return 0
        if (positiveValues.size <= 1) return 4
        val rank = positiveValues.binarySearch(calories).coerceAtLeast(0)
        return 1 + rank * 3 / positiveValues.lastIndex
    }

    val days = buildList {
        var date = rangeStart
        while (date <= rangeEnd) {
            val calories = caloriesByDate[date] ?: 0
            add(CaloriesHeatmapDay(date, calories, levelFor(calories)))
            date = DateUtils.addDays(date, 1)
        }
    }
    val cells = mutableListOf<CaloriesHeatmapDay?>()
    val monthLabels = mutableListOf<CaloriesHeatmapMonthLabel>()
    var month = rangeStart.take(7)
    val endMonth = rangeEnd.take(7)
    while (month <= endMonth) {
        val monthDays = days.filter { it.date.startsWith(month) }
        if (monthDays.isNotEmpty()) {
            monthLabels += CaloriesHeatmapMonthLabel(
                weekIndex = cells.size / 7,
                label = DateUtils.monthLabel(month).substringBefore(" ")
            )
            val leadingCells = Calendar.getInstance().run {
                time = DateUtils.parse(monthDays.first().date)
                get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
            }
            repeat(leadingCells) { cells += null }
            cells += monthDays
            val trailingCells = (7 - cells.size % 7) % 7
            repeat(trailingCells) { cells += null }
        }
        month = DateUtils.addMonths(month, 1)
    }
    return CaloriesHeatmapGrid(
        cells = cells,
        days = days,
        weekCount = cells.size / 7,
        monthLabels = monthLabels
    )
}

/** GitHub-style contribution calendar with weeks in one horizontally scrollable strip. */
@Composable
fun CaloriesBurnedHeatmap(
    summaries: List<ExerciseDailySummary>,
    rangeStart: String,
    rangeEnd: String,
    modifier: Modifier = Modifier
) {
    val grid = remember(summaries, rangeStart, rangeEnd) {
        buildCaloriesHeatmapGrid(summaries, rangeStart, rangeEnd)
    }
    var selectedDate by remember(rangeStart, rangeEnd) { mutableStateOf<String?>(null) }

    if (grid.weekCount == 0) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.charts_no_calendar_days_to_show), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val colorScheme = MaterialTheme.colorScheme
    val baseColor = colorScheme.surfaceContainerHighest
    val heatColors = listOf(
        androidx.compose.ui.graphics.lerp(baseColor, colorScheme.onSurface, 0.12f),
        androidx.compose.ui.graphics.lerp(baseColor, colorScheme.primary, 0.28f),
        androidx.compose.ui.graphics.lerp(baseColor, colorScheme.primary, 0.48f),
        androidx.compose.ui.graphics.lerp(baseColor, colorScheme.primary, 0.72f),
        colorScheme.primary
    )
    val selectedDay = selectedDate?.let { date -> grid.days.firstOrNull { it.date == date } }
    val scrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val context = LocalContext.current
    val weekdayMon = stringResource(R.string.chart_mon)
    val weekdayWed = stringResource(R.string.chart_wed)
    val weekdayFri = stringResource(R.string.chart_fri)
    val noDaySelected = stringResource(R.string.chart_no_day_selected)
    val noHeatmapDaySelected = stringResource(R.string.chart_no_heatmap_day_selected)
    val cellSize = 11.dp
    val cellGap = 3.dp
    val cellStride = cellSize + cellGap
    val monthLabelHeight = 20.dp
    val canvasWidth = cellStride * grid.weekCount
    val canvasHeight = monthLabelHeight + cellStride * 7
    val cellSizePx = with(density) { cellSize.toPx() }
    val cellStridePx = with(density) { cellStride.toPx() }
    val monthLabelHeightPx = with(density) { monthLabelHeight.toPx() }
    val cornerRadiusPx = appCornerRadiusPx(with(density) { 2.dp.toPx() })
    val selectedStrokePx = with(density) { 1.5.dp.toPx() }
    val monthLabelStyle = MaterialTheme.typography.labelSmall.copy(
        color = colorScheme.onSurfaceVariant,
        fontSize = 9.sp
    )
    val accessibilityMonths = remember(grid.days) {
        grid.days.groupBy { it.date.take(7) }.entries.toList()
    }

    LaunchedEffect(scrollState.maxValue, rangeEnd) {
        if (scrollState.maxValue > 0) scrollState.scrollTo(scrollState.maxValue)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.width(26.dp)) {
                Spacer(Modifier.height(monthLabelHeight))
                listOf("", weekdayMon, "", weekdayWed, "", weekdayFri, "").forEach { label ->
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(cellStride),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (label.isNotEmpty()) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            val calendarContentDescription =
                stringResource(R.string.charts_calories_burned_contribution_calendar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState)
                    .semantics {
                        contentDescription = calendarContentDescription
                        stateDescription = selectedDay?.let {
                            context.getString(
                                R.string.chart_selected_calories_burned,
                                DateUtils.displayDateSubtitle(it.date),
                                it.calories.toString(),
                            )
                        } ?: noDaySelected
                    }
            ) {
                Box(
                    modifier = Modifier
                        .width(canvasWidth)
                        .height(canvasHeight)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(grid.cells, selectedDate) {
                                detectTapGestures { tap ->
                                    val localY = tap.y - monthLabelHeightPx
                                    if (tap.x < 0f || localY < 0f) return@detectTapGestures
                                    val week = (tap.x / cellStridePx).toInt()
                                    val weekday = (localY / cellStridePx).toInt()
                                    if (week !in 0 until grid.weekCount || weekday !in 0..6) {
                                        return@detectTapGestures
                                    }
                                    grid.cells[week * 7 + weekday]?.let { day ->
                                        selectedDate = if (selectedDate == day.date) null else day.date
                                    }
                                }
                            }
                    ) {
                        grid.monthLabels.forEach { month ->
                            val measured = textMeasurer.measure(month.label, monthLabelStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(month.weekIndex * cellStridePx, 0f)
                            )
                        }
                        grid.cells.forEachIndexed { index, day ->
                            day ?: return@forEachIndexed
                            val week = index / 7
                            val weekday = index % 7
                            val topLeft = Offset(
                                x = week * cellStridePx,
                                y = monthLabelHeightPx + weekday * cellStridePx
                            )
                            drawRoundRect(
                                color = heatColors[day.level],
                                topLeft = topLeft,
                                size = Size(cellSizePx, cellSizePx),
                                cornerRadius = CornerRadius(cornerRadiusPx)
                            )
                            if (day.date == selectedDate) {
                                drawRoundRect(
                                    color = colorScheme.onSurface,
                                    topLeft = topLeft,
                                    size = Size(cellSizePx, cellSizePx),
                                    cornerRadius = CornerRadius(cornerRadiusPx),
                                    style = Stroke(width = selectedStrokePx)
                                )
                            }
                        }
                    }

                    accessibilityMonths.forEachIndexed { index, (month, days) ->
                        val startWeek = grid.monthLabels[index].weekIndex
                        val endWeek = grid.monthLabels.getOrNull(index + 1)?.weekIndex
                            ?: grid.weekCount
                        val selectedMonthDay = selectedDay?.takeIf { it.date.startsWith(month) }
                        Box(
                            modifier = Modifier
                                .offset(x = cellStride * startWeek)
                                .width(cellStride * (endWeek - startWeek))
                                .height(canvasHeight)
                                .semantics {
                                    contentDescription = context.getString(
                                        R.string.chart_calories_burned,
                                        DateUtils.monthLabel(month),
                                    )
                                    stateDescription = selectedMonthDay?.let {
                                        context.getString(
                                            R.string.chart_selected_calories_burned,
                                            DateUtils.displayDateSubtitle(it.date),
                                            it.calories.toString(),
                                        )
                                    } ?: noDaySelected
                                    customActions = days.map { day ->
                                        CustomAccessibilityAction(
                                            label = context.getString(
                                                R.string.chart_calories_burned_2,
                                                DateUtils.displayDateSubtitle(day.date),
                                                day.calories.toString(),
                                            )
                                        ) {
                                            selectedDate = if (selectedDate == day.date) {
                                                null
                                            } else {
                                                day.date
                                            }
                                            true
                                        }
                                    }
                                }
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = selectedDay?.let {
                        context.getString(
                            R.string.chart_calories_burned_2,
                            DateUtils.displayDateSubtitle(it.date),
                            it.calories.toString(),
                        )
                    } ?: noHeatmapDaySelected
                },
            shape = appShape(10.dp),
            color = baseColor
        ) {
            if (selectedDay == null) {
                Text(
                    text = stringResource(R.string.charts_swipe_the_calendar_and_tap_a),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateUtils.displayDateSubtitle(selectedDay.date),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${selectedDay.calories} kcal",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.charts_less),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant
            )
            heatColors.forEach { color ->
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(appShape(2.dp))
                        .background(color)
                )
            }
            Text(
                text = stringResource(R.string.charts_more),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}
