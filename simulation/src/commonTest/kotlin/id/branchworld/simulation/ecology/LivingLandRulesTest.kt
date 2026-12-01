package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.LARGE_LIFE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIVING_LAND_RULES_VERSION
import id.branchworld.simulation.ecology.canonicalHash
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.life.HUNT_STAMINA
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
    private val terrain = IslandGenerator.generate(TerrainKey(EMBER_SEED, LARGE_WATERSHED_WORLDGEN_VERSION))
    private val island = IslandEcology(terrain)

    private fun wild(rules: Int, ticks: Int): Timeline {
        val timeline = Timeline.start(terrain, rules, start = WorldStart.Wild)
        repeat(ticks) { timeline.advance() }
        return timeline
    }

    @Test
    fun aNewLivingLandWorldIsMarkedAndAnOldOneIsNot() {
        val land = Timeline.start(terrain, LIVING_LAND_RULES_VERSION).state
        assertEquals(LIVING_LAND_RULES_VERSION, land.rulesVersion)
        assertEquals(LIVING_LAND_RULES_VERSION, land.life?.rules)
        val large = Timeline.start(terrain, LARGE_LIFE_RULES_VERSION).state
        assertEquals(LARGE_LIFE_RULES_VERSION, large.rulesVersion)
        assertEquals(0, large.life?.rules)
        // The v13 bytes never carry the new fields.
        val bytes = TimelineSaveCodec.encode(
            Timeline.start(terrain, LARGE_LIFE_RULES_VERSION).checkpoint(),
        ).decodeToString()
        assertTrue("\"rules\":" !in bytes.substringAfter("\"life\"") && "wornUntil" !in bytes)
    }

    @Test
    fun grazedOutGroundWearsOnlyUnderTheLivingLand() {
        val older = wild(LARGE_LIFE_RULES_VERSION, 3600)
        assertTrue(older.state.patches.all { it.wornUntil == 0L })
        val land = wild(LIVING_LAND_RULES_VERSION, 3600)
        assertTrue(land.state.patches.any { it.wornUntil > 0L }, "a Wild island's grazers wear some ground thin")
        // No kind is pressed against its limit: food, not the cap, has the say.
        val limits = LifeLimits.of(terrain.grid, LIVING_LAND_RULES_VERSION)
        assertTrue(
            Species.entries.all { species ->
                land.state.creatures.count { it.species == species } <
                    limits.of(species)
            },
        )
    }

    @Test
    fun aLivingLandWorldReplaysSavesAndSharesExactly() = runSimulationTest {
        fun history(): Timeline {
            val timeline = Timeline.start(terrain, LIVING_LAND_RULES_VERSION, start = WorldStart.Wild)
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
        assertEquals(LIVING_LAND_HASH, first.state.canonicalHash())

        val bytes = TimelineSaveCodec.encode(first.checkpoint())
        val restored = TimelineSaveCodec.restore(bytes).timeline
        assertEquals(first.state.canonicalHash(), restored.state.canonicalHash())
        repeat(300) {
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
        assertEquals(LIVING_LAND_RULES_VERSION, decoded.world.timeline.state.rulesVersion)
    }

    @Test
    fun aPackHuntsRestedAndBreedsByThePreyAround() {
        // Ten days with six wolves set down near the start: packs form, hunt, raise or skip pups, and it is exact.
        // Every hunt a pack sets out on starts with its leader rested (rules v14).
        var starts = 0
        fun history(): Timeline {
            val timeline = Timeline.start(terrain, LIVING_LAND_RULES_VERSION, start = WorldStart.Wild)
            val spawn = island.navigation.spawn
            val near = island.reachable.filter { octile(it, spawn) in 20..50 }
                .sortedBy { octile(it, spawn) * 100_000 + island.grid.cellId(it) }
            for (i in 0..<6) assertTrue(timeline.place(Species.Wolf, near[i * 3]))
            repeat(12_000) {
                val before = timeline.state
                timeline.advance()
                val targets = before.life!!.packs.associate { it.id to it.target }
                for (pack in timeline.state.life!!.packs) {
                    if (pack.target == 0L || pack.target == targets[pack.id]) continue
                    val members = before.creatures.filter { it.species == Species.Wolf && it.life?.packId == pack.id }
                    val leader = members.firstOrNull { it.matureAt <= before.tick + 1 } ?: members.first()
                    assertTrue(
                        leader.life!!.stamina >= HUNT_STAMINA,
                        "pack ${pack.id} set out tired at ${timeline.state.tick}",
                    )
                    starts++
                }
            }
            return timeline
        }
        val first = history()
        assertTrue(starts > 0, "packs set out on hunts")
        assertTrue(first.state.chronicle!!.events.any { it.kind == WorldEventKind.PackFormed }, "a pack formed")
        assertTrue(first.state.chronicle!!.events.any { it.kind == WorldEventKind.Hunted }, "the wolves made a kill")
        // The pin, identical on every target, is the exactness check; a second run would only double the time.
        assertEquals(LIVING_LAND_PACK_HASH, first.state.canonicalHash())
    }

    private companion object {
        const val LIVING_LAND_HASH = "cbfd38cfd8a70d7a"
        const val LIVING_LAND_PACK_HASH = "021006ac9dfae947"
    }
}
