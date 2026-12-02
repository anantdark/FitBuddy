package com.anant.fitbuddy.data.settings

import java.time.LocalDate

/** The four settings that make up how the app looks. */
data class ThemeLook(
    val dynamicColor: Boolean,
    val colorTheme: AppColorTheme,
    val componentStyle: AppComponentStyle,
    val fontOption: AppFontOption,
) {
    fun applyTo(settings: AppSettings): AppSettings = settings.copy(
        dynamicColor = dynamicColor,
        colorTheme = colorTheme,
        componentStyle = componentStyle,
        fontOption = fontOption,
    )

    internal fun encode(): String = listOf(dynamicColor, colorTheme.name, componentStyle.name, fontOption.name)
        .joinToString(",")

    companion object {
        val DEFAULT = of(AppThemePreset.MATERIAL_YOU)

        fun of(preset: AppThemePreset): ThemeLook = from(preset.apply(AppSettings()))

        fun from(settings: AppSettings) = ThemeLook(
            settings.dynamicColor,
            settings.colorTheme,
            settings.componentStyle,
            settings.fontOption,
        )

        internal fun decode(raw: String): ThemeLook? {
            val p = raw.split(',')
            if (p.size != 4) return null
            return runCatching {
                ThemeLook(
                    dynamicColor = p[0].toBooleanStrict(),
                    colorTheme = AppColorTheme.valueOf(p[1]),
                    componentStyle = AppComponentStyle.valueOf(p[2]),
                    fontOption = AppFontOption.valueOf(p[3]),
                )
            }.getOrNull()
        }
    }
}

/**
 * A one-off stretch of the calendar, [start] to [end] inclusive, during which every install is
 * switched to [look] and afterwards moved to [after], whatever theme it had been left on.
 * Windows are single-use: schedule next year's by adding a new entry with new dates (or just pick
 * the theme by hand). Add one to [SeasonalThemeWindows.all].
 */
data class ThemeWindow(
    val id: String,
    val start: LocalDate,
    val end: LocalDate,
    val look: ThemeLook,
    val after: ThemeLook = ThemeLook.DEFAULT,
) {
    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)
}

object SeasonalThemeWindows {
    val christmas2026 = ThemeWindow(
        id = "christmas-2026",
        start = LocalDate.of(2026, 12, 24),
        end = LocalDate.of(2026, 12, 26),
        look = ThemeLook.of(AppThemePreset.CHRISTMAS),
    )

    val all: List<ThemeWindow> = listOf(christmas2026)
}

/** Marks that a window has been applied and still has to be undone. */
data class SeasonalThemeState(val windowId: String) {
    fun encode(): String = windowId

    companion object {
        fun decode(raw: String?): SeasonalThemeState? =
            raw?.substringBefore('|')?.takeIf { it.isNotBlank() }?.let(::SeasonalThemeState)
    }
}

data class SeasonalThemeResult(
    val look: ThemeLook,
    val state: SeasonalThemeState?,
    /** Ids of windows that have already been applied; they never run again. */
    val used: Set<String>,
)

/**
 * Switches every install to a [ThemeWindow]'s look when it opens, and moves it to the window's
 * [ThemeWindow.after] look the next time the app runs once it has closed, however long after.
 *
 * - The same rules apply to every install, and the revert ignores any manual theme change.
 * - Inside the window, a theme the user picks by hand is left alone; it is not re-forced.
 * - A window is applied at most once, ever. One that closed before the app ran inside it is
 *   never applied (and so has nothing to revert).
 */
object SeasonalThemeEngine {
    fun reconcile(
        look: ThemeLook,
        state: SeasonalThemeState?,
        used: Set<String>,
        date: LocalDate,
        windows: List<ThemeWindow> = SeasonalThemeWindows.all,
    ): SeasonalThemeResult {
        var current = look
        var pending = state
        var spent = used
        val active = windows.firstOrNull { date in it }

        if (pending != null && pending.windowId != active?.id) {
            current = windows.firstOrNull { it.id == pending!!.windowId }?.after ?: ThemeLook.DEFAULT
            pending = null
        }
        if (active != null && pending == null && active.id !in spent) {
            pending = SeasonalThemeState(active.id)
            current = active.look
            spent = spent + active.id
        }
        return SeasonalThemeResult(current, pending, spent)
    }
}
