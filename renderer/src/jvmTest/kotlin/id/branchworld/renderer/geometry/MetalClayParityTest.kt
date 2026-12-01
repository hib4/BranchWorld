package id.branchworld.renderer.geometry

import id.branchworld.renderer.lighting.CLAY_RIM_POWER
import id.branchworld.renderer.lighting.CLAY_SHOULDER
import id.branchworld.renderer.lighting.CLAY_WRAP
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The iOS Metal shaders shade with the same clay light as Kool (`ClayLight.kt`): their constants must agree. */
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
}
