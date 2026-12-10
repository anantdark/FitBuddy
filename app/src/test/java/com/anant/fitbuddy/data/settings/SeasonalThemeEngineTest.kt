package com.anant.fitbuddy.data.settings

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonalThemeEngineTest {
    private val window = SeasonalThemeWindows.christmas2026
    private val christmas = window.look
    private val default = ThemeLook.DEFAULT
    private val mako = ThemeLook.of(AppThemePreset.MAKO)

    private fun day(m: Int, d: Int, y: Int = 2026) = LocalDate.of(y, m, d)

    private fun run(
        look: ThemeLook,
        state: SeasonalThemeState? = null,
        used: Set<String> = emptySet(),
        date: LocalDate,
    ) = SeasonalThemeEngine.reconcile(look, state, used, date, listOf(window))

    @Test
    fun windowOpening_switchesEveryoneRegardlessOfCurrentLook() {
        listOf(default, mako).forEach { before ->
            val r = run(before, date = day(12, 24))
            assertEquals(christmas, r.look)
            assertEquals(setOf(window.id), r.used)
        }
    }

    @Test
    fun outsideWindow_changesNothing() {
        assertEquals(mako, run(mako, date = day(12, 23)).look)
        assertEquals(mako, run(mako, date = day(12, 27)).look)
    }

    @Test
    fun insideWindow_nothingChangesAgain() {
        val first = run(mako, date = day(12, 24))
        assertEquals(first, run(first.look, first.state, first.used, day(12, 26)))
    }

    @Test
    fun afterWindow_everyoneGoesToDefaultAtAnyLaterTime() {
        val first = run(mako, date = day(12, 25))
        assertEquals(default, run(first.look, first.state, first.used, day(12, 27)).look)
        val weeksLater = run(first.look, first.state, first.used, day(2, 3, 2027))
        assertEquals(default, weeksLater.look)
        assertNull(weeksLater.state)
    }

    @Test
    fun manualChangeInsideWindow_isLeftAloneUntilTheEnd_thenDefault() {
        val first = run(mako, date = day(12, 24))
        val chosen = ThemeLook.of(AppThemePreset.FITBUDDY)
        val during = run(chosen, first.state, first.used, day(12, 25))
        assertEquals(chosen, during.look)
        val after = run(chosen, during.state, during.used, day(12, 30))
        assertEquals(default, after.look)
        assertNull(after.state)
    }

    @Test
    fun spentWindow_neverRunsAgain() {
        val first = run(mako, date = day(12, 25))
        val reverted = run(first.look, first.state, first.used, day(12, 28))
        val sameDatesAgain = run(reverted.look, reverted.state, reverted.used, day(12, 25))
        assertEquals(default, sameDatesAgain.look)
        assertNull(sameDatesAgain.state)
    }

    @Test
    fun removedWindow_stillRevertsToDefault() {
        val first = run(mako, date = day(12, 25))
        val r = SeasonalThemeEngine.reconcile(first.look, first.state, first.used, day(12, 28), emptyList())
        assertEquals(default, r.look)
    }

    @Test
    fun nextYear_isNotScheduled() {
        assertEquals(mako, run(mako, date = day(12, 25, 2027)).look)
    }

    @Test
    fun missedWindow_isNeverApplied() {
        val r = run(mako, date = day(1, 5, 2027))
        assertEquals(mako, r.look)
        assertTrue(r.used.isEmpty())
    }

    @Test
    fun stateRoundTrips() {
        val state = run(mako, date = day(12, 24)).state
        assertEquals(state, SeasonalThemeState.decode(state!!.encode()))
        assertEquals(SeasonalThemeState("christmas-2026"), SeasonalThemeState.decode("christmas-2026|a|b"))
        assertNull(SeasonalThemeState.decode(""))
        assertNull(SeasonalThemeState.decode(null))
    }
}
