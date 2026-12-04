package id.branchworld.game.brand

import androidx.compose.ui.graphics.Color
import id.branchworld.game.ui.brand.BRAND_SEA
import id.branchworld.game.ui.brand.BrandArt
import id.branchworld.game.ui.brand.BrandArtwork
import id.branchworld.game.ui.brand.BrandLayer
import id.branchworld.game.ui.brand.BrandPaint

private val FAVICON_BOARD = Color(0xFFE9CDA2)
private val TINTED_BOARD = Color(0xFF202020)

internal fun rect(width: Float, height: Float, paint: BrandPaint) = BrandLayer("M0 0H$width V$height H0Z", paint)

/** The icon's flat sea: the same colour as every launch surface, so the splash matches the launcher icon exactly. */
internal fun sea(width: Float, height: Float) = rect(width, height, BrandPaint.Solid(BRAND_SEA))

internal fun BrandArtwork.inCanvas(width: Float, height: Float, scale: Float): BrandArtwork = BrandArtwork(
    width,
    height,
    layers.map {
        it.placed(
            scale,
            (width - this.width * scale) / 2f,
            (height - this.height * scale) / 2f,
        )
    },
)

internal fun appIcon(size: Int, inset: Boolean = false, rounded: Boolean = false): BrandArtwork {
    val side = 1024f
    if (size < 32) {
        val mark = BrandArt.MONO_MARK.inCanvas(side, side, 1.94f)
        return mark.copy(layers = listOf(roundedSquare(side, 180f, BrandPaint.Solid(FAVICON_BOARD))) + mark.layers)
    }
    val mark = if (size < 64) BrandArt.SMALL_MARK else BrandArt.MARK
    val scaled = if (inset) {
        mark.inCanvas(side, side, 1.28f)
    } else if (size >= 64) {
        BrandArtwork(side, side, mark.layers.map { it.placed(1.76f, 62f, 169.2f) })
    } else {
        mark.inCanvas(side, side, 1.76f)
    }
    val background = if (rounded) roundedSquare(side, 225f, sea(side, side).paint) else sea(side, side)
    return scaled.copy(layers = listOf(background) + scaled.layers)
}

private fun roundedSquare(side: Float, radius: Float, paint: BrandPaint): BrandLayer {
    val far = side - radius
    val path = "M$radius 0H$far Q$side 0 $side $radius V$far Q$side $side $far $side " +
        "H$radius Q0 $side 0 $far V$radius Q0 0 $radius 0Z"
    return BrandLayer(path, paint)
}

internal fun tintedIcon(): BrandArtwork {
    val art = BrandArt.MARK.inCanvas(1024f, 1024f, 1.76f)
    return art.copy(layers = listOf(rect(1024f, 1024f, BrandPaint.Solid(TINTED_BOARD))) + art.layers)
}

internal fun sharingCard(): BrandArtwork {
    val logo = BrandArt.STACKED.inCanvas(1200f, 630f, 1.62f)
    return logo.copy(layers = listOf(sea(1200f, 630f)) + logo.layers)
}

internal fun androidMark(artwork: BrandArtwork, splash: Boolean = false): BrandArtwork =
    if (splash) artwork.inCanvas(288f, 288f, 0.35f) else artwork.inCanvas(108f, 108f, 0.143f)
