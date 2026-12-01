package id.branchworld.simulation.save

import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.SHAPING_RULES_VERSION
import id.branchworld.simulation.core.VILLAGE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.canonicalHash
import id.branchworld.simulation.ecology.Intervention
import id.branchworld.simulation.ecology.canonicalHash
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.legacy.canonicalHash
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.timeline.Timeline
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins the exact saved bytes of earlier rules. New rules add optional sections and fields that must never appear in
 * these files, or older saves would fail their integrity check when re-encoded.
 */
class SaveShapeTest {
    private fun bytesHash(
        seed: Long,
        rules: Int,
        chapter: Chapter? = null,
        fork: Long,
        kind: Intervention,
        region: Int?,
        until: Long,
    ): String {
        val timeline = Timeline.start(
            IslandGenerator.generate(TerrainKey(seed, WATERSHED_WORLDGEN_VERSION)),
            rules,
            chapter,
        )
        while (timeline.state.tick < fork) timeline.advance()
        timeline.fork("Shape")
        timeline.intervene(kind, region ?: timeline.recommendedRainRegion())
        while (timeline.state.tick < until) timeline.advance()
        return TimelineSaveCodec.encode(timeline.checkpoint()).canonicalHash()
    }

    @Test
    fun earlierRulesKeepTheirSavedBytes() {
        val shapes = listOf(
            bytesHash(104729, SHAPING_RULES_VERSION, fork = 240, kind = Intervention.Rain, region = null, until = 900),
            bytesHash(104729, VILLAGE_RULES_VERSION, fork = 240, kind = Intervention.Rain, region = null, until = 1500),
            bytesHash(
                271828,
                RANGE_RULES_VERSION,
                Chapter.LastCrossing,
                fork = 960,
                kind = Intervention.Protect,
                region = 8,
                until = 2400,
            ),
            bytesHash(424242, RANGE_RULES_VERSION, fork = 600, kind = Intervention.Rain, region = null, until = 2400),
        )
        println("SAVE_SHAPES $shapes")
        assertEquals(PINNED_SHAPES, shapes)
    }

    private companion object {
        val PINNED_SHAPES = listOf("f8477f42311e1731", "e9ddd173f01eb0da", "5a774ebf0a5c3cf9", "04b8564ce3a03c0a")
    }
}
