package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIVING_CLIMATE_RULES_VERSION
import id.branchworld.simulation.core.STEADY_PATH_RULES_VERSION
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.ecology.life.octile
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.runSimulationTest
import id.branchworld.simulation.save.TimelineSaveCodec
import id.branchworld.simulation.save.WorldCode
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.timeline.Timeline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Rules v16, steady paths: animals by rivers, cover and thin grass no longer step back and forth between two cells,
 * the island stays as alive, and v15 worlds move exactly as they did (their pinned hashes live in their own tests).
 */
class SteadyPathRulesTest {
    private val terrain = IslandGenerator.generate(TerrainKey(EMBER_SEED, LARGE_WATERSHED_WORLDGEN_VERSION))
    private val island = IslandEcology(terrain)

    /**
     * How many times an animal of a wild world under [rules] fell into stepping back and forth: its last six moves, made
     * within 60 ticks, alternating between the same two cells.
     */
    private fun backAndForth(rules: Int, ticks: Int): Pair<Int, Timeline> {
        val timeline = Timeline.start(terrain, rules, start = WorldStart.Wild)
        val moves = HashMap<Long, ArrayDeque<Pair<Long, GridCell>>>()
        val caught = HashSet<Long>()
        var episodes = 0
        repeat(ticks) {
            val before = timeline.state.creatures.associate { it.id to it.cell }
            timeline.advance()
            val tick = timeline.state.tick
            for (animal in timeline.state.creatures) {
                if (before[animal.id]?.let { it != animal.cell } != true) continue
                val trail = moves.getOrPut(animal.id) { ArrayDeque() }
                trail.addLast(tick to animal.cell)
                if (trail.size > 6) trail.removeFirst()
                val cells = trail.map { it.second }
                val alternating = trail.size == 6 && cells[0] != cells[1] &&
                    cells.indices.all { cells[it] == cells[it % 2] } && tick - trail.first().first <= 60
                if (!alternating) {
                    caught.remove(animal.id)
                } else if (caught.add(animal.id)) {
                    episodes++
                }
            }
        }
        return episodes to timeline
    }

    @Test
    fun animalsNoLongerStepBackAndForthByTheRiversAndTheIslandStaysAlive() {
        val (steady, world) = backAndForth(STEADY_PATH_RULES_VERSION, 3_000)
        assertTrue(steady <= 2, "$steady animals fell into stepping back and forth under v16")
        val species = world.state.creatures.map { it.species }.toSet()
        assertEquals(
            setOf(Species.Rabbit, Species.Deer, Species.Fox),
            species,
            "every species of the wild start lives on",
        )
        // The same island under v15 shows the fault this version fixes.
        val (older, _) = backAndForth(LIVING_CLIMATE_RULES_VERSION, 3_000)
        assertTrue(older > 50, "v15 has $older back-and-forth episodes")
    }

    @Test
    fun aSteadyPathWorldReplaysSavesAndSharesExactly() = runSimulationTest {
        fun history(): Timeline {
            val timeline = Timeline.start(terrain, STEADY_PATH_RULES_VERSION, start = WorldStart.Wild)
            repeat(200) { timeline.advance() }
            val spawn = island.navigation.spawn
            val far = island.reachable.filter { octile(it, spawn) in 110..140 }
                .sortedBy { octile(it, spawn) * 100_000 + island.grid.cellId(it) }
            assertTrue(timeline.place(Species.Wolf, far[0]))
            assertTrue(timeline.place(Species.Wolf, far[3]))
            repeat(2400) { timeline.advance() }
            return timeline
        }
        val first = history()
        assertEquals(STEADY_PATH_RULES_VERSION, first.state.rulesVersion)
        assertEquals(STEADY_PATH_RULES_VERSION, first.state.life?.rules)
        assertTrue(first.state.creatures.any { it.waypoint != null }, "each animal remembers the cell it last left")
        assertEquals(first.state.canonicalHash(), history().state.canonicalHash())
        assertEquals(STEADY_PATH_HASH, first.state.canonicalHash())

        // The remembered cells travel with a save, so a reopened world moves on exactly as the original.
        val restored = TimelineSaveCodec.restore(TimelineSaveCodec.encode(first.checkpoint())).timeline
        assertEquals(first.state.canonicalHash(), restored.state.canonicalHash())
        repeat(1500) {
            first.advance()
            restored.advance()
        }
        assertEquals(first.state.canonicalHash(), restored.state.canonicalHash())

        val root = first.checkpoint().branches.first()
        val replay = EcologyEngine(terrain, root.start, root.commands + root.pending, island = island)
        while (replay.state.tick < root.head.tick) replay.advance()
        assertEquals(root.head.canonicalHash(), replay.state.canonicalHash())

        val decoded = WorldCode.decode(WorldCode.encode(first.checkpoint()))
        assertEquals(first.state.canonicalHash(), decoded.world.timeline.state.canonicalHash())
        assertEquals(STEADY_PATH_RULES_VERSION, decoded.world.timeline.state.rulesVersion)
    }

    private companion object {
        const val STEADY_PATH_HASH = "e1b5f39173de0f32"
    }
}
