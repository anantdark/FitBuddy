package com.anant.fitbuddy.data.settings

import android.content.Context
import androidx.core.content.edit

/** Everything needed to draw the very first frame in the right theme. */
data class ThemeSnapshot(
    val look: ThemeLook,
    val state: SeasonalThemeState?,
    val used: Set<String>,
    val christmasSnowfall: Boolean,
    val reduceAnimations: Boolean,
) {
    /** The look to show today, with any seasonal switch/revert already applied. */
    fun lookOn(date: java.time.LocalDate, windows: List<ThemeWindow> = SeasonalThemeWindows.all): ThemeLook =
        SeasonalThemeEngine.reconcile(look, state, used, date, windows).look

    fun applyTo(settings: AppSettings, date: java.time.LocalDate): AppSettings =
        lookOn(date).applyTo(settings).copy(
            christmasSnowfall = christmasSnowfall,
            reduceAnimations = reduceAnimations,
        )

    companion object {
        val DEFAULT = ThemeSnapshot(ThemeLook.DEFAULT, null, emptySet(), christmasSnowfall = true, reduceAnimations = false)
    }
}

/**
 * A synchronous copy of [ThemeSnapshot] in plain SharedPreferences. DataStore only delivers its
 * first value after the first frame, so this is what the first frame is drawn from; the DataStore
 * values take over (and normally match) right after.
 */
class ThemeCache(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun read(): ThemeSnapshot? {
        val look = prefs.getString(KEY_LOOK, null)?.let(ThemeLook::decode) ?: return null
        return ThemeSnapshot(
            look = look,
            state = SeasonalThemeState.decode(prefs.getString(KEY_STATE, null)),
            used = prefs.getString(KEY_USED, "").orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
            christmasSnowfall = prefs.getBoolean(KEY_SNOWFALL, true),
            reduceAnimations = prefs.getBoolean(KEY_REDUCE, false),
        )
    }

    fun write(snapshot: ThemeSnapshot) {
        prefs.edit {
            putString(KEY_LOOK, snapshot.look.encode())
            putString(KEY_STATE, snapshot.state?.encode())
            putString(KEY_USED, snapshot.used.sorted().joinToString(","))
            putBoolean(KEY_SNOWFALL, snapshot.christmasSnowfall)
            putBoolean(KEY_REDUCE, snapshot.reduceAnimations)
        }
    }

    companion object {
        const val NAME = "theme_cache"
        private const val KEY_LOOK = "look"
        private const val KEY_STATE = "state"
        private const val KEY_USED = "used"
        private const val KEY_SNOWFALL = "snowfall"
        private const val KEY_REDUCE = "reduce"
    }
}
