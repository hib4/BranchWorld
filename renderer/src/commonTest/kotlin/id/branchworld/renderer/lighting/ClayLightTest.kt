package id.branchworld.renderer.lighting

import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.renderer.geometry.WorldPalette
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.projection.ClimatePose
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The matte clay light every backend shades the world with. */
class ClayLightTest {
    private val noon = coastalLight(ClimatePose(1, true, Weather.Dry, 0.9f, 0.3f), opening = false).clay
    private val up = Point3(0f, 1f, 0f)
    private val eye = Point3(0.3f, 1f, 0.4f)

    @Test
    fun aSunlitTopReadsAsItsPaletteColour() {
        for (paint in listOf(WorldPalette.MEADOW, WorldPalette.RABBIT_COAT, WorldPalette.FOX_COAT, WorldPalette.SEA)) {
            val lit = noon.shade(paint, up, eye)
            for ((shown, painted) in listOf(lit.r to paint.r, lit.g to paint.g, lit.b to paint.b)) {
                assertTrue(abs(shown - painted) < 0.2f, "$paint shows as $lit")
            }
        }
    }

    @Test
    fun shadowSidesStaySoftAndColoured() {
        val toSun = (noon.sunDirection * -1f).norm()
        val away = Point3(-toSun.x, 0f, -toSun.z).norm()
        val lit = noon.shade(WorldPalette.FOX_COAT, toSun, eye)
        val shaded = noon.shade(WorldPalette.FOX_COAT, away, eye)
        assertTrue(shaded.r < lit.r * 0.85f, "the far side is darker")
        assertTrue(shaded.r > lit.r * 0.3f, "but never black")
        assertTrue(shaded.r > shaded.b, "and keeps its colour")
    }

    @Test
    fun nightAndRainDimTheIsland() {
        val night = coastalLight(ClimatePose(1, false, Weather.Dry, 0.05f, 0.9f), opening = false).clay
        val rain = coastalLight(ClimatePose(1, true, Weather.Rain, 0.9f, 0.3f), opening = false).clay
        fun brightness(light: ClayLight) = light.shade(Rgba(0.6f, 0.6f, 0.6f), up, eye).let { it.r + it.g + it.b }
        assertTrue(brightness(night) < brightness(noon) * 0.6f)
        assertTrue(brightness(rain) < brightness(noon))
    }

    @Test
    fun theShoulderKeepsMidTonesAndNeverPassesOne() {
        assertEquals(0.5f, shoulder(0.5f))
        assertEquals(CLAY_SHOULDER, shoulder(CLAY_SHOULDER))
        assertTrue(shoulder(1.4f) < 1f && shoulder(1.4f) > shoulder(1.0f))
    }
}
