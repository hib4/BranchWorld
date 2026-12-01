package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.PropKind
import id.branchworld.simulation.terrain.TerrainMap
import id.branchworld.simulation.terrain.WaterCell
import id.branchworld.simulation.terrain.WaterKind
import id.branchworld.simulation.terrain.Watershed
import kotlin.math.cos
import kotlin.math.sin

// The island's small decorative forms, which use only the recorded geography and never affect creature paths. Shared
// by every renderer backend as plain arrays.

private fun MeshArrays.vertex(x: Float, y: Float, z: Float, normal: Point3, color: Rgba) =
    vertex(Point3(x, y, z), normal, color)

private val UP = Point3(0f, 1f, 0f)

/**
 * Smooth boulders on the rock props: a soft, hand-shaped pebble half sunk in the ground, sometimes with a smaller one
 * leaning on it, in lilac and warm greys with a cushion of moss on top.
 */
internal fun TerrainMap.weatheredStones(): SurfaceMesh {
    val shape = ShapeBuilder()
    for (index in 0..<propCount) {
        val prop = prop(index)
        if (prop.kind != PropKind.Rock) continue
        val cell = cellAt(prop.x, prop.z) ?: continue
        val center = cellPosition(prop.x, prop.z, cell.elevationTwice)
        val scale = prop.scalePercent / 100f
        val stretch = 0.8f + (index % 6) * 0.08f
        val angle = prop.yawDegrees * 0.017453292f
        val height = (0.08f + (index % 5) * 0.012f) * scale
        val ground = heightAt(center.x, center.z)
        val tone = WorldPalette.STONE.mix(WorldPalette.STONE_WARM, (index * 7 % 11) / 10f)
        val mossy = index % 3 != 0
        shape.paint = { p, n ->
            val crown = (p.y / height).coerceIn(0f, 1f)
            val moss = mossy && n.y > 0.55f && sin(p.x * 61f + p.z * 47f + index) + n.y > 1.05f
            val base = if (moss) WorldPalette.MOSS_CAP else tone.mix(WorldPalette.STONE_SHADE, (1f - crown) * 0.45f)
            base.occluded(crown, n.y, 0.22f)
        }
        val radius = (0.1f + (index % 7) * 0.008f) * scale
        val q = yawQuaternion(prop.yawDegrees.toFloat())
        shape.placed(Mat4.trs(center.x, ground, center.z, q[0], q[1], q[2], q[3], 1f, 1f, 1f)) {
            blob(
                Point3(0f, height * 0.3f, 0f),
                radius * stretch,
                height,
                radius,
                seed = index,
                bump = 0.14f,
                rings = 5,
                segments = 9,
            )
            if (index % 4 == 1) {
                val small = radius * 0.5f
                blob(
                    Point3(cos(angle) * radius * 1.05f, height * 0.12f, sin(angle) * radius * 0.9f),
                    small,
                    height * 0.55f,
                    small * 0.9f,
                    seed = index + 17,
                    bump = 0.12f,
                    rings = 4,
                    segments = 7,
                )
            }
        }
        shape.paint = null
    }
    return shape.build()
}

/** Meadow flowers: little clumps of pastel five-petal blooms on short stems, on a few meadow cells. */
internal fun TerrainMap.meadowFlowers(): SurfaceMesh = ShapeBuilder().apply {
    for (z in grid.min..grid.max) {
        for (x in grid.min..grid.max) {
            val cell = cellAt(x, z) ?: continue
            val pattern = ((x * 107 xor z * 61) * 31) and 127
            if (cell.biome != Biome.Meadow || !cell.walkable || pattern > 10) continue
            val p = cellPosition(x, z, cell.elevationTwice)
            val petals = FLOWER_COLORS[(x * 7 + z * 3 + pattern) and 3]
            for (bloom in 0..2) {
                val angle = bloom * 2.1f + pattern
                val reach = 0.03f + bloom * 0.012f
                val bx = p.x + cos(angle) * reach
                val bz = p.z + sin(angle) * reach
                val height = 0.045f + ((pattern + bloom * 3) % 7) * 0.008f
                val root = Point3(bx, heightAt(bx, bz), bz)
                color = WorldPalette.TUFT
                cylinder(0.005f, 0.004f, height, Point3(root.x, root.y + height / 2, root.z), 3)
                bloom(Point3(root.x, root.y + height, root.z), 0.024f, angle, petals)
            }
        }
    }
}.build()

