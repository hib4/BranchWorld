package id.branchworld.renderer.geometry

import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.projection.ForagePose
import id.branchworld.simulation.projection.GroundPoint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Grass the player sows is drawn as grass, never as the planted tree's sapling (both renderers share this rule). */
class PlantedForageTest {
    private fun patch(kind: ForageKind, tier: Int, planted: Boolean) =
        ForagePose(id = 77, kind = kind, ground = GroundPoint(5, 9, 4), biomassTier = tier, planted = planted)

    @Test
    fun sownGrassShowsAsAClumpOfTuftsNotASapling() {
        for (tier in 0..4) {
            val grass = patch(ForageKind.Meadow, tier, planted = true)
            assertFalse(grass.drawnAsSapling, "sown grass at tier $tier is not a tree")
            val tufts = forageTufts(grass)
            assertTrue(grass.showsTufts)
            assertEquals(3, tufts.size, "sown grass reads as a full clump at once (tier $tier)")
            assertTrue(tufts.all { abs(it.dx) < CELL_SIZE / 2 && abs(it.dz) < CELL_SIZE / 2 }, "tufts stay in the cell")
            assertTrue(tufts.all { it.height > 0.4f }, "fresh grass is visible above the meadow")
        }
        val seed = forageTufts(patch(ForageKind.Meadow, 0, planted = true)).first().height
        val grown = forageTufts(patch(ForageKind.Meadow, 4, planted = true)).first().height
        assertTrue(grown > seed, "sown grass stands taller as it grows")
        assertEquals(1f, grown, "grown sown grass is as tall as a full wild tuft")
    }

    @Test
    fun aPlantedTreeIsASaplingWithoutTufts() {
        val tree = patch(ForageKind.Browse, 1, planted = true)
        assertTrue(tree.drawnAsSapling)
        assertTrue(forageTufts(tree).isEmpty())
        assertFalse(tree.showsTufts)
    }

    @Test
    fun wildPatchesKeepTheirGrazingTufts() {
        for (kind in ForageKind.entries) {
            for (tier in 0..4) {
                val wild = patch(kind, tier, planted = false)
                assertFalse(wild.drawnAsSapling)
                val expected = wildTufts(tier, wild.id)
                val actual = forageTufts(wild)
                assertEquals(actual.isNotEmpty(), wild.showsTufts)
                assertEquals(
                    expected.map {
                        Triple(it.dx, it.dz, it.height)
                    },
                    actual.map { Triple(it.dx, it.dz, it.height) },
                )
            }
        }
    }
}
