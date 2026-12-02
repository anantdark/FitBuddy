package com.anant.fitbuddy.data.settings

import androidx.annotation.StringRes
import com.anant.fitbuddy.R

/**
 * A complete look: palette, component style and font chosen together. The picker shows these;
 * Advanced exposes the individual axes. Presets are derived from [AppSettings] (not stored), so
 * a hand-mixed combination simply matches none of them.
 */
enum class AppThemePreset(
    @StringRes val labelRes: Int,
    @StringRes val hintRes: Int,
) {
    CHRISTMAS(R.string.settings_christmas, R.string.theme_preset_christmas_hint),
    MATERIAL_YOU(R.string.settings_material_you, R.string.theme_preset_material_you_hint),
    FITBUDDY(R.string.settings_fitbuddy, R.string.theme_preset_fitbuddy_hint),
    MAKO(R.string.settings_mako, R.string.theme_preset_mako_hint),
    CATPPUCCIN(R.string.settings_catppuccin, R.string.theme_preset_catppuccin_hint);

    fun apply(settings: AppSettings): AppSettings = when (this) {
        MATERIAL_YOU -> settings.copy(
            dynamicColor = true,
            colorTheme = AppColorTheme.BRAND,
            componentStyle = AppComponentStyle.MATERIAL,
            fontOption = AppFontOption.DEFAULT,
        )
        FITBUDDY -> settings.copy(
            dynamicColor = false,
            colorTheme = AppColorTheme.BRAND,
            componentStyle = AppComponentStyle.MATERIAL,
            fontOption = AppFontOption.DEFAULT,
        )
        MAKO -> settings.copy(
            dynamicColor = false,
            colorTheme = AppColorTheme.BRAND,
            componentStyle = AppComponentStyle.MAKO,
            fontOption = AppFontOption.JERSEY_25,
        )
        CATPPUCCIN -> settings.copy(
            dynamicColor = false,
            colorTheme = if (settings.colorTheme.isCatppuccin()) settings.colorTheme else AppColorTheme.CATPPUCCIN_MOCHA,
            componentStyle = AppComponentStyle.MAKO,
            fontOption = AppFontOption.JERSEY_25,
        )
        CHRISTMAS -> settings.copy(
            dynamicColor = false,
            colorTheme = AppColorTheme.CHRISTMAS,
            componentStyle = AppComponentStyle.CHRISTMAS,
            fontOption = AppFontOption.FREDOKA,
        )
    }

    fun matches(settings: AppSettings): Boolean = when (this) {
        MATERIAL_YOU -> settings.dynamicColor &&
            settings.componentStyle == AppComponentStyle.MATERIAL &&
            settings.fontOption == AppFontOption.DEFAULT
        FITBUDDY -> !settings.dynamicColor &&
            settings.colorTheme == AppColorTheme.BRAND &&
            settings.componentStyle == AppComponentStyle.MATERIAL &&
            settings.fontOption == AppFontOption.DEFAULT
        MAKO -> !settings.dynamicColor &&
            settings.colorTheme == AppColorTheme.BRAND &&
            settings.componentStyle == AppComponentStyle.MAKO &&
            settings.fontOption == AppFontOption.JERSEY_25
        CATPPUCCIN -> !settings.dynamicColor &&
            settings.colorTheme.isCatppuccin() &&
            settings.componentStyle == AppComponentStyle.MAKO &&
            settings.fontOption == AppFontOption.JERSEY_25
        CHRISTMAS -> !settings.dynamicColor &&
            settings.colorTheme == AppColorTheme.CHRISTMAS &&
            settings.componentStyle == AppComponentStyle.CHRISTMAS &&
            settings.fontOption == AppFontOption.FREDOKA
    }

    companion object {
        fun current(settings: AppSettings): AppThemePreset? = entries.firstOrNull { it.matches(settings) }
    }
}

private fun AppColorTheme.isCatppuccin(): Boolean = when (this) {
    AppColorTheme.CATPPUCCIN_LATTE,
    AppColorTheme.CATPPUCCIN_FRAPPE,
    AppColorTheme.CATPPUCCIN_MACCHIATO,
    AppColorTheme.CATPPUCCIN_MOCHA -> true
    else -> false
}
