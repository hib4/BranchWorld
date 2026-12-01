package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.canonicalHash
import id.branchworld.simulation.ecology.chapters.CROSSING_SEED
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.chapters.FADING_GROVE_SEED
import id.branchworld.simulation.ecology.chronicle.FireOutCause
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.fire.FIRE_STEP
import id.branchworld.simulation.ecology.fire.FireView
import id.branchworld.simulation.ecology.fire.SCRUB_AGE
import id.branchworld.simulation.ecology.fire.TILE_COUNT
import id.branchworld.simulation.ecology.fire.tileCell
import id.branchworld.simulation.ecology.fire.tileOf
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.legacy.canonicalHash
import id.branchworld.simulation.runSimulationTest
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainGrid
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.timeline.ReplayRequest
import id.branchworld.simulation.timeline.Timeline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

class FireTest {
    private fun terrain(seed: Long) = IslandGenerator.generate(TerrainKey(seed, WATERSHED_WORLDGEN_VERSION))

    @Test
    fun nearbyFiresHaveTheirOwnIdentities() {
        val west = tileOf(-12, 0)
        val east = tileOf(12, 0)
        val burning = IntArray(TILE_COUNT).apply {
            this[west] = 2
            this[east] = 5
        }
        val view = FireView(TerrainGrid.CLASSIC, burning, emptySet())
        assertEquals(2, view.nearestFire(tileCell(west), 3))
        assertEquals(5, view.nearestFire(tileCell(east), 3))
        assertNull(view.nearestFire(id.branchworld.simulation.core.GridCell(0, 0), 3))
    }

    @Test
    fun earlierRulesNeverCarryFireOrCauses() {
        val timeline = Timeline.start(terrain(EMBER_SEED), RANGE_RULES_VERSION)
        repeat(1200) { timeline.advance() }
        assertNull(timeline.state.fire)
        assertNull(timeline.state.chronicle)
        assertEquals(RANGE_RULES_VERSION, timeline.state.rulesVersion)
    }

    @Test
    fun theSameSandboxBurnsTheSameWay() {
        fun run() = Timeline.start(terrain(EMBER_SEED), FIRE_RULES_VERSION).also { t ->
            repeat(6000) { t.advance() }
        }.state
        val first = run()
        assertEquals(first.canonicalHash(), run().canonicalHash())
        assertEquals(FIRE_RULES_VERSION, first.rulesVersion)
        assertNull(Timeline.start(terrain(EMBER_SEED), FIRE_RULES_VERSION).chapter)
    }

    /** Twenty seasons of wildfire and regrowth on every gallery island, with saved-state checks along the way. */
    @Test
    fun fireAndRegrowthStayBoundedOnEveryGalleryIsland() = runSimulationTest {
        val results = mutableListOf<String>()
        for (seed in listOf(FADING_GROVE_SEED, CROSSING_SEED, EMBER_SEED)) {
            val terrain = terrain(seed)
            val island = IslandEcology(terrain)
            val engine = EcologyEngine(terrain, rulesVersion = FIRE_RULES_VERSION, island = island)
            val opening = engine.state
            val samples = LongArray(SOAK.toInt())
            val rainedOut = mutableListOf<Long>()
            for (index in 0..<SOAK.toInt()) {
                val started = TimeSource.Monotonic.markNow()
                val state = engine.advance()
                samples[index] = started.elapsedNow().inWholeNanoseconds
                val fire = checkNotNull(state.fire)
                assertTrue(fire.burning.size <= TILE_COUNT)
                if (state.chronicle!!.events.lastOrNull()?.let {
                        it.tick == state.tick &&
                            it.kind == WorldEventKind.FireOut &&
                            it.detail == FireOutCause.Rain.code
                    } == true
                ) {
                    assertEquals(Weather.Rain, state.environment!!.weather)
                    rainedOut.add(state.tick)
                }
                if (state.tick % 2_000L == 0L) EcologyEngine(terrain, state, island = island).validateSavedState()
            }
            val state = engine.state
            val fire = checkNotNull(state.fire)
            for (species in PRE_LIFE_SPECIES) {
                assertTrue(
                    state.creatures.any {
                        it.species == species
                    },
                    "$seed lost $species",
                )
            }
            assertTrue(state.settlements!!.village!!.households.any { it.active }, "$seed lost its village")
            assertTrue(fire.fires in 1..12, "$seed had ${fire.fires} fires")
            assertTrue(fire.scars.all { state.tick - it.at < SCRUB_AGE + FIRE_STEP })
            samples.sort()
            val p95 = samples[samples.size * 95 / 100] / 1_000
            val replayStart = TimeSource.Monotonic.markNow()
            val replayed = ReplayRequest(terrain, 1, SOAK, opening, emptyList()).replay().engine.state
            val replayTicksPerSecond = SOAK * 1_000_000 / replayStart.elapsedNow().inWholeMicroseconds.coerceAtLeast(1)
            assertEquals(state.canonicalHash(), replayed.canonicalHash())
            results +=
                "seed=$seed fires=${fire.fires} tiles=${fire.tilesBurned} homes=${fire.homesBurned} " +
                "rainedOut=${rainedOut.size} " +
                "species=${PRE_LIFE_SPECIES.map { s -> state.creatures.count { it.species == s } }} " +
                "households=${state.settlements.village.households.count { it.active }} " +
                "hash=${state.canonicalHash()} medianUs=${samples[samples.size / 2] / 1_000} p95Us=$p95 " +
                "maxUs=${samples.last() / 1_000} " +
                "replayTicksPerSecond=$replayTicksPerSecond"
            // A generous ceiling that still catches an accidental quadratic fire step. The measured target is in PLAN.md.
            assertTrue(p95 < 8_000, "step p95 $p95 µs")
            assertTrue(replayTicksPerSecond > 1_500, "replay $replayTicksPerSecond ticks/s")
        }
        println("FIRE_SOAK " + results.joinToString(" || "))
    }

    private companion object {
        const val SOAK = 24_000L
    }
}
