package com.anant.fitbuddy.ui.components

import android.os.Build
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.anant.fitbuddy.data.settings.AppThemePreset
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.hollyShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.R
import com.anant.fitbuddy.data.settings.AppColorTheme
import com.anant.fitbuddy.data.settings.AppComponentStyle
import com.anant.fitbuddy.data.settings.AppDashboardLayout
import com.anant.fitbuddy.data.settings.AppFontOption
import com.anant.fitbuddy.data.settings.AppSettings
import com.anant.fitbuddy.ui.haptics.rememberAppHaptics
import com.anant.fitbuddy.ui.theme.Catppuccin
import com.anant.fitbuddy.ui.theme.ChristmasDarkColorScheme
import com.anant.fitbuddy.ui.theme.ExpressiveMotion
import com.anant.fitbuddy.ui.theme.GreenPrimaryDark
import com.anant.fitbuddy.ui.theme.GreenSecondaryDark
import com.anant.fitbuddy.ui.theme.TealTertiaryDark
import com.anant.fitbuddy.ui.theme.appShape
import com.anant.fitbuddy.ui.theme.isMakoStyle

/**
 * Themes card body. The picker is one row of complete looks (palette + shape + font together);
 * everything else lives in a collapsed Advanced block for people who want to mix their own.
 */
@Composable
fun ThemeSettingsSection(
    settings: AppSettings,
    onSave: (AppSettings) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val dynamicSwatch = remember(dark, context) { dynamicSwatch(context, dark) }
    val haptics = rememberAppHaptics()
    val current = AppThemePreset.current(settings)
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    val presets = AppThemePreset.entries.filter { it != AppThemePreset.MATERIAL_YOU || dynamicSwatch != null }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            presets.forEach { preset ->
                PresetTile(
                    preset = preset,
                    swatch = presetSwatch(preset, settings, dynamicSwatch),
                    selected = preset == current,
                    onClick = {
                        if (preset != current) {
                            haptics.segment()
                            onSave(preset.apply(settings))
                        }
                    },
                )
            }
        }

        AnimatedContent(
            targetState = current,
            transitionSpec = { fadeIn(ExpressiveMotion.defaultEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects()) },
            label = "themeHint",
        ) { preset ->
            Text(
                text = stringResource(preset?.hintRes ?: R.string.settings_theme_custom),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = current == AppThemePreset.CHRISTMAS) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_christmas_snowfall),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.settings_christmas_snowfall_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppSwitch(
                    checked = settings.christmasSnowfall,
                    onCheckedChange = { onSave(settings.copy(christmasSnowfall = it)) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_reduce_animations),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.settings_reduce_animations_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AppSwitch(
                checked = settings.reduceAnimations,
                onCheckedChange = { onSave(settings.copy(reduceAnimations = it)) },
            )
        }

        AdvancedHeader(open = advancedOpen, onToggle = { advancedOpen = !advancedOpen })
        AnimatedVisibility(visible = advancedOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionLabel(R.string.settings_theme_palette)
                PaletteGallery(settings, dynamicSwatch, onSave, onDynamicColorChange)

                SectionLabel(R.string.settings_theme_shape)
                ChoiceRow(
                    options = listOf(
                        AppComponentStyle.MATERIAL to R.string.settings_material,
                        AppComponentStyle.MAKO to R.string.settings_mako,
                        AppComponentStyle.CHRISTMAS to R.string.settings_christmas,
                    ),
                    selected = settings.componentStyle,
                    onSelect = { onSave(settings.copy(componentStyle = it)) },
                )

                SectionLabel(R.string.settings_font)
                ChoiceRow(
                    options = listOf(
                        AppFontOption.DEFAULT to R.string.settings_system_default,
                        AppFontOption.JERSEY_25 to R.string.settings_mako,
                        AppFontOption.FREDOKA to R.string.settings_christmas,
                    ),
                    selected = settings.fontOption,
                    onSelect = { onSave(settings.copy(fontOption = it)) },
                )

                SectionLabel(R.string.settings_dashboard)
                ChoiceRow(
                    options = listOf(
                        AppDashboardLayout.EXTENDED to R.string.settings_dashboard_extended,
                        AppDashboardLayout.COMPACT to R.string.settings_dashboard_compact,
                    ),
                    selected = settings.dashboardLayout,
                    onSelect = { onSave(settings.copy(dashboardLayout = it)) },
                )
            }
        }
    }
}

