package com.anant.fitbuddy.data.settings

import com.anant.fitbuddy.FitBuddyApp
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SeasonalThemeRepositoryTest {
    private val window = SeasonalThemeWindows.christmas2026
    private val inWindow = LocalDate.of(2026, 12, 25)
    private val after = LocalDate.of(2027, 1, 9)

    // The Application already owns the DataStore for this file; a second one would clash.
    private fun repo() = ApplicationProvider.getApplicationContext<FitBuddyApp>().settingsRepository

    private suspend fun SettingsRepository.look() = ThemeLook.from(settings.first())

    private suspend fun SettingsRepository.useLook(look: ThemeLook) {
        save(look.applyTo(settings.first()))
    }

    @Test
    fun switchesInWindowThenRevertsToDefaultEvenAfterManualChange() = runBlocking {
        val r = repo()
        r.useLook(ThemeLook.of(AppThemePreset.MAKO))
        r.reconcileSeasonalTheme(inWindow)
        assertEquals(window.look, r.look())

        r.useLook(ThemeLook.of(AppThemePreset.FITBUDDY)) // manual change inside the window
        r.reconcileSeasonalTheme(inWindow)
        assertEquals(ThemeLook.of(AppThemePreset.FITBUDDY), r.look())

        r.reconcileSeasonalTheme(after)
        assertEquals(ThemeLook.DEFAULT, r.look())
        assertNull(r.seasonalPendingWindowId())
    }

    @Test
    fun staleSnapshotCannotUndoTheSwitch() = runBlocking {
        val r = repo()
        r.useLook(ThemeLook.of(AppThemePreset.MAKO))
        val stale = r.settings.first()
        r.reconcileSeasonalTheme(inWindow)
        r.save(stale.copy(hapticsEnabled = !stale.hapticsEnabled))
        val now = r.settings.first()
        assertEquals(window.look, ThemeLook.from(now))
        assertEquals(!stale.hapticsEnabled, now.hapticsEnabled)
    }

    @Test
    fun currentSnapshotCanStillChangeTheme() = runBlocking {
        val r = repo()
        r.reconcileSeasonalTheme(inWindow)
        r.useLook(ThemeLook.of(AppThemePreset.MAKO))
        assertEquals(ThemeLook.of(AppThemePreset.MAKO), r.look())
    }

    @Test
    fun spentWindowDoesNotRepeat() = runBlocking {
        val r = repo()
        r.reconcileSeasonalTheme(inWindow)
        r.reconcileSeasonalTheme(after)
        r.reconcileSeasonalTheme(inWindow)
        assertEquals(ThemeLook.DEFAULT, r.look())
    }

    @Test
    fun restoringBackupMadeDuringWindowRevertsOnceItEnds() = runBlocking {
        val r = repo()
        r.useLook(window.look)
        r.restoreSeasonalPending(window.id)
        r.reconcileSeasonalTheme(after)
        assertEquals(ThemeLook.DEFAULT, r.look())
    }
}
