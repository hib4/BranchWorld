package id.branchworld.game.brand

import id.branchworld.game.ui.brand.BRAND_SEA
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrandAssetsTest {
    @Test
    fun checkedInAssetsMatchTheSharedArtwork() {
        val root = File("..").canonicalFile
        val receiptFile = root.resolve(RECEIPT_PATH)
        assertTrue(receiptFile.isFile, "Brand exports are missing. Run $EXPORT_COMMAND")

        for ((path, expected) in textAssets()) {
            val actual = root.resolve(path)
            assertTrue(actual.isFile && actual.readText().replace("\r\n", "\n") == expected, stale(path))
        }
        val index = root.resolve("$WEB_ROOT/index.html")
        assertTrue(loaderFragment() in index.readText().replace("\r\n", "\n"), stale(index.path))
        checkWordmarkFont(root)

        val exporter = exporterDigest(root)
        val receipts = receiptFile.readLines().associateBy { it.substringAfterLast(' ') }
        val binaries = binaryAssets()
        assertEquals(binaries.map { it.path }.toSet(), receipts.keys, stale(RECEIPT_PATH))
        for (asset in binaries) {
            val file = root.resolve(asset.path)
            assertTrue(file.isFile, stale(asset.path))
            val bytes = file.readBytes()
            assertEquals(receipts.getValue(asset.path), asset.receipt(bytes, exporter), stale(asset.path))
            asset.checkDimensions(bytes)
        }
    }

    /** The splash and launch backgrounds are the launcher icon's own sea, so the icon opens into one colour. */
    @Test
    fun launchSurfacesShareTheIconSea() {
        val root = File("..").canonicalFile
        val sea = BRAND_SEA.hex()
        val iconBackground = textAssets().getValue("$ANDROID_RES/drawable/ic_launcher_background.xml")
        assertTrue("""android:fillColor="#FF${sea.drop(1)}"""" in iconBackground, "The launcher icon is not on $sea")
        assertTrue(""""background_color": "$sea"""" in textAssets().getValue("$WEB_ROOT/manifest.webmanifest"))

        val theme = root.resolve("$ANDROID_RES/values/themes.xml").readText()
        assertTrue(
            """<item name="windowSplashScreenBackground">@color/brand_sea</item>""" in theme,
            "The Android splash must use @color/brand_sea, the launcher icon's background.",
        )
        assertTrue("windowSplashScreenIconBackgroundColor" !in theme, "A second colour would ring the splash icon.")

        val html = root.resolve("$WEB_ROOT/index.html").readText()
        val colours = Regex("""(?:theme-color" content=|background: )"?(#[0-9A-Fa-f]{6})""").findAll(html)
            .map { it.groupValues[1].uppercase() }.toList()
        assertTrue(colours.isNotEmpty() && colours.all { it == sea }, "index.html launch colours $colours must be $sea")
    }

    private fun checkWordmarkFont(root: File) {
        val outline = root.resolve(OUTLINE_PATH).readText()
        val hash = root.resolve(FONT_PATH).readBytes().sha256()
        assertTrue(hash in outline, "The bundled Fredoka changed. Run $EXPORT_COMMAND --args=--wordmark.")
    }

    private fun BinaryAsset.checkDimensions(bytes: ByteArray) {
        val images = when (format) {
            IconFormat.Ico -> icoImages(bytes, path)
            IconFormat.Icns -> icnsImages(bytes, path)
            else -> listOf(bytes)
        }
        assertEquals(rasters.size, images.size, path)
        for ((image, expected) in images.zip(rasters)) {
            val pixels = checkNotNull(ImageIO.read(image.inputStream())) { "Unreadable PNG in $path" }
            assertEquals(expected.width to expected.height, pixels.width to pixels.height, path)
            when (format) {
                IconFormat.RgbPng -> assertTrue(!pixels.colorModel.hasAlpha(), path)
                IconFormat.GrayPng -> assertEquals(1, pixels.colorModel.numColorComponents, path)
                else -> Unit
            }
        }
    }
}

private fun icoImages(bytes: ByteArray, path: String): List<ByteArray> {
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    assertEquals(0, buffer.short.toInt(), path)
    assertEquals(1, buffer.short.toInt(), path)
    val count = buffer.short.toInt()
    return List(count) {
        val width = (buffer.get().toInt() and 255).let { if (it == 0) 256 else it }
        val height = (buffer.get().toInt() and 255).let { if (it == 0) 256 else it }
        assertEquals(width, height, path)
        buffer.position(buffer.position() + 6)
        val length = buffer.int
        val offset = buffer.int
        bytes.copyOfRange(offset, offset + length).also {
            val png = ByteBuffer.wrap(it)
            assertEquals(width, png.getInt(16), path)
            assertEquals(height, png.getInt(20), path)
        }
    }
}

private fun icnsImages(bytes: ByteArray, path: String): List<ByteArray> {
    val buffer = ByteBuffer.wrap(bytes)
    assertEquals("icns", readFourCc(buffer), path)
    assertEquals(bytes.size, buffer.int, path)
    val sizes = ICNS_TYPES.entries.associate { it.value to it.key }
    return buildList {
        while (buffer.hasRemaining()) {
            val size = sizes.getValue(readFourCc(buffer))
            val length = buffer.int
            val png = ByteArray(length - 8)
            buffer.get(png)
            assertEquals(size, ByteBuffer.wrap(png).getInt(16), path)
            add(png)
        }
    }
}

private fun readFourCc(buffer: ByteBuffer) = ByteArray(4).also { buffer.get(it) }.decodeToString()

private fun stale(path: String) = "Stale brand asset $path. Run $EXPORT_COMMAND"
