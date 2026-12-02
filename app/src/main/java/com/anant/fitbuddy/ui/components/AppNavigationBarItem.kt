package com.anant.fitbuddy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import com.anant.fitbuddy.ui.haptics.rememberAppHaptics
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.ExpressiveMotion
import com.anant.fitbuddy.ui.theme.LocalReduceMotion
import com.anant.fitbuddy.ui.theme.isChristmasStyle
import com.anant.fitbuddy.ui.theme.isFestiveTheme
import com.anant.fitbuddy.ui.theme.isMakoStyle
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue

/** M3 ActiveIndicator 56×32 around a 24dp icon. */
private val IndicatorWidth = 56.dp
private val IndicatorHeight = 32.dp
private val IndicatorToLabelGap = 4.dp
/** Top inset of the indicator inside an 80dp nav item (M3 NavigationBar). */
private val IndicatorVerticalOffset = 12.dp
private val NavItemMinHeight = 80.dp
private val Sharp = RoundedCornerShape(0.dp)
private val PillIndicator = RoundedCornerShape(IndicatorHeight / 2)
/** Christmas indicator: the holly-leaf silhouette scaled to the 56×32 pill. */
private val HollyIndicator = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomEnd = 18.dp, bottomStart = 6.dp)

/**
 * Bottom-nav item: Material pill in Material mode; same expand/fade/ripple behaviour with a
 * sharp rectangle in Mako.
 */
@Composable
fun RowScope.AppNavigationBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable (() -> Unit)? = null,
    alwaysShowLabel: Boolean = true,
    /** Christmas only: picks the icon's signature move (0 swing, 1 spin, else hop). */
    festiveVariant: Int = 0,
) {
    val haptics = rememberAppHaptics()
    val gatedClick = {
        if (!selected) haptics.segment()
        onClick()
    }
    if (isMakoStyle() || isFestiveTheme()) {
        MakoNavigationBarItem(
            selected = selected,
            onClick = gatedClick,
            icon = icon,
            modifier = modifier,
            enabled = enabled,
            label = label,
            alwaysShowLabel = alwaysShowLabel,
            festive = isFestiveTheme(),
            festiveVariant = festiveVariant,
        )
    } else {
        NavigationBarItem(
            selected = selected,
            onClick = gatedClick,
            icon = icon,
            modifier = modifier,
            enabled = enabled,
            label = label,
            alwaysShowLabel = alwaysShowLabel,
            colors = NavigationBarItemDefaults.colors(),
        )
    }
}