private fun dynamicSwatch(context: Context, dark: Boolean): List<Color>? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    return runCatching {
        val s = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        listOf(s.surface, s.primary, s.secondary, s.tertiary)
    }.getOrNull()
}

private fun presetSwatch(preset: AppThemePreset, settings: AppSettings, dynamic: List<Color>?): List<Color> =
    when (preset) {
        AppThemePreset.MATERIAL_YOU -> dynamic ?: swatchFor(AppColorTheme.BRAND)
        AppThemePreset.FITBUDDY, AppThemePreset.MAKO -> swatchFor(AppColorTheme.BRAND)
        AppThemePreset.CATPPUCCIN ->
            swatchFor(if (settings.colorTheme.name.startsWith("CATPPUCCIN")) settings.colorTheme else AppColorTheme.CATPPUCCIN_MOCHA)
        AppThemePreset.CHRISTMAS -> swatchFor(AppColorTheme.CHRISTMAS)
    }

@Composable
private fun AdvancedHeader(open: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = ExpressiveMotion.defaultSpatial(),
        label = "advancedChevron",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(appShape(10.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_theme_advanced),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.settings_theme_advanced_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier.rotate(rotation),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private enum class PreviewLook { SOFT, SHARP, FESTIVE }

@Composable
private fun PresetTile(
    preset: AppThemePreset,
    swatch: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val look = when (preset) {
        AppThemePreset.MAKO, AppThemePreset.CATPPUCCIN -> PreviewLook.SHARP
        AppThemePreset.CHRISTMAS -> PreviewLook.FESTIVE
        else -> PreviewLook.SOFT
    }
    val shape: Shape = when (look) {
        PreviewLook.SOFT -> RoundedCornerShape(16.dp)
        PreviewLook.SHARP -> RectangleShape
        PreviewLook.FESTIVE -> hollyShape(10.dp)
    }
    val lift by animateFloatAsState(
        targetValue = if (selected) 1f else 0.95f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "presetLift",
    )
    Column(
        modifier = Modifier
            .width(104.dp)
            .scale(lift)
            .pressable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .festiveSnowCap(enabled = look == PreviewLook.FESTIVE, depth = 6.dp, taper = 8.dp, live = false, shape = shape)
                .clip(shape)
                .background(swatch[0])
                .border(
                    BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) scheme.primary else scheme.outlineVariant,
                    ),
                    shape,
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) { drawPreview(look, swatch) }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .background(scheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Text(
            text = stringResource(preset.labelRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A miniature calorie ring and macro bars drawn in the theme's own idiom. */
private fun DrawScope.drawPreview(look: PreviewLook, swatch: List<Color>) {
    val d = size.height * 0.56f
    val origin = Offset(12.dp.toPx(), (size.height - d) / 2f + 2.dp.toPx())
    val ring = 6.dp.toPx()
    val primary = swatch[1]
    val ringTopLeft = origin + Offset(ring / 2f, ring / 2f)
    val ringSize = Size(d - ring, d - ring)
    when (look) {
        PreviewLook.SOFT -> {
            drawArc(primary.copy(alpha = 0.25f), 0f, 360f, false, ringTopLeft, ringSize, style = Stroke(ring))
            drawArc(primary, -90f, 250f, false, ringTopLeft, ringSize, style = Stroke(ring, cap = StrokeCap.Round))
        }
        PreviewLook.SHARP -> {
            drawRect(primary.copy(alpha = 0.25f), ringTopLeft, ringSize, style = Stroke(ring))
            val half = ring / 2f
            drawLine(primary, ringTopLeft + Offset(0f, half * 0f), ringTopLeft + Offset(ringSize.width, 0f), ring)
            drawLine(primary, ringTopLeft + Offset(ringSize.width, 0f), ringTopLeft + Offset(ringSize.width, ringSize.height * 0.6f), ring)
        }
        PreviewLook.FESTIVE -> {
            val cx = origin.x + d / 2f
            val cy = origin.y + d / 2f
            val r = d / 2f - ring / 2f
            val n = 10
            for (i in 0 until n) {
                val a = (-90.0 + i * 360.0 / n) * PI / 180.0
                val c = Offset(cx + (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat())
                val bulb = ChristmasColors.Bulbs[i % ChristmasColors.Bulbs.size]
                drawCircle(if (i < 7) bulb else bulb.copy(alpha = 0.2f), ring * 0.6f, c)
            }
        }
    }
    val bx = origin.x + d + 10.dp.toPx()
    val bh = 5.dp.toPx()
    val gap = 6.dp.toPx()
    val top = size.height / 2f - (bh * 3 + gap * 2) / 2f + 2.dp.toPx()
    val maxW = size.width - bx - 8.dp.toPx()
    listOf(1f to swatch[1], 0.7f to swatch[2], 0.45f to swatch[3]).forEachIndexed { i, (w, c) ->
        val topLeft = Offset(bx, top + i * (bh + gap))
        val barSize = Size(maxW * w, bh)
        if (look == PreviewLook.SHARP) {
            drawRect(c, topLeft, barSize)
        } else {
            drawRoundRect(c, topLeft, barSize, CornerRadius(bh / 2f))
        }
    }
}

@Composable
private fun SectionLabel(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun <T> ChoiceRow(
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val sharp = isMakoStyle()
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = {
                    if (value != selected) {
                        haptics.segment()
                        onSelect(value)
                    }
                },
                shape = if (sharp) RectangleShape else SegmentedButtonDefaults.itemShape(index, options.size),
            ) {
                Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private class PaletteOption(
    val key: String,
    @StringRes val label: Int,
    /** surface, primary, secondary, tertiary. */
    val swatch: List<Color>,
    val selected: Boolean,
    val onSelect: () -> Unit,
)

@Composable
private fun PaletteGallery(
    settings: AppSettings,
    dynamicSwatch: List<Color>?,
    onSave: (AppSettings) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val options = buildList {
        if (dynamicSwatch != null) {
            add(
                PaletteOption(
                    key = "dynamic",
                    label = R.string.settings_material_you,
                    swatch = dynamicSwatch,
                    selected = settings.dynamicColor,
                    onSelect = { onDynamicColorChange(true) },
                )
            )
        }
        AppColorTheme.entries.forEach { theme ->
            add(
                PaletteOption(
                    key = theme.name,
                    label = theme.displayNameRes(),
                    swatch = swatchFor(theme),
                    selected = !settings.dynamicColor && settings.colorTheme == theme,
                    onSelect = { onSave(settings.copy(dynamicColor = false, colorTheme = theme)) },
                )
            )
        }
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEach { option ->
            PaletteCard(
                label = stringResource(option.label),
                swatch = option.swatch,
                selected = option.selected,
                onClick = option.onSelect,
            )
        }
    }
}

private fun swatchFor(theme: AppColorTheme): List<Color> = when (theme) {
    AppColorTheme.BRAND -> listOf(Color(0xFF191C1A), GreenPrimaryDark, GreenSecondaryDark, TealTertiaryDark)
    AppColorTheme.CHRISTMAS -> ChristmasDarkColorScheme.let {
        listOf(it.background, it.primary, it.secondary, it.tertiary)
    }
    else -> Catppuccin.colorScheme(theme)!!.let { listOf(it.surface, it.primary, it.secondary, it.tertiary) }
}

@Composable
private fun PaletteCard(
    label: String,
    swatch: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val lift by animateFloatAsState(
        targetValue = if (selected) 1f else 0.94f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "paletteLift",
    )
    val shape = appShape(12.dp)
    Column(
        modifier = Modifier
            .width(92.dp)
            .scale(lift)
            .pressable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(shape)
                .background(swatch[0])
                .border(
                    BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) scheme.primary else scheme.outlineVariant,
                    ),
                    shape,
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val ring = 6.dp.toPx()
                val d = size.height * 0.62f
                val origin = Offset(10.dp.toPx(), (size.height - d) / 2f)
                drawArc(
                    color = swatch[1].copy(alpha = 0.25f),
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = origin + Offset(ring / 2f, ring / 2f),
                    size = Size(d - ring, d - ring),
                    style = Stroke(ring),
                )
                drawArc(
                    color = swatch[1],
                    startAngle = -90f, sweepAngle = 250f, useCenter = false,
                    topLeft = origin + Offset(ring / 2f, ring / 2f),
                    size = Size(d - ring, d - ring),
                    style = Stroke(ring, cap = StrokeCap.Round),
                )
                val bx = origin.x + d + 8.dp.toPx()
                val bh = 5.dp.toPx()
                val gap = 6.dp.toPx()
                val top = size.height / 2f - (bh * 3 + gap * 2) / 2f
                val maxW = size.width - bx - 8.dp.toPx()
                listOf(1f to swatch[1], 0.7f to swatch[2], 0.45f to swatch[3]).forEachIndexed { i, (w, c) ->
                    drawRect(c, Offset(bx, top + i * (bh + gap)), Size(maxW * w, bh))
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .background(scheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
