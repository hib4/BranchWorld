package id.branchworld.renderer.geometry

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WildTuftsTest {
    @Test
    fun grazedGroundShowsFewerShorterTuftsThanFullGround() {
        assertEquals(listOf(0, 1, 1, 2, 3), (0..4).map { wildTufts(it, 7).size })
        for (tier in 1..4) {
            for (id in listOf(0, 1, 99, 4_321)) {
                val tufts = wildTufts(tier, id)
                assertTrue(
                    tufts.all {
                        abs(it.dx) < CELL_SIZE / 2 && abs(it.dz) < CELL_SIZE / 2
                    },
                    "tufts stay in their cell",
                )
                assertEquals(tier / 4f, tufts.first().height, "the first tuft is as tall as the tier")
            }
        }
        assertTrue(wildTufts(4, 1)[1].dx != wildTufts(4, 2)[1].dx, "neighbouring patches turn their spread")
    }
}