private val FLOWER_COLORS = listOf(
    WorldPalette.FLOWER_PINK,
    WorldPalette.FLOWER_BUTTER,
    WorldPalette.FLOWER_WHITE,
    WorldPalette.FLOWER_LILAC,
)

/** One open bloom facing the sky: a scalloped ring of five petals round a golden heart. */
internal fun ShapeBuilder.bloom(center: Point3, radius: Float, turn: Float, petals: Rgba) {
    val up = Point3(0f, 1f, 0f)
    color = petals
    val middle = vertex(center, up)
    val rim = List(15) { i ->
        val bearing = turn + i * (6.2831855f / 15f)
        val reach = if (i % 3 == 1) radius else radius * 0.62f
        vertex(Point3(center.x + cos(bearing) * reach, center.y + reach * 0.18f, center.z + sin(bearing) * reach), up)
    }
    for (i in rim.indices) doubleSided(middle, rim[(i + 1) % rim.size], rim[i])
    color = WorldPalette.FLOWER_HEART
    sphere(Point3(center.x, center.y + radius * 0.12f, center.z), radius * 0.34f, rings = 3, segments = 5)
}

/** Soft translucent shade under pines and stones, darkest at the centre. */
internal fun TerrainMap.canopyShade(): SurfaceMesh {
    val out = MeshArrays(0)
    for (index in 0..<propCount) {
        val prop = prop(index)
        if (prop.kind != PropKind.Pine && prop.kind != PropKind.Rock) continue
        val scale = prop.scalePercent / 100f
        val pine = prop.kind == PropKind.Pine
        val x = (prop.x + 0.5f) * CELL_SIZE + (if (pine) 0.24f else 0.09f) * scale
        val z = (prop.z + 0.5f) * CELL_SIZE + (if (pine) 0.23f else 0.09f) * scale
        val radius = (if (pine) 0.34f else 0.23f) * scale
        val center = out.vertex(
            x,
            heightAt(x, z) + 0.013f,
            z,
            UP,
            WorldPalette.CONTACT_SHADOW.copy(a = if (pine) 0.3f else 0.22f),
        )
        val edge = List(10) { step ->
            val angle = step * 0.62831855f
            val px = x + cos(angle) * radius
            val pz = z + sin(angle) * radius * 1.44f
            out.vertex(px, heightAt(px, pz) + 0.016f, pz, UP, WorldPalette.CONTACT_SHADOW.copy(a = 0f))
        }
        for (step in edge.indices) out.triangle(center, edge[(step + 1) % edge.size], edge[step])
    }
    return out.build()
}

/** Fine grass blades bending in the wind; vertex alpha is how far each point bends (0 at the root). */
internal fun TerrainMap.meadowBlades(): SurfaceMesh {
    val out = MeshArrays(0)
    for (z in grid.min..grid.max) {
        for (x in grid.min..grid.max) {
            val cell = cellAt(x, z) ?: continue
            if ((cell.biome != Biome.Meadow && cell.biome != Biome.PineForest) || !cell.walkable) continue
            val pattern = (x * 6971 xor z * 2887) and 255
            if (pattern > 57 || sin(x * 0.29f) * cos(z * 0.35f) < -0.38f) continue
            for (blade in 0..3) {
                val px = (x + 0.32f + blade * 0.13f) * CELL_SIZE
                val pz = (z + 0.44f + (blade * 3 % 4) * 0.12f) * CELL_SIZE
                val root = heightAt(px, pz) - 0.006f
                val h = 0.049f + ((pattern + blade * 11) % 9) * 0.010f
                val stem = WorldPalette.MEADOW_DEEP.copy(a = 0f)
                val base = out.vertex(px, root, pz, UP, stem)
                val edge = out.vertex(px + 0.017f, root, pz + 0.012f, UP, stem)
                val tip = out.vertex(
                    px + 0.024f,
                    root + h,
                    pz - 0.013f,
                    UP,
                    if (pattern < 11) WorldPalette.TUFT_TIP else WorldPalette.MEADOW_LIGHT,
                )
                out.triangle(base, edge, tip)
            }
        }
    }
    return out.build()
}