@Composable
private fun RowScope.MakoNavigationBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable (() -> Unit)?,
    alwaysShowLabel: Boolean,
    /** Christmas: overshooting Expressive springs, icon swing/spin/hop, confetti burst and a Santa hat. */
    festive: Boolean = false,
    festiveVariant: Int = 0,
) {
    val colors = NavigationBarItemDefaults.colors()
    val indicatorShape = when {
        isMakoStyle() -> Sharp
        isChristmasStyle() -> HollyIndicator
        else -> PillIndicator
    }
    val interactionSource = remember { MutableInteractionSource() }
    var itemWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    // Remap item presses into indicator-local coords (same trick as M3 NavigationBarItem).
    val deltaOffset = with(density) {
        val indicatorWidthPx = IndicatorWidth.roundToPx()
        Offset(
            x = (itemWidthPx - indicatorWidthPx).toFloat() / 2f,
            y = IndicatorVerticalOffset.toPx(),
        )
    }
    val offsetInteractionSource = remember(interactionSource, deltaOffset) {
        OffsetMappedInteractionSource(interactionSource, deltaOffset)
    }

    // Mirror M3: alpha (effects) vs size (spatial) are separate so width expansion
    // does not starve the ripple — ripple lives on a fixed-size sibling.
    val reduce = LocalReduceMotion.current
    val alphaProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "makoNavAlpha",
    )
    val sizeProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (festive && !reduce) {
            ExpressiveMotion.fastSpatial()
        } else {
            spring(dampingRatio = 0.8f, stiffness = 400f)
        },
        label = "makoNavSize",
    )
    // kick: 1 → 0 on a bouncy spring, so overshoot makes each tab's icon swing, spin or hop.
    val kick = remember { Animatable(0f) }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(selected, festive, reduce) {
        if (festive && selected && !reduce) {
            coroutineScope {
                launch {
                    kick.snapTo(1f)
                    kick.animateTo(0f, spring(dampingRatio = 0.38f, stiffness = 260f))
                }
                launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(780, easing = LinearOutSlowInEasing))
                }
            }
        }
    }
    val starProgress by animateFloatAsState(
        targetValue = if (festive && selected) 1f else 0f,
        animationSpec = if (reduce) tween(120) else ExpressiveMotion.defaultSpatial(),
        label = "makoNavStar",
    )
    val iconColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.disabledIconColor
            selected -> colors.selectedIconColor
            else -> colors.unselectedIconColor
        },
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "makoNavIcon",
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.disabledTextColor
            selected -> colors.selectedTextColor
            else -> colors.unselectedTextColor
        },
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "makoNavLabel",
    )
    val showLabel = alwaysShowLabel || selected

    Column(
        modifier = modifier
            .weight(1f)
            .defaultMinSize(minHeight = NavItemMinHeight)
            .onSizeChanged { itemWidthPx = it.width }
            .selectable(
                selected = selected,
                onClick = onClick,
                enabled = enabled,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(IndicatorWidth, IndicatorHeight),
            contentAlignment = Alignment.Center,
        ) {
            // Expanding fill — width only; no indication here.
            Box(
                modifier = Modifier
                    .height(IndicatorHeight)
                    .width(IndicatorWidth * sizeProgress.coerceAtLeast(0f))
                    .graphicsLayer { alpha = alphaProgress }
                    .background(colors.selectedIndicatorColor, indicatorShape),
            )
            // Fixed-size ripple target (M3 separates this so re-taps still shimmer).
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(indicatorShape)
                    .indication(offsetInteractionSource, ripple()),
            )
            Box(
                modifier = Modifier.graphicsLayer {
                    if (!festive) return@graphicsLayer
                    val k = kick.value
                    when (festiveVariant) {
                        0 -> {
                            rotationZ = -38f * k
                            scaleX = 1f + 0.16f * k
                            scaleY = 1f + 0.16f * k
                        }
                        1 -> {
                            rotationZ = 360f * (1f - k)
                            scaleX = 1f + 0.22f * k
                            scaleY = 1f + 0.22f * k
                        }
                        else -> {
                            translationY = -14.dp.toPx() * k
                            scaleX = 1f - 0.22f * k
                            scaleY = 1f + 0.28f * k
                        }
                    }
                },
            ) {
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    icon()
                }
            }
            if (festive) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val b = burst.value
                    if (b >= 1f) return@Canvas
                    val ease = 1f - (1f - b) * (1f - b)
                    val fade = (1f - b).coerceIn(0f, 1f)
                    for (i in 0 until 10) {
                        val angle = (i * 36f + festiveVariant * 11f) * (PI.toFloat() / 180f)
                        val dist = 6.dp.toPx() + 22.dp.toPx() * ease
                        val x = center.x + cos(angle) * dist
                        val y = center.y + sin(angle) * dist + 10.dp.toPx() * b * b
                        val color = ChristmasColors.Bulbs[i % ChristmasColors.Bulbs.size]
                        if (i % 2 == 0) {
                            drawCircle(color.copy(alpha = fade), 1.7.dp.toPx() * (1f - 0.5f * b), Offset(x, y))
                        } else {
                            drawTidbit(Tidbit.STAR, Offset(x, y), 7.dp.toPx() * (1f - 0.3f * b), alpha = fade)
                        }
                    }
                }
                if (starProgress > 0.01f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 13.dp, y = (-5).dp)
                            .size(width = 15.dp, height = 11.dp)
                            .graphicsLayer {
                                scaleX = starProgress
                                scaleY = starProgress
                                rotationZ = -14f + 10f * kick.value
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                alpha = starProgress.coerceIn(0f, 1f)
                            }
                            .drawBehind {
                                drawSantaHat(Offset.Zero, size)
                            },
                    )
                }
            }
        }
        if (label != null && showLabel) {
            Spacer(Modifier.height(IndicatorToLabelGap))
            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = if (alwaysShowLabel) 1f else alphaProgress
                },
            ) {
                CompositionLocalProvider(LocalContentColor provides labelColor) {
                    label()
                }
            }
        }
    }
}

/**
 * Maps press positions from the full nav item into the indicator's local space so the ripple
 * draws on the sharp rect (same role as M3's internal MappedInteractionSource).
 */
private class OffsetMappedInteractionSource(
    underlying: InteractionSource,
    private val delta: Offset,
) : InteractionSource {
    private val mappedPresses = mutableMapOf<PressInteraction.Press, PressInteraction.Press>()

    override val interactions = underlying.interactions.map { interaction ->
        when (interaction) {
            is PressInteraction.Press -> {
                val mapped = PressInteraction.Press(interaction.pressPosition - delta)
                mappedPresses[interaction] = mapped
                mapped
            }
            is PressInteraction.Release -> {
                val mapped = mappedPresses.remove(interaction.press)
                if (mapped == null) interaction else PressInteraction.Release(mapped)
            }
            is PressInteraction.Cancel -> {
                val mapped = mappedPresses.remove(interaction.press)
                if (mapped == null) interaction else PressInteraction.Cancel(mapped)
            }
            else -> interaction
        }
    }
}
