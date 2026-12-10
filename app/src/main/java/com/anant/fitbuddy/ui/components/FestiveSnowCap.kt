package com.anant.fitbuddy.ui.components

import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.LocalReduceMotion
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private val SnowShade = Color(0xFFD3E4F4)

/** Whether snow caps are shown at all; when false nothing settles and nothing is left over. */
val LocalSnowfallEnabled = compositionLocalOf { true }

/** Root-coordinate position of every tap in the app, so nearby snow caps can shake. */
object SnowShake {
    private val _taps = MutableSharedFlow<Offset>(extraBufferCapacity = 8)
    val taps: SharedFlow<Offset> = _taps

    fun tap(rootPosition: Offset) {
        _taps.tryEmit(rootPosition)
    }
}

/**
 * Publishes taps (not scrolls or drags) to [SnowShake] without consuming them. Put it once near
 * the root of the UI.
 */
fun Modifier.snowTapSource(): Modifier = composed {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val slop = LocalViewConfiguration.current.touchSlop
    this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(slop) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > slop) break
                    if (change.changedToUp()) {
                        SnowShake.tap(origin + change.position)
                        break
                    }
                }
            }
        }
}

private class Grain(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val life: Float,
    /** Seconds it keeps clinging before letting go; farther from the tap lets go later. */
    var delay: Float,
    val gravityScale: Float,
    val flutter: Float,
) {
    var age = 0f
}

/**
 * A heap of snow along one edge. It grows slowly while it snows, slumps into a natural slope,
 * and when shaken lets go of loose grains that flutter down and fade, then regrows.
 * Positions are px relative to the component's top-left; [edge] is how far the component's own
 * outline sits below y = 0 at each column, so the heap hugs rounded corners.
 * [dp] is px per dp.
 */
private class SnowPile(seed: Int, private val dp: Float) {
    private val rng = Random(seed)
    private val phaseA = rng.nextFloat() * 6.28f
    private val phaseB = rng.nextFloat() * 6.28f

    var width = 0f
        private set
    var maxHeight = 0f
        private set
    var columns = 0
        private set
    var columnWidth = 0f
        private set
    var heights = FloatArray(0)
        private set
    var edge = FloatArray(0)
        private set
    private var caps = FloatArray(0)
    private var jitter = FloatArray(0)

    val grains = ArrayList<Grain>()
    val outline = Path()
    private var shakeAge = 99f
    private var shakePower = 0f

    fun layout(
        width: Float,
        maxHeight: Float,
        taper: Float,
        initialFill: Float,
        edgeAt: (Float) -> Float,
    ) {
        val old = heights
        val oldCols = columns
        this.width = width
        this.maxHeight = maxHeight
        columns = (width / (5f * dp)).toInt().coerceAtLeast(6)
        columnWidth = width / columns
        edge = FloatArray(columns) { edgeAt((it + 0.5f) * columnWidth) }
        caps = FloatArray(columns) { c ->
            val x = (c + 0.5f) * columnWidth
            val lump = (sin(c * 0.33f + phaseA) + 0.5f * sin(c * 0.91f + phaseB)) / 1.5f
            val envelope = if (taper <= 0f) 1f else smooth(min(x, width - x) / taper)
            maxHeight * (0.62f + 0.38f * lump) * envelope
        }
        jitter = FloatArray(columns) { rng.nextFloat() }
        heights = FloatArray(columns) { c ->
            if (oldCols > 0) old[(c * oldCols / columns).coerceIn(0, oldCols - 1)].coerceAtMost(caps[c])
            else caps[c] * initialFill
        }
    }

