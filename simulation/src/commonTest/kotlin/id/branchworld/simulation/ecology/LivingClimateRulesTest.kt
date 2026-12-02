package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIVING_CLIMATE_RULES_VERSION
import id.branchworld.simulation.core.LIVING_LAND_RULES_VERSION
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.ecology.environment.Weather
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

/** Rules v15, the gentler climate: about one shower a day, rivers about as full, and v14 worlds exactly as they were. */
class LivingClimateRulesTest {
    private val terrain = IslandGenerator.generate(TerrainKey(EMBER_SEED, LARGE_WATERSHED_WORLDGEN_VERSION))
    private val island = IslandEcology(terrain)

    /** Share of ticks raining, showers begun, and mean recharge over [days] of an empty world under [rules]. */
    private fun climate(rules: Int, days: Int): Triple<Float, Int, Float> {
        val timeline = Timeline.start(terrain, rules)
        var raining = 0
        var showers = 0
        var recharge = 0L
        val ticks = days * DAY_LENGTH.toInt()
        repeat(ticks) {
            val before = timeline.state.environment!!.weather
            timeline.advance()
            val environment = timeline.state.environment!!
            if (environment.weather == Weather.Rain) raining++
            if (environment.weather == Weather.Rain && before == Weather.Dry) showers++
            recharge += environment.recharge!!
        }
        return Triple(raining.toFloat() / ticks, showers, recharge.toFloat() / ticks)
    }

    @Test
    fun itRainsAboutOnceADayAndTheRiversStayFull() {
        val (share, showers, recharge) = climate(LIVING_CLIMATE_RULES_VERSION, 10)
        assertTrue(share in 0.10f..0.25f, "it rains ${share * 100}% of the time")
        assertTrue(showers in 6..14, "$showers showers in ten days")
        assertTrue(recharge > 96f, "mean recharge $recharge keeps the rivers running")
        // Rules v14 keep their own, wetter weather.
        val (older, olderShowers, _) = climate(LIVING_LAND_RULES_VERSION, 10)
        assertTrue(
            older > 0.4f && olderShowers > showers * 2,
            "v14 still rains ${older * 100}% in $olderShowers showers",
        )
    }

    @Test
    fun aGentleClimateWorldReplaysSavesAndSharesExactly() = runSimulationTest {
        fun history(): Timeline {
            val timeline = Timeline.start(terrain, LIVING_CLIMATE_RULES_VERSION, start = WorldStart.Wild)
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
        assertEquals(LIVING_CLIMATE_RULES_VERSION, first.state.rulesVersion)
        assertEquals(LIVING_CLIMATE_RULES_VERSION, first.state.life?.rules)
        assertEquals(first.state.canonicalHash(), history().state.canonicalHash())
        assertEquals(LIVING_CLIMATE_HASH, first.state.canonicalHash())

        val bytes = TimelineSaveCodec.encode(first.checkpoint())
        val restored = TimelineSaveCodec.restore(bytes).timeline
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
        assertEquals(LIVING_CLIMATE_RULES_VERSION, decoded.world.timeline.state.rulesVersion)
    }

    @Test
    fun aGentleClimateWorldSavedBeforeItsFirstShowerReopens() = runSimulationTest {
        val timeline = Timeline.start(terrain, LIVING_CLIMATE_RULES_VERSION, start = WorldStart.Wild)
        // The opening dry spell lasts until tick 300; a player who leaves within it must find the same world.
        for (tick in listOf(46L, 299L)) {
            while (timeline.state.tick < tick) timeline.advance()
            val restored = TimelineSaveCodec.restore(TimelineSaveCodec.encode(timeline.checkpoint())).timeline
            assertEquals(timeline.state.canonicalHash(), restored.state.canonicalHash(), "saved at tick $tick")
        }
    }

    private companion object {
        const val LIVING_CLIMATE_HASH = "7d2c2e0c73fb22b9"
    }
}
