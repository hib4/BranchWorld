package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.PropKind
import id.branchworld.simulation.terrain.TerrainMap

/** Young pines regrowing on burned or felled ground stand at this fraction of their grown height. */
internal const val YOUNG_PINE = 0.42f

/** Where one pine stands: on terrain prop [prop] at cell ([cellX], [cellZ]), turned [yawDegrees] and scaled. */
internal data class PinePlacement(
    val variant: TreeVariant,
    val prop: Int,
    val cellX: Int,
    val cellZ: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDegrees: Float,
    val scale: Float,
) {
    val cell: Long get() = (cellX.toLong() shl 32) or (cellZ.toLong() and 0xffffffffL)
}

/** Every tree on the island: one per pine prop, its variant, size and turn chosen from the prop's cell. */
internal fun TerrainMap.pinePlacements(): List<PinePlacement> = buildList {
    for (index in 0..<propCount) {
        val prop = prop(index)
        if (prop.kind != PropKind.Pine) continue
        val pattern = (prop.x * 37 xor prop.z * 53) and 15
        val cell = checkNotNull(cellAt(prop.x, prop.z))
        val variant = treeVariantFor(pattern, cell.biome)
        val center = cellPosition(prop.x, prop.z, cell.elevationTwice)
        val variation = 0.82f + ((prop.x * 17 + prop.z * 41) and 15) / 38f
        val scale = variant.height * variation * (prop.scalePercent / 100f)
        add(
            PinePlacement(
                variant, index, prop.x, prop.z, center.x, heightAt(center.x, center.z), center.z,
                prop.yawDegrees.toFloat(), scale,
            ),
        )
    }
}
