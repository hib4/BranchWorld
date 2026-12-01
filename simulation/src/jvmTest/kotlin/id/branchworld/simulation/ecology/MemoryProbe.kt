package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.VILLAGE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.CROSSING_SEED
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.chapters.FADING_GROVE_SEED
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.timeline.Timeline
import java.io.File
import kotlin.test.Test

/** Retained heap of one island's live history, for the Android memory investigation. Runs only on request. */
class MemoryProbe {
    private fun used(): Long {
        repeat(4) {
            System.gc()
            Thread.sleep(60)
        }
        return Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
    }

    @Test
    fun probe() {
        val root = File(System.getProperty("user.dir")).parentFile
        if (!File(root, "build/verification/living-worlds-09/memory.txt").exists()) return
        for ((name, seed, rules, chapter) in listOf(
            Quad("grove", FADING_GROVE_SEED, VILLAGE_RULES_VERSION, null),
            Quad("crossing", CROSSING_SEED, RANGE_RULES_VERSION, Chapter.LastCrossing),
            Quad("ember", EMBER_SEED, FIRE_RULES_VERSION, Chapter.EmberSeason),
        )) {
            val before = used()
            val terrain = IslandGenerator.generate(TerrainKey(seed, WATERSHED_WORLDGEN_VERSION))
            val afterTerrain = used()
            val timeline = Timeline.start(terrain, rules, chapter)
            while (timeline.state.tick < 1200) timeline.advance()
            val after = used()
            println(
                "MEMORY $name terrainKB=${(afterTerrain - before) / 1024} timelineKB=${(after - afterTerrain) / 1024} total=${(after - before) / 1024}",
            )
            check(timeline.state.tick == 1200L)
        }
    }

    private data class Quad(val name: String, val seed: Long, val rules: Int, val chapter: Chapter?)
}
