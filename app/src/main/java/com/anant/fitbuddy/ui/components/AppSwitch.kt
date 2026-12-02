package com.anant.fitbuddy.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.graphics.shapes.Morph
import com.anant.fitbuddy.ui.haptics.rememberAppHaptics
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.ExpressiveMotion
import com.anant.fitbuddy.ui.theme.isFestiveTheme
import com.anant.fitbuddy.ui.theme.isMakoStyle
import androidx.compose.runtime.getValue

private val MakoTrackWidth = 52.dp
private val MakoTrackHeight = 32.dp
private val MakoThumbSize = 20.dp
private val MakoThumbInset = 4.dp
private val Sharp = RoundedCornerShape(0.dp)

/**
 * Theme-aware switch: Material3 pill in Material mode, sharp rectangular track/thumb in Mako.
 */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val haptics = rememberAppHaptics()
    val gatedChange: ((Boolean) -> Unit)? = onCheckedChange?.let { change ->
        { next ->
            haptics.toggle(next)
            change(next)
        }
    }
    if (isFestiveTheme()) {
        ChristmasSwitch(
            checked = checked,
            onCheckedChange = gatedChange,
            modifier = modifier,
            enabled = enabled,
            interactionSource = interactionSource,
        )
    } else if (isMakoStyle()) {
        MakoSwitch(
            checked = checked,
            onCheckedChange = gatedChange,
            modifier = modifier,
            enabled = enabled,
            interactionSource = interactionSource,
        )
    } else {
        Switch(
            checked = checked,
            onCheckedChange = gatedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            interactionSource = interactionSource,
        )
    }
}

@Composable
private fun MakoSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val trackColor = when {
        !enabled && checked -> scheme.primary.copy(alpha = 0.38f)
        !enabled -> scheme.surfaceVariant.copy(alpha = 0.38f)
        checked -> scheme.primary
        else -> scheme.surfaceVariant
    }
    val borderColor = when {
        !enabled -> scheme.outline.copy(alpha = 0.38f)
        checked -> scheme.primary
        else -> scheme.outline
    }
    val thumbColor = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.38f)
        checked -> scheme.onPrimary
        else -> scheme.outline
    }

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) {
            MakoTrackWidth - MakoThumbSize - MakoThumbInset
        } else {
            MakoThumbInset
        },
        animationSpec = tween(durationMillis = 180),
        label = "makoSwitchThumb",
    )
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val toggleable = if (onCheckedChange != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = source,
                indication = null,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(toggleable)
            .width(MakoTrackWidth)
            .height(MakoTrackHeight)
            .border(1.5.dp, borderColor, Sharp)
            .background(trackColor, Sharp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(MakoThumbSize)
                .background(thumbColor, Sharp)
        )
    }
}

private val ChristmasThumbOff = 18.dp
private val ChristmasThumbOn = 26.dp

/** Rounded track; the thumb springs across and morphs bauble → spinning gold star when on. */
@Composable
private fun ChristmasSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val trackShape: Shape = if (isMakoStyle()) Sharp else CircleShape
    val trackColor = when {
        !enabled && checked -> scheme.primary.copy(alpha = 0.38f)
        !enabled -> scheme.surfaceVariant.copy(alpha = 0.38f)
        checked -> scheme.primary
        else -> scheme.surfaceVariant
    }
    val borderColor = when {
        !enabled -> scheme.outline.copy(alpha = 0.38f)
        checked -> scheme.primary
        else -> scheme.outline
    }
    val thumbColor by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.onSurface.copy(alpha = 0.38f)
            checked -> ChristmasColors.Gold
            else -> scheme.outline
        },
        animationSpec = ExpressiveMotion.defaultEffects(),
        label = "christmasSwitchColor",
    )
    val morph = remember { Morph(FestivePolygons.Ornament, FestivePolygons.Star) }
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "christmasSwitchProgress",
    )
    val thumbSize = lerp(ChristmasThumbOff, ChristmasThumbOn, progress)
    val offOffset = (MakoTrackHeight - ChristmasThumbOff) / 2
    val onOffset = MakoTrackWidth - ChristmasThumbOn - 1.dp
    val thumbOffset = lerp(offOffset, onOffset, progress)

    val source = interactionSource ?: remember { MutableInteractionSource() }
    val toggleable = if (onCheckedChange != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = source,
                indication = null,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(toggleable)
            .width(MakoTrackWidth)
            .height(MakoTrackHeight)
            .border(1.5.dp, borderColor, trackShape)
            .background(trackColor, trackShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .graphicsLayer { rotationZ = 144f * progress }
                .background(thumbColor, MorphShape(morph, progress))
        )
    }
}
