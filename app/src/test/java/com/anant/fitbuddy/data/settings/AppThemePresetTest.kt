package com.anant.fitbuddy.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemePresetTest {
    @Test
    fun everyPreset_matchesItselfAndNoOther() {
        AppThemePreset.entries.forEach { preset ->
            val applied = preset.apply(AppSettings())
            assertEquals(preset, AppThemePreset.current(applied))
            assertEquals(1, AppThemePreset.entries.count { it.matches(applied) })
        }
    }

    @Test
    fun handMixedCombination_matchesNoPreset() {
        val mixed = AppThemePreset.CHRISTMAS.apply(AppSettings()).copy(fontOption = AppFontOption.JERSEY_25)
        assertNull(AppThemePreset.current(mixed))
    }

    @Test
    fun catppuccin_keepsChosenFlavor() {
        val latte = AppSettings(colorTheme = AppColorTheme.CATPPUCCIN_LATTE)
        val applied = AppThemePreset.CATPPUCCIN.apply(latte)
        assertEquals(AppColorTheme.CATPPUCCIN_LATTE, applied.colorTheme)
        assertTrue(AppThemePreset.CATPPUCCIN.matches(applied))
    }

    @Test
    fun applying_leavesDashboardAndSnowfallAlone() {
        val base = AppSettings(dashboardLayout = AppDashboardLayout.COMPACT, christmasSnowfall = false)
        val applied = AppThemePreset.CHRISTMAS.apply(base)
        assertEquals(AppDashboardLayout.COMPACT, applied.dashboardLayout)
        assertEquals(false, applied.christmasSnowfall)
    }
}
