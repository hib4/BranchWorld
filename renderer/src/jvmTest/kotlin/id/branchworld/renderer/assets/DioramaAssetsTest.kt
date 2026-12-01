package id.branchworld.renderer.assets

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DioramaAssetsTest {
    /**
     * The legacy village models still ship in `diorama/` (living worlds draw everything from shared code); each must
     * load with every file it refers to.
     */
    @Test
    fun modelFilesAndRelativeResourcesAreBundled() {
        val files = java.io.File("src/commonMain/resources/diorama").listFiles { f ->
            f.extension == "glb" || f.extension == "gltf"
        }!!.sortedBy { it.name }
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val path = "diorama/${file.name}"
            val bytes = resource(path)
            val metadata = if (file.extension == "gltf") bytes.decodeToString() else binaryMetadata(bytes, path)
            for (reference in uri.findAll(metadata)) {
                val referenced = "diorama/${reference.groupValues[1]}"
                assertTrue(resource(referenced).isNotEmpty(), referenced)
            }
        }
    }

    private fun binaryMetadata(bytes: ByteArray, path: String): String {
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x46546C67, header.int, path)
        assertEquals(2, header.int, path)
        assertEquals(bytes.size, header.int, path)
        val jsonSize = header.int
        assertEquals(0x4E4F534A, header.int, path)
        return bytes.decodeToString(startIndex = header.position(), endIndex = header.position() + jsonSize)
    }

    private fun resource(path: String): ByteArray =
        assertNotNull(javaClass.classLoader.getResourceAsStream(path), path).use { it.readBytes() }

    private companion object {
        val uri = Regex(""""uri"\s*:\s*"([^"]+)"""")
    }
}
