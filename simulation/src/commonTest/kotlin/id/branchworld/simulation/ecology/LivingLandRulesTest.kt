package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.LargeLifeRulesVersion
import id.branchworld.simulation.core.LargeWatershedWorldgenVersion
import id.branchworld.simulation.core.LivingLandRulesVersion
import id.branchworld.simulation.ecology.canonicalHash
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.chapters.EmberSeed
import id.branchworld.simulation.ecology.life.LifeLimits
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

/** Rules v14, the living land: food sets litters, grazed-out ground wears, and v13 worlds stay exactly as they were. */
class LivingLandRulesTest {
    private val terrain = IslandGenerator.generate(TerrainKey(EmberSeed, LargeWatershedWorldgenVersion))
    private val island = IslandEcology(terrain)

    private fun wild(rules: Int, ticks: Int): Timeline {
        val timeline = Timeline.start(terrain, rules, start = WorldStart.Wild)
        repeat(ticks) { timeline.advance() }
        return timeline
    }

    @Test
    fun aNewLivingLandWorldIsMarkedAndAnOldOneIsNot() {
        val land = Timeline.start(terrain, LivingLandRulesVersion).state
        assertEquals(LivingLandRulesVersion, land.rulesVersion)
        assertEquals(LivingLandRulesVersion, land.life?.rules)
        val large = Timeline.start(terrain, LargeLifeRulesVersion).state
        assertEquals(LargeLifeRulesVersion, large.rulesVersion)
        assertEquals(0, large.life?.rules)
        // The v13 bytes never carry the new fields.
        val bytes = TimelineSaveCodec.encode(Timeline.start(terrain, LargeLifeRulesVersion).checkpoint()).decodeToString()
        assertTrue("\"rules\":" !in bytes.substringAfter("\"life\"") && "wornUntil" !in bytes)
    }

    @Test
    fun grazedOutGroundWearsOnlyUnderTheLivingLand() {
        val older = wild(LargeLifeRulesVersion, 3600)
        assertTrue(older.state.patches.all { it.wornUntil == 0L })
        val land = wild(LivingLandRulesVersion, 3600)
        assertTrue(land.state.patches.any { it.wornUntil > 0L }, "a Wild island's grazers wear some ground thin")
        // No kind is pressed against its limit: food, not the cap, has the say.
        val limits = LifeLimits.of(terrain.grid, LivingLandRulesVersion)
        assertTrue(Species.entries.all { species -> land.state.creatures.count { it.species == species } < limits.of(species) })
    }

    @Test
    fun aLivingLandWorldReplaysSavesAndSharesExactly() = runSimulationTest {
        fun history(): Timeline {
            val timeline = Timeline.start(terrain, LivingLandRulesVersion, start = WorldStart.Wild)
            repeat(200) { timeline.advance() }
            val spawn = island.navigation.spawn
            val far = island.reachable.filter { octile(it, spawn) in 110..140 }
                .sortedBy { octile(it, spawn) * 100_000 + island.grid.cellId(it) }
            assertTrue(timeline.place(Species.Wolf, far[0]))
            assertTrue(timeline.place(Species.Wolf, far[3]))
            repeat(1400) { timeline.advance() }
            return timeline
        }
        val first = history()
        assertEquals(first.state.canonicalHash(), history().state.canonicalHash())
        assertEquals(LivingLandHash, first.state.canonicalHash())

        val bytes = TimelineSaveCodec.encode(first.checkpoint())
        val restored = TimelineSaveCodec.restore(bytes).timeline
        assertEquals(first.state.canonicalHash(), restored.state.canonicalHash())
        repeat(300) { first.advance(); restored.advance() }
        assertEquals(first.state.canonicalHash(), restored.state.canonicalHash())

        val root = first.checkpoint().branches.first()
        val replay = EcologyEngine(terrain, root.start, root.commands + root.pending, island = island)
        while (replay.state.tick < root.head.tick) replay.advance()
        assertEquals(root.head.canonicalHash(), replay.state.canonicalHash())

        val decoded = WorldCode.decode(WorldCode.encode(first.checkpoint()))
        assertEquals(first.state.canonicalHash(), decoded.world.timeline.state.canonicalHash())
        assertEquals(LivingLandRulesVersion, decoded.world.timeline.state.rulesVersion)
    }

    @Test
    fun aPackHuntsRestedAndBreedsByThePreyAround() {
        // Ten days with six wolves set down near the start: packs form, hunt, raise or skip pups, and it is exact.
        fun history(): Timeline {
            val timeline = Timeline.start(terrain, LivingLandRulesVersion, start = WorldStart.Wild)
            val spawn = island.navigation.spawn
            val near = island.reachable.filter { octile(it, spawn) in 20..50 }
                .sortedBy { octile(it, spawn) * 100_000 + island.grid.cellId(it) }
            for (i in 0 until 6) assertTrue(timeline.place(Species.Wolf, near[i * 3]))
            repeat(12_000) { timeline.advance() }
            return timeline
        }
        val first = history()
        assertTrue(first.state.chronicle!!.events.any { it.kind == WorldEventKind.PackFormed }, "a pack formed")
        assertTrue(first.state.chronicle!!.events.any { it.kind == WorldEventKind.Hunted }, "the wolves made a kill")
        // The pin, identical on every target, is the exactness check; a second run would only double the time.
        assertEquals(LivingLandPackHash, first.state.canonicalHash())
    }

    private companion object {
        const val LivingLandHash = "cbfd38cfd8a70d7a"
        const val LivingLandPackHash = "3748a93b4de44ecf"
    }
}
