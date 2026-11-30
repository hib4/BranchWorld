package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LargeLifeRulesVersion
import id.branchworld.simulation.core.LargeWatershedWorldgenVersion
import id.branchworld.simulation.core.LifeRulesVersion
import id.branchworld.simulation.ecology.chapters.EmberSeed
import id.branchworld.simulation.ecology.chapters.IslandSeeds
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.ecology.life.octile
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.runSimulationTest
import id.branchworld.simulation.save.TimelineSaveCodec
import id.branchworld.simulation.save.WorldCode
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainGrid
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.timeline.Timeline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Rules v13: the living sandbox on a world generator 3 island, twice as wide and long. */
class LargeLifeRulesTest {
    private fun terrain(seed: Long) = IslandGenerator.generate(TerrainKey(seed, LargeWatershedWorldgenVersion))

    @Test
    fun aLargeIslandIsALivingWorldWithRoomForMoreLife() {
        for (seed in IslandSeeds) {
            val terrain = terrain(seed)
            val wild = Timeline.start(terrain, LargeLifeRulesVersion, start = WorldStart.Wild)
            assertEquals(LargeLifeRulesVersion, wild.state.rulesVersion)
            val count = wild.state.creatures.groupingBy { it.species }.eachCount()
            assertEquals(mapOf(Species.Rabbit to 14, Species.Deer to 7, Species.Fox to 3), count, "seed=$seed")
            // Three times the wild forage of the classic island.
            val classic = Timeline.start(IslandGenerator.generate(TerrainKey(seed, 2)), LifeRulesVersion)
            assertEquals(classic.state.patches.size * 3, wild.state.patches.size, "seed=$seed")
        }
        // Rules v13 runs only on world generator 3 islands, and v12 only on the classic ones.
        assertFailsWith<IllegalArgumentException> { Timeline.start(terrain(EmberSeed), LifeRulesVersion) }
        assertFailsWith<IllegalArgumentException> {
            Timeline.start(IslandGenerator.generate(TerrainKey(EmberSeed, 2)), LargeLifeRulesVersion)
        }
    }

    @Test
    fun animalsCanBeSetDownAcrossTheWholeIsland() {
        val terrain = terrain(EmberSeed)
        val island = IslandEcology(terrain)
        val engine = EcologyEngine(terrain, rulesVersion = LargeLifeRulesVersion, island = island)
        val grid = terrain.grid
        // Cells beyond the classic island's square are real land now.
        val outer = island.reachable.filter { !TerrainGrid.Classic.contains(it) }
        assertTrue(outer.size > island.reachable.size / 2)
        val corners = listOf(
            outer.minBy { it.x + it.z }, outer.maxBy { it.x + it.z }, outer.minBy { it.x - it.z }, outer.maxBy { it.x - it.z },
        )
        for (cell in corners) assertTrue(engine.place(Species.Rabbit, cell), "$cell")
        repeat(30) { engine.advance() }
        assertEquals(4, engine.state.creatures.size)
        assertTrue(engine.state.creatures.all { grid.contains(it.cell) })
        // A wolf, a deer and a fox placed far apart all live on the same grid.
        assertTrue(engine.place(Species.Wolf, corners[0]))
        assertTrue(engine.place(Species.Deer, island.forest.maxBy { it.x }))
    }

    /** The same placements on the same large island always give the same world, through saves, replays and codes. */
    @Test
    fun aLargeLivingWorldReplaysSavesAndSharesExactly() = runSimulationTest {
        val terrain = terrain(EmberSeed)
        val island = IslandEcology(terrain)
        fun history(): Timeline {
            val timeline = Timeline.start(terrain, LargeLifeRulesVersion)
            val spawn = island.navigation.spawn
            val meadow = island.roamCells(Species.Rabbit).sortedBy { octile(it, spawn) }
            meadow.filterIndexed { index, _ -> index % 5 == 0 }.take(6).forEach { assertTrue(timeline.place(Species.Rabbit, it)) }
            repeat(200) { timeline.advance() }
            val far = island.reachable.filter { octile(it, spawn) in 110..140 }
                .sortedBy { octile(it, spawn) * 100_000 + island.grid.cellId(it) }
            assertTrue(timeline.place(Species.Wolf, far[0]))
            assertTrue(timeline.place(Species.Wolf, far[3]))
            // Out past the classic island's edge.
            assertTrue(timeline.place(Species.Rabbit, island.reachable.first { it.x > 40 || it.z > 40 }))
            repeat(1000) { timeline.advance() }
            return timeline
        }
        val first = history()
        val second = history()
        assertEquals(first.state.canonicalHash(), second.state.canonicalHash())
        assertEquals(LargeLivingHash, first.state.canonicalHash())

        val bytes = TimelineSaveCodec.encode(first.checkpoint())
        val restored = TimelineSaveCodec.restore(bytes).timeline
        assertEquals(first.state.canonicalHash(), restored.state.canonicalHash())
        repeat(300) { first.advance(); restored.advance() }
        assertEquals(first.state.canonicalHash(), restored.state.canonicalHash())

        val root = first.checkpoint().branches.first()
        val replay = EcologyEngine(terrain, root.start, root.commands + root.pending, island = island)
        while (replay.state.tick < root.head.tick) replay.advance()
        assertEquals(root.head.canonicalHash(), replay.state.canonicalHash())

        val code = WorldCode.encode(first.checkpoint())
        val decoded = WorldCode.decode(code)
        assertEquals(first.state.canonicalHash(), decoded.world.timeline.state.canonicalHash())
        assertEquals(LargeLifeRulesVersion, decoded.world.timeline.state.rulesVersion)
    }

    @Test
    fun largeIslandDigestsArePinned() {
        val digests = IslandSeeds.map { "0x" + terrain(it).digest.toString(16) }
        assertEquals(LargeDigests, digests)
        // Cells are addressed from the large grid's own corner.
        val grid = terrain(EmberSeed).grid
        assertEquals(GridCell(-64, -64), grid.cell(0))
        assertEquals(GridCell(63, 63), grid.cell(grid.area - 1))
    }

    private companion object {
        const val LargeLivingHash = "40db5dd8f7f462e6"
        val LargeDigests = listOf("0xc032073a15137fca", "0xa9554eff9fc9d111", "0x32b03a7e0d8a07c0")
    }
}
