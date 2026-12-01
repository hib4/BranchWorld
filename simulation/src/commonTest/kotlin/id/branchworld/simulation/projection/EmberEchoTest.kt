package id.branchworld.simulation.projection

import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.settlement.PlanOption
import id.branchworld.simulation.runSimulationTest
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.timeline.Timeline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EmberEchoTest {
    @Test
    fun theBurnedAndSavedHistoriesShowTheirDifferentGroundTreesAndHomes() = runSimulationTest {
        val terrain = IslandGenerator.generate(TerrainKey(EMBER_SEED, WATERSHED_WORLDGEN_VERSION))
        val timeline = Timeline.start(terrain, FIRE_RULES_VERSION, Chapter.EmberSeason)
        while (timeline.state.shaping?.warningAt == null) timeline.advance()
        val forkAt = timeline.state.tick
        while (timeline.state.tick < 700) timeline.advance()
        val saved = timeline.state

        timeline.show(checkNotNull(timeline.seek(1, forkAt)).replay())
        assertTrue(timeline.fork("Keep the grove"))
        assertTrue(timeline.endorse(PlanOption.KeepGrove))
        while (timeline.state.tick < 700) timeline.advance()
        val burned = timeline.state

        val echo = livingEcho(terrain, burned, saved).sites
        assertTrue(echo.any { it.kind == EchoKind.Burned })
        assertTrue(echo.any { it.kind == EchoKind.Stand })
        assertTrue(echo.any { it.kind == EchoKind.Homes && it.here == -1 && it.other >= 2 })
        assertEquals(echo.map { it.copy(here = it.other, other = it.here) }, livingEcho(terrain, saved, burned).sites)
        assertTrue(livingEcho(terrain, burned, burned).sites.isEmpty())
    }
}
