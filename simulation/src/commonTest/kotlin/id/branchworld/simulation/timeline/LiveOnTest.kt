package id.branchworld.simulation.timeline

import id.branchworld.simulation.core.LIFE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.canonicalHash
import id.branchworld.simulation.ecology.chapters.CROSSING_SEED
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.runSimulationTest
import id.branchworld.simulation.save.TimelineSaveCodec
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A history left behind at a fork can live on by itself, exactly as if it had been played on. */
class LiveOnTest {
    private val terrain = IslandGenerator.generate(TerrainKey(CROSSING_SEED, WATERSHED_WORLDGEN_VERSION))

    private fun wildWorld() = Timeline.start(terrain, LIFE_RULES_VERSION, start = WorldStart.Wild)

    @Test
    fun aHistoryLivesOnExactlyAsPlayingItOnWould() = runSimulationTest {
        // The reference: the first history simply played on to tick 900.
        val reference = wildWorld()
        repeat(900) { reference.advance() }

        val timeline = wildWorld()
        repeat(400) { timeline.advance() }
        assertTrue(timeline.fork("With wolves"))
        val ground = IslandEcology(terrain).reachable.toList()
        repeat(2) { assertTrue(timeline.place(Species.Wolf, ground[(it + 1) * ground.size / 3])) }
        repeat(500) { timeline.advance() }

        assertNull(timeline.liveOn(1, 400), "a history is never asked to live on to where it already is")
        val request = assertNotNull(timeline.liveOn(1, timeline.state.tick))
        val lived = request.run()
        assertTrue(timeline.adopt(lived))
        assertFalse(timeline.adopt(lived), "the same days are never taken in twice")

        val first = timeline.summaries().first { it.id == 1 }
        assertEquals(900L, first.head)
        val replayed = assertNotNull(timeline.seek(1, 900)).replay().engine.state
        assertEquals(reference.state.canonicalHash(), replayed.canonicalHash())
        // A replay from inside the lived days uses the snapshots taken on the way.
        assertEquals(
            assertNotNull(reference.seek(1, 700)).replay().engine.state.canonicalHash(),
            assertNotNull(timeline.seek(1, 700)).replay().engine.state.canonicalHash(),
        )
        // The history in play is untouched.
        assertEquals(2, timeline.branchId)

        val restored = TimelineSaveCodec.restore(TimelineSaveCodec.encode(timeline.checkpoint())).timeline
        assertEquals(
            reference.state.canonicalHash(),
            assertNotNull(restored.seek(1, 900)).replay().engine.state.canonicalHash(),
        )
    }
}