/**
 * Rivers, lakes and marshes as one surface over the watershed's cells (and a one-cell apron so it meets sloped banks).
 * Vertex colour packs what the water shader needs: rg the downstream direction, b the kind (stream 0, lake 0.45,
 * marsh 1) and a the bed height.
 */
internal fun TerrainMap.inlandWaterSurface(): SurfaceMesh {
    val watershed = checkNotNull(watershed)
    fun WaterKind.paint() = when (this) {
        WaterKind.Stream -> 0f
        WaterKind.Lake -> 0.45f
        WaterKind.Marsh -> 1f
    }
    fun cornerSample(x: Int, z: Int, fallback: WaterCell): FloatArray {
        var count = 0
        var level = 0f
        var flowX = 0f
        var flowZ = 0f
        var paint = 0f
        for (dz in -1..0) {
            for (dx in -1..0) {
                val cx = x + dx
                val cz = z + dz
                val cell = watershed.waterAt(cx, cz) ?: continue
                level += cell.surfaceTwice
                flowX += cell.downstreamX - cx
                flowZ += cell.downstreamZ - cz
                paint += cell.kind.paint()
                count++
            }
        }
        return if (count == 0) {
            floatArrayOf(fallback.surfaceTwice.toFloat(), 0f, 0f, fallback.kind.paint())
        } else {
            floatArrayOf(level / count, flowX / count, flowZ / count, paint / count)
        }
    }
    val out = MeshArrays(0)
    val relief = displayRelief
    for (z in grid.min..grid.max) {
        for (x in grid.min..grid.max) {
            val water = watershed.waterNear(x, z) ?: continue
            fun point(cx: Int, cz: Int): Int {
                val bed = relief.corner(cx, cz) * ELEVATION_SCALE
                val sample = cornerSample(cx, cz, water)
                val level = sample[0] * ELEVATION_SCALE / 2
                return out.vertex(
                    cx * CELL_SIZE,
                    level,
                    cz * CELL_SIZE,
                    UP,
                    Rgba(0.5f + sample[1] * 0.5f, 0.5f + sample[2] * 0.5f, sample[3], (bed + 1f) * 0.4f),
                )
            }
            val a = point(x, z)
            val b = point(x + 1, z)
            val c = point(x, z + 1)
            val d = point(x + 1, z + 1)
            out.triangle(a, c, d)
            out.triangle(a, d, b)
        }
    }
    return out.build()
}

/** Water at the cell itself, or else the first water among its eight neighbours in row order. */
private fun Watershed.waterNear(x: Int, z: Int): WaterCell? {
    waterAt(x, z)?.let { return it }
    for (dz in -1..1) {
        for (dx in -1..1) waterAt(x + dx, z + dz)?.let { return it }
    }
    return null
}

/** Rushes and reed seed heads framing the open water; [compact] scenes draw fewer. Vertex alpha bends them in the wind. */
internal fun TerrainMap.reedBanks(compact: Boolean): SurfaceMesh {
    val watershed = checkNotNull(watershed)
    val out = MeshArrays(0)
    for (z in grid.min..grid.max) {
        for (x in grid.min..grid.max) {
            val water = watershed.waterAt(x, z) ?: continue
            if (water.kind == WaterKind.Stream && water.surfaceTwice > 22) continue
            val pattern = (x * 2099 xor z * 6553) and 255
            val threshold = if (water.kind == WaterKind.Marsh) 100 else 53
            if (pattern > if (compact) threshold * 3 / 4 else threshold) continue
            // Framing the open surface leaves the main channel legible at survey distance.
            if (watershed.waterAt(x - 1, z) != null && watershed.waterAt(x + 1, z) != null &&
                watershed.waterAt(x, z - 1) != null && watershed.waterAt(x, z + 1) != null
            ) {
                continue
            }
            for (blade in 0..4) {
                val px = (x + 0.21f + blade * 0.13f) * CELL_SIZE
                val pz = (z + 0.37f + (blade * 3 % 5) * 0.13f) * CELL_SIZE
                val stem = (water.surfaceTwice - 3) * ELEVATION_SCALE / 2
                val root = maxOf(stem, heightAt(px, pz))
                val height = 0.12f + ((pattern + blade * 7) % 15) * 0.012f
                val lean = (blade - 2) * 0.023f
                val foot = WorldPalette.SHRUB.copy(a = 0f)
                val base = out.vertex(px - 0.012f, stem, pz, UP, foot)
                val edge = out.vertex(px + 0.014f, stem, pz + 0.013f, UP, foot)
                val tip = out.vertex(
                    px + lean,
                    root + height,
                    pz + 0.02f,
                    UP,
                    if (blade % 2 == 0) WorldPalette.TUFT_TIP.copy(a = 0.7f) else WorldPalette.REED.copy(a = 0.7f),
                )
                out.triangle(base, edge, tip)
                if (blade % 2 == 0) {
                    val head = WorldPalette.CATTAIL.copy(a = 0.7f)
                    val lower = out.vertex(px + lean * 0.82f - 0.017f, root + height * 0.67f, pz + 0.018f, UP, head)
                    val upper = out.vertex(px + lean + 0.014f, root + height * 1.10f, pz + 0.017f, UP, head)
                    out.triangle(lower, tip, upper)
                }
            }
        }
    }
    return out.build()
}

