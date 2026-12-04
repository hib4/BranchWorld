package id.branchworld.game.ui.brand

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import id.branchworld.game.ui.theme.Wood

/** Vector artwork in design units. Paths and gradients share the layer's local coordinates. */
data class BrandArtwork(val width: Float, val height: Float, val layers: List<BrandLayer>)

data class BrandLayer(
    val pathData: String,
    val paint: BrandPaint,
    val evenOdd: Boolean = false,
    val scale: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
) {
    fun placed(scale: Float, x: Float, y: Float) = copy(
        scale = this.scale * scale,
        x = this.x * scale + x,
        y = this.y * scale + y,
    )
}

sealed interface BrandPaint {
    data class Solid(val colour: Color) : BrandPaint

    data class LinearGradient(val start: Offset, val end: Offset, val first: Color, val last: Color) : BrandPaint
}

internal fun gradient(first: Color, last: Color, x1: Float, y1: Float, x2: Float, y2: Float) =
    BrandPaint.LinearGradient(Offset(x1, y1), Offset(x2, y2), first, last)

/**
 * Brand Sea: the launcher icon's background and every surface the app opens on (the Android splash, the iOS launch
 * screen, the web page and its manifest, the startup logo), so the icon grows into the app on one unbroken colour.
 * A launch background can only be one flat colour, which is why the icon carries no gradient.
 */
val BRAND_SEA = Color(0xFF2E7099)
val BRAND_ACCENT = Wood.LEAF
