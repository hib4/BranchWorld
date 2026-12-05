package id.branchworld.game.ui.brand

import androidx.compose.ui.graphics.Color
import id.branchworld.game.ui.theme.Wood

private val WALNUT_LEAF = Color(0xFF5E9E45)
private val WALNUT_BLOSSOM = Color(0xFFF39DB9)
private val TOY_LEAF = Color(0xFF7DC15B)
private val TOY_BLOSSOM = Color(0xFFF7A9C1)
private val TOY_SHADOW = Color(0x591A120A)

private const val WORDMARK_HEIGHT = 1100f
private const val WORDMARK_BASELINE = 920f

object BrandArt {
    val MARK = BrandArtwork(512f, 422f, FORKING_ISLE_LAYERS.map { it.placed(1f, 0f, -45f) })
    val SMALL_MARK = BrandArtwork(512f, 422f, SMALL_ISLE_LAYERS.map { it.placed(1f, 0f, -45f) })
    val MONO_MARK = BrandArtwork(512f, 422f, listOf(MONO_ISLE_LAYER.placed(1f, 0f, -45f)))
    val WORDMARK_ON_BEECH = wordmark(Wood.WALNUT, WALNUT_LEAF, WALNUT_BLOSSOM)
    val WORDMARK_ON_ISLAND = wordmark(Wood.PALE_INK, TOY_LEAF, TOY_BLOSSOM, toy = true)
    val MONO_WALNUT = wordmark(Wood.WALNUT, Wood.WALNUT, Wood.WALNUT)
    val MONO_CREAM = wordmark(Wood.PALE_INK, Wood.PALE_INK, Wood.PALE_INK)
    val HORIZONTAL = horizontal(WORDMARK_ON_BEECH)
    val HORIZONTAL_ON_ISLAND = horizontal(WORDMARK_ON_ISLAND)
    val STACKED = stacked(WORDMARK_ON_ISLAND)
}

private fun horizontal(word: BrandArtwork): BrandArtwork {
    val mark = BrandArt.MARK
    val wordHeight = 83f
    val sx = wordHeight / word.height
    val markScale = 98f / mark.width
    return BrandArtwork(
        112f + word.width * sx,
        wordHeight,
        mark.layers.map { it.placed(markScale, 0f, (wordHeight - mark.height * markScale) / 2f) } +
            word.layers.map { it.placed(sx, 112f, 0f) },
    )
}

private fun stacked(word: BrandArtwork): BrandArtwork {
    val mark = BrandArt.MARK
    val markScale = 0.34f
    val sx = 460f / word.width
    return BrandArtwork(
        480f,
        151f + word.height * sx,
        mark.layers.map { it.placed(markScale, (480f - mark.width * markScale) / 2f, 0f) } +
            word.layers.map { it.placed(sx, 10f, 151f) },
    )
}

private fun wordmark(ink: Color, leaf: Color, blossom: Color, toy: Boolean = false): BrandArtwork {
    val green = "M0 0C-52 -9 -167 -91 -129 -158C-63 -167 -12 -76 0 0Z"
    val pink = "M0 0C-12 -78 71 -188 138 -177C168 -105 65 -3 0 0Z"
    val sprigX = BRAND_WORDMARK_H + 90f
    val sprigY = WORDMARK_BASELINE - 700f

    fun layers(text: Color, left: Color, right: Color, depth: Float) = listOf(
        BrandLayer(BRAND_WORDMARK_PATH, BrandPaint.Solid(text), y = WORDMARK_BASELINE + depth),
        BrandLayer(green, BrandPaint.Solid(left), x = sprigX - 6f, y = sprigY + depth),
        BrandLayer(pink, BrandPaint.Solid(right), x = sprigX + 6f, y = sprigY + depth),
    )

    val face = layers(ink, leaf, blossom, 0f)
    val art = if (toy) {
        layers(TOY_SHADOW, TOY_SHADOW, TOY_SHADOW, 90f) +
            layers(Wood.WALNUT_SOFT, Wood.WALNUT_SOFT, Wood.WALNUT_SOFT, 56f) + face
    } else {
        face
    }
    return BrandArtwork(BRAND_WORDMARK_WIDTH, WORDMARK_HEIGHT, art)
}