    private fun smooth(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun isGrowing(): Boolean {
        for (c in 0 until columns) if (heights[c] < caps[c] - 0.05f) return true
        return false
    }

    fun isBusy(grow: Boolean): Boolean =
        grains.isNotEmpty() || shakeAge < 0.8f || (grow && isGrowing())

    /** Brief damped vertical jiggle of what's left on the ledge. */
    fun wobble(): Float = sin(shakeAge * 38f) * exp(-shakeAge * 8f) * shakePower * 0.9f * dp

    /** [localX] is the tap's x relative to the pile's left edge. */
    fun shake(localX: Float, power: Float) {
        if (columns == 0 || power < 0.04f) return
        val sigma = 75f * dp
        shakeAge = 0f
        shakePower = max(shakePower * 0.5f, power)
        var c = 0
        while (c < columns) {
            val group = (2 + rng.nextInt(3)).coerceAtMost(columns - c)
            var removedSum = 0f
            var heightSum = 0f
            for (k in c until c + group) {
                val dx = ((k + 0.5f) * columnWidth - localX) / sigma
                val weight = power * exp(-dx * dx)
                val r = (weight * (0.4f + 0.6f * rng.nextFloat())).coerceIn(0f, 1f)
                val removed = heights[k] * r
                heightSum += heights[k]
                removedSum += removed
                heights[k] -= removed
                if (heights[k] < CRUMB * dp) heights[k] = 0f
            }
            val avgRemoved = removedSum / group
            if (avgRemoved > 0.35f * dp && grains.size < MAX_GRAINS) {
                val cx = (c + group / 2f) * columnWidth
                val away = ((cx - localX) / sigma).coerceIn(-1.6f, 1.6f)
                val remaining = heightSum / group - avgRemoved
                val groundY = edge[(c + group / 2).coerceIn(0, columns - 1)]
                val count = (avgRemoved * group * columnWidth / (5f * dp * dp)).toInt().coerceIn(1, 7)
                repeat(count) {
                    grains += Grain(
                        x = cx + (rng.nextFloat() - 0.5f) * group * columnWidth,
                        y = groundY - remaining - rng.nextFloat() * avgRemoved,
                        vx = away * 26f * dp + (rng.nextFloat() - 0.5f) * 34f * dp,
                        vy = -(rng.nextFloat() * 26f - 4f) * dp,
                        radius = (0.6f + rng.nextFloat() * rng.nextFloat() * 2.4f) * dp,
                        life = 0.8f + rng.nextFloat() * 0.8f,
                        delay = abs(away) * 0.07f + rng.nextFloat() * 0.12f,
                        gravityScale = 0.35f + rng.nextFloat() * 0.5f,
                        flutter = rng.nextFloat() * 6.28f,
                    )
                }
            }
            c += group
        }
    }

    fun step(dt: Float, grow: Boolean) {
        shakeAge += dt
        if (grow) {
            for (c in 0 until columns) {
                if (heights[c] < caps[c]) {
                    val rate = caps[c] / GROW_SECONDS * (0.6f + 0.8f * jitter[c])
                    heights[c] = min(caps[c], heights[c] + rate * dt)
                }
            }
        }
        // Slumping: steep drops between neighbours relax so a shaken pile settles into a slope.
        val maxDiff = columnWidth * 1.05f
        val flow = min(1f, dt * 9f) * 0.5f
        repeat(2) {
            for (c in 0 until columns - 1) {
                val d = heights[c] - heights[c + 1]
                if (abs(d) > maxDiff) {
                    val move = (abs(d) - maxDiff) * flow
                    val sign = if (d > 0) 1f else -1f
                    heights[c] -= sign * move
                    heights[c + 1] += sign * move
                }
            }
        }

        val gravity = 1100f * dp
        val it = grains.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (p.delay > 0f) {
                p.delay -= dt
                continue
            }
            p.age += dt
            p.vy = min(p.vy + gravity * p.gravityScale * dt, 230f * dp * p.gravityScale + 60f * dp)
            p.vx += sin(p.age * 8f + p.flutter) * 60f * dp * dt
            p.vx *= 1f - 2f * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.age >= p.life) it.remove()
        }
    }

    private companion object {
        const val GROW_SECONDS = 80f
        /** Anything thinner than this many dp is swept away instead of left as a hairline. */
        const val CRUMB = 0.6f
        const val MAX_GRAINS = 220
    }
}

/** How far below the bounds' top a rounded outline sits at [x]; 0 for anything else. */
private fun roundedEdgeAt(outline: Outline, x: Float): Float {
    val rr = (outline as? Outline.Rounded)?.roundRect ?: return 0f
    val tl = rr.topLeftCornerRadius
    val tr = rr.topRightCornerRadius
    return when {
        tl.x > 0f && x < rr.left + tl.x -> {
            val dx = (rr.left + tl.x - x) / tl.x
            tl.y * (1f - sqrt(max(0f, 1f - dx * dx)))
        }
        tr.x > 0f && x > rr.right - tr.x -> {
            val dx = (x - (rr.right - tr.x)) / tr.x
            tr.y * (1f - sqrt(max(0f, 1f - dx * dx)))
        }
        else -> 0f
    }
}

/**
 * Snow that settles on the top edge of a component, following the curve of its [shape]. It builds
 * up while snowfall is on, and a tap on the component or near it shakes the nearby snow off as
 * loose grains. Draws nothing at all when snowfall is off. Pass [live] = false for a static
 * pile (previews, which ignore the snowfall switch).
 *
 * Draws above the component's bounds, so make sure no parent clips it.
 */
