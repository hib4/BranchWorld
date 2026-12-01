package id.branchworld.game.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.branchworld.game.ui.theme.Wood
import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.terrain.TerrainMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * A painted map of an island, drawn from its real generated terrain and inlaid in a beech frame: water, beaches,
 * meadows, forests, uplands and wetlands, shaded by height. Painted once off the main thread and cached for the session.
 */
@Composable
internal fun IslandMiniMap(key: TerrainKey, modifier: Modifier = Modifier, muted: Boolean = false) {
    val painted by produceState(miniMaps[key], key) {
        value =
            miniMaps[key]
                ?: withContext(Dispatchers.Default) { paint(IslandGenerator.generate(key)) }.also { miniMaps[key] = it }
    }
    Canvas(modifier) {
        val inset = 5.dp.toPx()
        drawRoundRect(Wood.BEECH_EDGE, cornerRadius = CornerRadius(12.dp.toPx()))
        drawRoundRect(
            Color(0xFF2F6E78),
            Offset(inset, inset),
            Size(size.width - inset * 2, size.height - inset * 2),
            CornerRadius(8.dp.toPx()),
        )
        val map = painted ?: return@Canvas
        val side = minOf(size.width - inset * 2, size.height - inset * 2)
        val left = (size.width - side) / 2
        val top = (size.height - side) / 2
        drawImage(
            if (muted) map.muted else map.bright,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(side.roundToInt(), side.roundToInt()),
            filterQuality = FilterQuality.Low,
        )
    }
}

/** The island painted once, one pixel per cell, in its own colours and muted toward the frame. */
private class PaintedIsland(val bright: ImageBitmap, val muted: ImageBitmap)

private fun paint(map: TerrainMap): PaintedIsland {
    val grid = map.grid
    val bright = ImageBitmap(grid.size, grid.size)
    val muted = ImageBitmap(grid.size, grid.size)
    val brightCanvas = androidx.compose.ui.graphics.Canvas(bright)
    val mutedCanvas = androidx.compose.ui.graphics.Canvas(muted)
    val paint = Paint()
    for (z in grid.min..grid.max) {
        for (x in grid.min..grid.max) {
            val tile = map.cellAt(x, z) ?: continue
            val water = map.watershed?.waterAt(x, z)
            val base = when {
                water != null -> Color(0xFF4C9AA0)

                !tile.land -> continue

                else -> when (tile.biome) {
                    Biome.Water -> continue
                    Biome.Beach -> Color(0xFFE6D3A0)
                    Biome.Meadow -> Color(0xFF9DC06C)
                    Biome.PineForest -> Color(0xFF41704A)
                    Biome.RockyUpland -> Color(0xFFB0A98E)
                    Biome.Wetland -> Color(0xFF73A07C)
                }
            }
            val shaded = lerp(base, Color.White, (tile.elevationTwice.coerceIn(0, 60) / 60f) * 0.2f)
            val px = (x - grid.min).toFloat()
            val pz = (z - grid.min).toFloat()
            paint.color = shaded
            brightCanvas.drawRect(px, pz, px + 1f, pz + 1f, paint)
            paint.color = lerp(shaded, Wood.BEECH_EDGE, 0.6f)
            mutedCanvas.drawRect(px, pz, px + 1f, pz + 1f, paint)
        }
    }
    return PaintedIsland(bright, muted)
}

private val miniMaps = mutableMapOf<TerrainKey, PaintedIsland>()

/** Generates the gallery's mini-maps ahead of the menus that show them. Results are stored on the main thread. */
internal suspend fun warmMiniMaps(keys: List<TerrainKey>) {
    for (key in keys) {
        if (key in miniMaps) continue
        val map = withContext(Dispatchers.Default) { paint(IslandGenerator.generate(key)) }
        miniMaps[key] = map
    }
}
