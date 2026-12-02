package com.anant.fitbuddy.data.settings

import androidx.test.core.app.ApplicationProvider
import com.anant.fitbuddy.FitBuddyApp
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ThemeCacheTest {
    private val app get() = ApplicationProvider.getApplicationContext<FitBuddyApp>()
    private val window = SeasonalThemeWindows.christmas2026

    @Test
    fun roundTripsASnapshot() {
        val cache = ThemeCache(app)
        assertNull(cache.read())
        val snap = ThemeSnapshot(
            look = ThemeLook.of(AppThemePreset.MAKO),
            state = SeasonalThemeState(window.id),
            used = setOf(window.id),
            christmasSnowfall = false,
            reduceAnimations = true,
        )
        cache.write(snap)
        assertEquals(snap, ThemeCache(app).read())
    }

    @Test
    fun firstFrameLookMatchesWhatStorageEndsUpWith() = runBlocking {
        val repo = app.settingsRepository
        repo.save(ThemeLook.of(AppThemePreset.MAKO).applyTo(repo.settings.first()))
        val before = repo.themeSnapshot.first()
        val inWindow = LocalDate.of(2026, 12, 25)
        val after = LocalDate.of(2027, 1, 9)

        // Predicted from the not-yet-reconciled snapshot...
        val predictedSwitch = before.lookOn(inWindow)
        repo.reconcileSeasonalTheme(inWindow)
        val stored = repo.themeSnapshot.first()
        assertEquals(window.look, predictedSwitch)
        assertEquals(predictedSwitch, stored.look)
        // ...and re-applying the engine to the reconciled snapshot is a no-op (no jump).
        assertEquals(stored.look, stored.lookOn(inWindow))

        val predictedRevert = stored.lookOn(after)
        repo.reconcileSeasonalTheme(after)
        val reverted = repo.themeSnapshot.first()
        assertEquals(ThemeLook.DEFAULT, predictedRevert)
        assertEquals(predictedRevert, reverted.look)
        assertEquals(reverted.look, reverted.lookOn(after))
    }
}