fun Modifier.festiveSnowCap(
    enabled: Boolean = true,
    /** Height of the tallest part of a full pile. */
    depth: Dp = 8.dp,
    /** Fade the pile to nothing this far in from each end (for rounded components). */
    taper: Dp = 0.dp,
    live: Boolean = true,
    shape: Shape = RectangleShape,
): Modifier = if (!enabled) this else composed {
    val snowing = LocalSnowfallEnabled.current
    if (live && !snowing) return@composed Modifier

    val density = LocalDensity.current
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val reduce = LocalReduceMotion.current
    val animated = live && !reduce && remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
    val pile = remember(density.density) {
        SnowPile(seed = System.identityHashCode(Any()), dp = density.density)
    }
    val frame = remember { mutableLongStateOf(0L) }
    val wake = remember { Channel<Unit>(Channel.CONFLATED) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val grow by rememberUpdatedState(snowing && animated)
    val depthPx = with(density) { depth.toPx() }
    val taperPx = with(density) { taper.toPx() }

    if (animated) {
        LaunchedEffect(pile) {
            SnowShake.taps.collect { p ->
                val b = bounds ?: return@collect
                val dx = max(max(b.left - p.x, 0f), p.x - b.right)
                val dy = max(max(b.top - p.y, 0f), p.y - b.bottom)
                val reach = 150f * density.density
                val d = hypot(dx, dy)
                if (d > reach) return@collect
                pile.shake(p.x - b.left, (1f - d / reach).pow(1.3f))
                wake.trySend(Unit)
            }
        }
        LaunchedEffect(pile) {
            var last = -1L
            while (true) {
                if (!pile.isBusy(grow)) {
                    last = -1L
                    wake.receive()
                }
                withInfiniteAnimationFrameMillis { now ->
                    val dt = if (last < 0) 0.016f else ((now - last) / 1000f).coerceAtMost(0.05f)
                    last = now
                    pile.step(dt, grow)
                    frame.longValue = now
                }
            }
        }
    }

    Modifier
        .onGloballyPositioned { coords ->
            bounds = coords.boundsInRoot()
            val outline = shape.createOutline(
                Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                layoutDirection,
                density,
            )
            pile.layout(
                width = coords.size.width.toFloat(),
                maxHeight = depthPx,
                taper = taperPx,
                initialFill = if (animated) 0.65f else 0.9f,
                edgeAt = { x -> roundedEdgeAt(outline, x) },
            )
            wake.trySend(Unit)
        }
        .drawWithContent {
            drawContent()
            frame.longValue // subscribe: redraw every simulation frame
            val n = pile.columns
            if (n == 0) return@drawWithContent
            val seat = 1.5.dp.toPx()
            val lift = pile.wobble()
            val colW = pile.columnWidth
            val edge = pile.edge
            val heights = pile.heights

            val path = pile.outline
            path.rewind()
            val crumb = 0.6.dp.toPx()
            var any = false
            for (i in 0 until n) if (heights[i] > crumb) { any = true; break }
            if (any) {
                fun top(i: Int): Float {
                    val h = heights[i]
                    return if (h > crumb) edge[i] + seat + lift - (h - crumb) else edge[i] + seat
                }
                path.moveTo(0f, edge[0] + seat)
                path.lineTo(0f, top(0))
                for (i in 0 until n - 1) {
                    val y0 = top(i)
                    val y1 = top(i + 1)
                    path.quadraticTo((i + 0.5f) * colW, y0, (i + 1) * colW, (y0 + y1) / 2f)
                }
                path.lineTo(size.width, top(n - 1))
                path.lineTo(size.width, edge[n - 1] + seat)
                for (i in n - 1 downTo 0) path.lineTo((i + 0.5f) * colW, edge[i] + seat)
                path.close()
                drawPath(
                    path,
                    Brush.verticalGradient(
                        colors = listOf(ChristmasColors.Snow, SnowShade),
                        startY = seat - pile.maxHeight,
                        endY = seat + pile.maxHeight * 0.4f,
                    ),
                )
            }

            for (p in pile.grains) {
                val fade = ((p.life - p.age) / (p.life * 0.45f)).coerceIn(0f, 1f)
                val a = if (p.delay > 0f) 1f else fade
                drawCircle(ChristmasColors.Snow.copy(alpha = a * 0.95f), p.radius, Offset(p.x, p.y))
                if (p.radius > 1.6.dp.toPx()) {
                    drawCircle(
                        SnowShade.copy(alpha = a * 0.55f),
                        p.radius * 0.6f,
                        Offset(p.x + p.radius * 0.2f, p.y + p.radius * 0.25f),
                    )
                }
            }
        }
}
