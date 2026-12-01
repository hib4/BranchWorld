package id.branchworld.game.domain.journal

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FieldJournalTest {
    private fun event(id: Int, tick: Long, kind: WorldEventKind, detail: Int = 0) =
        WorldEvent(id, tick, kind, GridCell(0, 0), detail = detail)

    @Test
    fun onlyWhatTheWorldDidIsWritten() {
        val events = listOf(
            event(1, 10, WorldEventKind.KeeperAct),
            event(2, 40, WorldEventKind.Hunted, Species.Rabbit.canonicalId),
            event(3, 90, WorldEventKind.FirstLitter, Species.Fox.canonicalId),
            event(4, 95, WorldEventKind.Starved, Species.Rabbit.canonicalId),
        )
        val found = FieldJournal.discoveries(events, largestPack = 2, tick = 100)
        assertEquals(listOf(Discovery.RabbitCaught to 40L, Discovery.FoxLitter to 90L), found)
        assertEquals(
            listOf(Discovery.PackOfSix to 300L),
            FieldJournal.discoveries(emptyList(), largestPack = 6, tick = 300),
        )
    }

    @Test
    fun eachDiscoveryIsKeptOnceAtItsFirstMoment() {
        val first = FieldJournal.record(
            emptyList(),
            listOf(Discovery.RabbitCaught to 40L, Discovery.RabbitCaught to 70L),
            "w1",
            1,
        )
        assertEquals(listOf(JournalEntry("caught-rabbit", "w1", 1, 40)), first)
        assertSame(
            first,
            FieldJournal.record(first, listOf(Discovery.RabbitCaught to 500L), "w2", 3),
            "already known: unchanged",
        )
        val more = FieldJournal.record(first, listOf(Discovery.Fire to 600L), "w2", 3)
        assertEquals(JournalEntry("fire", "w2", 3, 600), more.last())
        assertTrue(Discovery.entries.all { Discovery.of(it.id) == it })
    }
}
