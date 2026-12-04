package id.branchworld.renderer.lighting

import id.branchworld.renderer.geometry.HorizonBend
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.projection.ClimatePose
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The air: the far sea and the sky meet in one colour at the curved horizon, and the sky follows the weather. */
class AtmosphereTest {
    private val air = coastalLight(null, opening = false).atmosphere

    @Test
    fun theFarSeaMeltsIntoTheSkyAtTheHorizon() {
        // From a hero-height eye and from the lowest camera, the sea just short of the horizon and the sky just above
        // it, a pixel either side, differ by under ten levels: a soft line, as a real horizon shows, not a seam.
        for (eye in listOf(Point3(0f, 9f, 6f), Point3(0f, 3f, 12f))) {
            val dip = HorizonBend.horizonDip(eye, 0f, -1f)
            val below = Point3(0f, -kotlin.math.sin(dip + PIXEL), -kotlin.math.cos(dip + PIXEL))
            val seaPoint = marchToSea(eye, below)
            val sea = air.aerial(Rgba(0.2f, 0.45f, 0.7f), eye, seaPoint)
            val above = Point3(0f, -kotlin.math.sin(dip - PIXEL), -kotlin.math.cos(dip - PIXEL))
            assertClose(air.sky(eye, above), sea, 0.04f)
        }
    }

    @Test
    fun nearbyLandKeepsItsOwnColours() {
        val grass = Rgba(0.45f, 0.7f, 0.3f)
        assertEquals(grass, air.aerial(grass, Point3(0f, 5f, 6f), Point3(0f, 0f, 0f)))
        // The far shore of a large island, seen from the hero camera, is still clear.
        assertEquals(grass, air.aerial(grass, Point3(0f, 9f, 6f), Point3(0f, 0f, -6f)))
    }

    @Test
    fun aClearDayLeavesTheFarIslandsVisible() {
        // From the farthest camera, an islet 30 units beyond the island, well short of the horizon, keeps most of its
        // own colour on a clear day (it took over half the haze before E-G8).
        val eye = Point3(0f, 22f, 25f)
        val islet = HorizonBend.bend(Point3(-15f, 1f, -26f))
        val haze = air.hazeAt(eye, islet)
        assertTrue(haze < 0.3f, "a far islet took $haze of the haze")
    }

    @Test
    fun aFarIsletMeetsItsSeaWithoutASeam() {
        // A far-ring islet's waterline, seen low and from the hero camera: the land a hair above the water and the sea
        // one cell seaward take the same air, so the island stands in its sea instead of floating over a pale band.
        for (eye in listOf(Point3(0f, 3f, 12f), Point3(0f, 9f, 6f))) {
            for (shore in listOf(30f, 40f, 48f)) {
                val land = HorizonBend.bend(Point3(0f, 0.01f, -shore))
                val sea = HorizonBend.bend(Point3(0f, 0f, -shore - CELL))
                val gap = abs(air.hazeAt(eye, land) - air.hazeAt(eye, sea))
                assertTrue(gap < 0.05f, "from $eye the shore $shore units out stepped $gap")
            }
        }
    }

    @Test
    fun farPeaksRiseOutOfTheMist() {
        // The mist lies on the water: an islet's hilltop keeps its colour while its shore melts with the sea.
        val eye = Point3(0f, 3f, 12f)
        val shore = seaMist(eye, HorizonBend.bend(Point3(0f, 0.01f, -34f)))
        val hill = seaMist(eye, HorizonBend.bend(Point3(0f, 1.5f, -34f)))
        assertTrue(shore - hill > 0.5f, "the shore took $shore of the mist and the hill $hill")
    }

    @Test
    fun noPaleStripeAboveTheWaterline() {
        // Land a little above the sea, even right on the horizon line, keeps its colour: the mist follows height above
        // the water, not a band on the screen (the stripe E-G8 saw).
        for (shore in listOf(26f, 30f, 34f, 38f)) {
            val mist = seaMist(Point3(0f, 3f, 12f), HorizonBend.bend(Point3(0f, 3f * AIR_MIST_HEIGHT, -shore)))
            assertTrue(mist < 0.06f, "land ${3f * AIR_MIST_HEIGHT} up, $shore units out, took $mist of the mist")
        }
    }

    @Test
    fun aShoreBeyondTheHorizonTakesItsFullMist() {
        // From the lowest camera the sea's horizon lies about 39 units ahead; an islet past it shows only its upper
        // slopes, whose feet are hidden by the curve. They take the horizon's mist, not less.
        val eye = Point3(0f, 3f, 12f)
        val mist = seaMist(eye, HorizonBend.bend(Point3(0f, 0.01f, -60f)))
        assertTrue(mist > 0.9f, "a hull-down shore took only $mist of the mist")
    }

    @Test
    fun theZenithIsDeeperThanTheHorizon() {
        val eye = Point3(0f, 4f, 10f)
        val horizon = air.sky(eye, Point3(0f, -0.05f, -1f).norm())
        val zenith = air.sky(eye, Point3(0f, 1f, 0f))
        assertTrue(zenith.r + zenith.g + zenith.b < horizon.r + horizon.g + horizon.b)
    }

    @Test
    fun rainThickensTheAir() {
        val rain = coastalLight(ClimatePose(1, true, Weather.Rain, 1f, 330f / 1200f), opening = false).atmosphere
        assertTrue(rain.thickness < air.thickness)
        assertTrue(rain.glow.a < air.glow.a)
    }

    /** Where a ray from [eye] along [dir] meets the drawn sea, found by marching and unbending each probe. */
    private fun marchToSea(eye: Point3, dir: Point3): Point3 {
        var t = 0f
        while (t < 400f) {
            val probe = eye + dir * t
            if (HorizonBend.unbend(probe).y <= 0f) return probe
            t += 0.05f
        }
        error("the ray never met the sea")
    }

    private fun assertClose(expected: Rgba, actual: Rgba, tolerance: Float) {
        val gap = maxOf(abs(expected.r - actual.r), abs(expected.g - actual.g), abs(expected.b - actual.b))
        assertTrue(gap <= tolerance, "expected $expected but was $actual")
    }
}

/** About one pixel of a 900-pixel-tall view, in radians. */
private const val PIXEL = 0.001f

/** One cell of the terrain lattice, in scene units. */
private const val CELL = 0.16f
