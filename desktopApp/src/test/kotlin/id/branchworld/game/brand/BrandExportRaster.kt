package id.branchworld.game.brand

import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import javax.imageio.ImageIO

internal enum class IconFormat { Png, RgbPng, GrayPng, Ico, Icns }

internal class Raster(
    val drawing: String,
    val width: Int,
    val height: Int,
    val viewWidth: Float,
    val viewHeight: Float,
)

internal fun raster(artwork: id.branchworld.game.ui.brand.BrandArtwork, width: Int, height: Int = width) =
    Raster(svg(artwork), width, height, artwork.width, artwork.height)

internal fun Raster.png(format: IconFormat = IconFormat.Png): ByteArray {
    val png = Data.makeFromBytes(drawing.encodeToByteArray()).use { data ->
        SVGDOM(data).use { svg ->
            Surface.makeRasterN32Premul(width, height).use { surface ->
                surface.canvas.scale(width / viewWidth, height / viewHeight)
                svg.render(surface.canvas)
                surface.makeImageSnapshot().use { image ->
                    checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
                }
            }
        }
    }
    return when (format) {
        IconFormat.GrayPng -> png.convert(BufferedImage.TYPE_BYTE_GRAY)
        IconFormat.RgbPng -> png.convert(BufferedImage.TYPE_INT_RGB)
        else -> png
    }
}

private fun ByteArray.convert(type: Int): ByteArray {
    val pixels = ImageIO.read(inputStream())
    val copy = BufferedImage(pixels.width, pixels.height, type)
    val graphics = copy.createGraphics()
    try {
        graphics.drawImage(pixels, 0, 0, null)
    } finally {
        graphics.dispose()
    }
    return ByteArrayOutputStream().also { ImageIO.write(copy, "png", it) }.toByteArray()
}

internal fun ico(images: List<Raster>): ByteArray = outputBytes {
    val pngs = images.map { it.png() }
    writeShort(0)
    writeShortLE(1)
    writeShortLE(pngs.size)
    var offset = 6 + 16 * pngs.size
    for ((image, png) in images.zip(pngs)) {
        writeByte(image.width % 256)
        writeByte(image.height % 256)
        writeShort(0)
        writeShortLE(1)
        writeShortLE(32)
        writeIntLE(png.size)
        writeIntLE(offset)
        offset += png.size
    }
    for (png in pngs) write(png)
}

internal val ICNS_TYPES = mapOf(
    16 to "icp4",
    32 to "icp5",
    64 to "icp6",
    128 to "ic07",
    256 to "ic08",
    512 to "ic09",
    1024 to "ic10",
)

internal fun icns(images: List<Raster>): ByteArray {
    val blocks = outputBytes {
        for (image in images) {
            val png = image.png()
            writeBytes(ICNS_TYPES.getValue(image.width))
            writeInt(8 + png.size)
            write(png)
        }
    }
    return outputBytes {
        writeBytes("icns")
        writeInt(8 + blocks.size)
        write(blocks)
    }
}

private fun outputBytes(write: DataOutputStream.() -> Unit): ByteArray {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use(write)
    return bytes.toByteArray()
}

private fun DataOutputStream.writeShortLE(value: Int) =
    writeShort(java.lang.Short.reverseBytes(value.toShort()).toInt())

private fun DataOutputStream.writeIntLE(value: Int) = writeInt(Integer.reverseBytes(value))
