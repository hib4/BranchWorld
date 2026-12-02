package id.branchworld.game.domain.tales

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SkipAheadTest {
    private val here = GridCell(0, 0)
    private val known = Tale("hunter:3:5", TaleKind.SeasonedHunter, 100, here)
    private val old = WorldEvent(4, 90, WorldEventKind.Boom, here)
    private val skip = SkipAhead.from(tick = 100, events = listOf(old), tales = listOf(known))

    @Test
    fun whatWasAlreadyKnownDoesNotStopIt() {
        assertNull(skip.check(400, listOf(old), listOf(known)))
    }

    @Test
    fun aNewTaleStopsItBeforeAnyEvent() {
        val fresh = Tale("last:Fox:9", TaleKind.LastOfKind, 300, here)
        val turn = WorldEvent(5, 280, WorldEventKind.Crash, here)
        assertEquals(SkipAhead.Stop.Told(fresh), skip.check(300, listOf(old, turn), listOf(fresh, known)))
    }

    @Test
    fun onlyTurnsStopItNotEverySmallMoment() {
        val escape = WorldEvent(5, 200, WorldEventKind.Escaped, here)
        assertNull(skip.check(200, listOf(old, escape), listOf(known)))
        val pack = WorldEvent(6, 250, WorldEventKind.PackFormed, here)
        assertEquals(SkipAhead.Stop.Turned(pack), skip.check(250, listOf(old, escape, pack), listOf(known)))
    }

    @Test
    fun smallTalesDoNotStopIt() {
        val tally = Tale("hunter:5:10", TaleKind.SeasonedHunter, 300, here)
        assertNull(skip.check(300, listOf(old), listOf(tally, known)))
    }

    @Test
    fun quietDaysEndIt() {
        assertNull(skip.check(100 + SkipAhead.QUIET_TICKS - 1, listOf(old), listOf(known)))
        assertEquals(SkipAhead.Stop.Quiet, skip.check(100 + SkipAhead.QUIET_TICKS, listOf(old), listOf(known)))
    }
}
