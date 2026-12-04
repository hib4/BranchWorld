package id.branchworld.renderer.geometry

import id.branchworld.renderer.lighting.AIR_CLEAR
import id.branchworld.renderer.lighting.AIR_GRAZE_REACH
import id.branchworld.renderer.lighting.AIR_HAZE
import id.branchworld.renderer.lighting.AIR_HORIZON_BAND
import id.branchworld.renderer.lighting.AIR_MIN_FACING
import id.branchworld.renderer.lighting.AIR_MIST_HEIGHT
import id.branchworld.renderer.lighting.AIR_SHELL
import id.branchworld.renderer.lighting.AIR_THICKNESS
import id.branchworld.renderer.lighting.CLAY_RIM_POWER
import id.branchworld.renderer.lighting.CLAY_SHOULDER
import id.branchworld.renderer.lighting.CLAY_WRAP
import id.branchworld.renderer.lighting.SKY_SPAN
import id.branchworld.renderer.lighting.SUN_CORE
import id.branchworld.renderer.lighting.SUN_HALO
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The iOS Metal shaders shade with the same clay light (`ClayLight.kt`), curve the far sea the same way
 * (`HorizonBend.kt`) and veil it with the same air (`Atmosphere.kt`) as Kool: their constants must agree.
 */
class MetalClayParityTest {
    private val metal = File("../iosApp/iosApp/World/WorldShaders.metal").readText()

    private fun constant(name: String): Float {
        val match = Regex("""constant float $name = ([0-9.]+);""").find(metal)
        return assertNotNull(match, "WorldShaders.metal declares $name").groupValues[1].toFloat()
    }

    @Test
    fun clayConstantsMatchTheSharedLight() {
        assertEquals(CLAY_WRAP, constant("ClayWrap"), 1e-6f)
        assertEquals(CLAY_RIM_POWER, constant("ClayRimPower"), 1e-6f)
        assertEquals(CLAY_SHOULDER, constant("ClayShoulder"), 1e-6f)
    }

    @Test
    fun horizonAndAirConstantsMatchTheSharedOnes() {
        assertEquals(HORIZON_RADIUS, constant("HorizonRadius"), 1e-6f)
        assertEquals(HORIZON_FLAT_CORE, constant("HorizonFlatCore"), 1e-6f)
        assertEquals(AIR_CLEAR, constant("AirClear"), 1e-6f)
        assertEquals(AIR_SHELL, constant("AirShell"), 1e-6f)
        assertEquals(AIR_HORIZON_BAND, constant("AirHorizonBand"), 1e-6f)
        assertEquals(AIR_MIST_HEIGHT, constant("AirMistHeight"), 1e-6f)
        assertEquals(if (AIR_HAZE) 1f else 0f, constant("AirHaze"))
        assertEquals(AIR_GRAZE_REACH, constant("AirGrazeReach"), 1e-6f)
        assertEquals(AIR_MIN_FACING, constant("AirMinFacing"), 1e-6f)
        assertEquals(SKY_SPAN, constant("SkySpan"), 1e-6f)
        assertEquals(SUN_HALO, constant("SunHalo"), 1e-6f)
        assertEquals(SUN_CORE, constant("SunCore"), 1e-6f)
        // The packed air thickness must cover the thickest air with room to spare (StageData AIR_THICKNESS_SCALE).
        assertTrue(constant("AirThicknessScale") >= AIR_THICKNESS)
    }
}