/**
 * Little toadstools at the feet of some trees and on damp ground: red caps with cream dots, or warm brown ones.
 * Decoration only, from the recorded geography.
 */
internal fun TerrainMap.mushrooms(): SurfaceMesh = ShapeBuilder().apply {
    fun toadstool(x: Float, z: Float, size: Float, red: Boolean, turn: Float) {
        val y = heightAt(x, z) - 0.004f
        val stalk = size * 0.9f
        paint = { p, n -> WorldPalette.STALK.occluded((p.y - y) / stalk, n.y, 0.25f) }
        lathe(
            Point3(x, y, z),
            listOf(size * 0.32f to 0f, size * 0.36f to stalk * 0.4f, size * 0.26f to stalk, 0f to stalk * 1.02f),
            segments = 7,
        )
        val cap = if (red) WorldPalette.CAP_RED else WorldPalette.CAP_BROWN
        paint = { _, n -> if (n.y < -0.2f) WorldPalette.STALK.mix(cap, 0.25f) else cap }
        lathe(
            Point3(x, y + stalk * 0.82f, z),
            listOf(
                0f to 0f,
                size * 0.9f to size * 0.05f,
                size to size * 0.22f,
                size * 0.78f to size * 0.62f,
                size * 0.36f to size * 0.86f,
                0f to size * 0.92f,
            ),
            segments = 9,
        )
        paint = null
        if (red) {
            color = WorldPalette.CAP_DOT
            for (dot in 0..2) {
                val bearing = turn + dot * 2.2f
                val reach = size * (0.42f + dot * 0.12f)
                sphere(
                    Point3(
                        x + cos(bearing) * reach,
                        y + stalk * 0.82f + size * (0.8f - dot * 0.12f),
                        z + sin(bearing) * reach,
                    ),
                    size * 0.13f,
                    rings = 3,
                    segments = 5,
                )
            }
        }
    }
    for (index in 0..<propCount) {
        val prop = prop(index)
        if (prop.kind != PropKind.Pine || (index * 13) % 7 != 0) continue
        val center = cellPosition(prop.x, prop.z, checkNotNull(cellAt(prop.x, prop.z)).elevationTwice)
        val count = 1 + index % 3
        for (step in 0..<count) {
            val bearing = index * 1.7f + step * 0.9f
            val reach = 0.07f + step * 0.025f
            toadstool(
                center.x + cos(bearing) * reach,
                center.z + sin(bearing) * reach,
                0.026f + (step + index) % 3 * 0.006f,
                red = (index + step) % 3 != 0,
                turn = bearing,
            )
        }
    }
    for (z in grid.min..grid.max) {
        for (x in grid.min..grid.max) {
            val cell = cellAt(x, z) ?: continue
            if (cell.biome != Biome.Wetland || !cell.walkable || ((x * 89 xor z * 157) and 63) > 2) continue
            val p = cellPosition(x, z, cell.elevationTwice)
            toadstool(p.x, p.z, 0.024f, red = (x + z) % 2 == 0, turn = x * 0.7f)
            toadstool(p.x + 0.04f, p.z - 0.03f, 0.018f, red = (x + z) % 2 == 0, turn = z * 0.7f)
        }
    }
}.build()
