package id.branchworld.renderer.geometry

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The iOS Metal shader repeats the coat palette by hand; this keeps it the same as the one Kool builds from. */
class MetalCoatParityTest {
    @Test
    fun metalCoatsMatchTheSharedPalette() {
        val shader = File(File(System.getProperty("user.dir")).parentFile, "iosApp/iosApp/World/WorldShaders.metal")
        val source = shader.readText()
        val luma = CreatureCoat.COAT_LUMA
        val metalLuma = Regex("""float light = dot\(source, float3\(([^)]*)\)\);""").find(source)?.groupValues?.get(1)
        assertEquals(listOf(luma.r, luma.g, luma.b), metalLuma?.floats(), "Metal coat() measures brightness alike")
        val paints = Regex("""variant == (\d)\) return float3\(([^)]*)\) \* light;""").findAll(source)
            .associate { match -> match.groupValues[1].toInt() to match.groupValues[2].floats() }
        // Variants are the Coat codes in StageData.ios.kt: rabbit 1, wolf 2, fox 3, deer 4.
        for ((variant, coat) in listOf(1 to RABBIT_COAT, 2 to WOLF_COAT, 3 to FOX_COAT, 4 to DEER_COAT)) {
            val metal = checkNotNull(paints[variant]) { "Metal coat() has no paint for variant $variant" }
            assertEquals(3, metal.size)
            for ((shared, written) in listOf(coat.paint.r, coat.paint.g, coat.paint.b).zip(metal)) {
                assertTrue(abs(shared - written) < 1e-4f, "variant $variant: Metal $metal, shared ${coat.paint}")
            }
        }
    }

    private fun String.floats() = split(",").map { it.trim().toFloat() }
}
