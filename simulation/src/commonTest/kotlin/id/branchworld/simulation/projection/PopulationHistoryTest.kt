package id.branchworld.simulation.projection

import id.branchworld.simulation.core.LIFE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chapters.CROSSING_SEED
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.runSimulationTest
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.timeline.Timeline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Population over time is read by replaying each history with the play rules, and agrees with the live world. */
class PopulationHistoryTest {
    @Test
    fun replayedCountsMatchTheLiveWorldOnEveryHistory() = runSimulationTest {
        val terrain = IslandGenerator.generate(TerrainKey(CROSSING_SEED, WATERSHED_WORLDGEN_VERSION))
        val timeline = Timeline.start(terrain, LIFE_RULES_VERSION, start = WorldStart.Wild)
        val live = mutableMapOf<Int, MutableMap<Long, PopulationSample>>()
        fun record() {
            live.getOrPut(timeline.branchId, ::mutableMapOf)[timeline.state.tick] = timeline.state.populationSample()
        }
        record()
        repeat(450) {
            timeline.advance()
            record()
        }
        val firstBranch = timeline.branchId
        assertTrue(timeline.fork("With wolves"))
        // The fork's history shares everything before the fork.
        live.getValue(firstBranch).filterKeys { it <= timeline.state.tick }.forEach { (tick, sample) ->
            live.getOrPut(timeline.branchId, ::mutableMapOf)[tick] = sample
        }
        val island = IslandEcology(terrain)
        val ground = island.reachable.toList()
        repeat(3) { assertTrue(timeline.place(Species.Wolf, ground[(it + 1) * ground.size / 4])) }
        repeat(500) {
            timeline.advance()
            record()
        }

        for (branch in listOf(firstBranch, timeline.branchId)) {
            val stretches = timeline.populationStretches(branch)
            assertEquals(0L, stretches.first().from)
            val samples = buildList {
                for ((index, stretch) in stretches.withIndex()) {
                    val request = checkNotNull(timeline.seek(stretch.branchId, stretch.from))
                    if (index == 0) add(request.start.populationSample())
                    addAll(request.samplePopulation(stretch.through, 100))
                }
            }
            assertTrue(samples.size >= 5)
            for (sample in samples) {
                assertEquals(
                    live.getValue(branch)[sample.tick],
                    sample,
                    "branch $branch tick ${sample.tick}",
                )
            }
            // Samples land on shared ticks (multiples of the interval) plus each stretch's end.
            assertTrue(samples.all { it.tick % 100 == 0L || stretches.any { s -> s.through == it.tick } })
        }
        val withWolves = live.getValue(timeline.branchId).values.maxOf { it.wolves }
        assertEquals(3, withWolves)
    }
}
