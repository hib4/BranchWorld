package id.branchworld.renderer.geometry

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The island stays flat; only the open sea beyond it curves down to the horizon, exactly and reversibly. */
class HorizonBendTest {
    @Test
    fun theIslandAndItsShoreAreNotBent() {
        for (point in listOf(Point3(0f, 0.4f, 0f), Point3(10.2f, 0.1f, -3f), Point3(-8f, 0f, 9.5f))) {
            assertEquals(point, HorizonBend.bend(point))
            assertEquals(point, HorizonBend.unbend(point))
            assertEquals(Point3(0.6f, 0.8f, 0f), HorizonBend.bendNormal(point, Point3(0.6f, 0.8f, 0f)))
        }
    }

    @Test
    fun theRimStartsLevelWithTheCore() {
        // Just past the core's edge the sea has barely dropped: no crease where the curve begins.
        val edge = HorizonBend.bend(Point3(HORIZON_FLAT_CORE + 1f, 0f, 0f))
        assertTrue(abs(edge.y) < 0.01f && abs(edge.x - (HORIZON_FLAT_CORE + 1f)) < 0.01f, "edge $edge")
    }

    @Test
    fun theFarSeaFallsAwaySteadily() {
        var previous = 0f
        for (step in 1..10) {
            val drawn = HorizonBend.bend(Point3(HORIZON_FLAT_CORE + step * 9f, 0f, 0f))
            assertTrue(drawn.y < previous, "the sea ${step * 9} units past the core does not fall away")
            previous = drawn.y
        }
        // Gently: the far islands' ring, about 40 units out, sinks only a few units.
        val ring = HorizonBend.bend(Point3(40f, 0f, 0f))
        assertTrue(ring.y in -5f..-1f, "ring at ${ring.y}")
    }

    @Test
    fun bendingThenUnbendingReturnsThePoint() {
        for (ring in 2..12) {
            for (step in 0..<12) {
                val angle = step * PI.toFloat() / 6f
                val reach = ring * 9f
                val p = Point3(cos(angle) * reach, ring * 0.17f - 0.3f, sin(angle) * reach)
                val back = HorizonBend.unbend(HorizonBend.bend(p))
                assertTrue((back - p).length() <= 0.002f * reach, "expected $p but was $back")
            }
        }
    }

    @Test
    fun normalsTurnWithTheSeaAndStayUnitLength() {
        val p = Point3(-40f, 0f, 25f)
        val up = HorizonBend.bendNormal(p, Point3(0f, 1f, 0f))
        val ground = HorizonBend.surfaceNormal(HorizonBend.bend(p))
        assertTrue((up - ground).length() < 0.001f, "normal $up ground $ground")
        assertEquals(1f, HorizonBend.bendNormal(p, Point3(0.6f, 0.8f, 0f)).length(), 0.001f)
    }

    @Test
    fun theHorizonDipsFurtherTheHigherTheEye() {
        val low = HorizonBend.horizonDip(Point3(0f, 2f, 8f), 0f, -1f)
        val high = HorizonBend.horizonDip(Point3(0f, 25f, 8f), 0f, -1f)
        assertTrue(low > 0f && high > low && high < 0.7f, "dip $low then $high")
        // An eye on the sea itself sees a level horizon.
        assertEquals(0f, HorizonBend.horizonDip(Point3(0f, 0f, 0f), 1f, 0f), 0.001f)
    }
}
