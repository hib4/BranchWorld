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
 * Weathered boulders on the rock props: a faceted dome (a ground ring, a shoulder and a flattened crown) in granite
 * greys, with lichen and moss on the upward faces.
 */
internal fun TerrainMap.weatheredStones(): SurfaceMesh {
    val granite = Rgba(0.27f, 0.27f, 0.25f)
    val pale = Rgba(0.40f, 0.38f, 0.33f)
    val lichen = Rgba(0.42f, 0.42f, 0.20f)
    val moss = Rgba(0.18f, 0.27f, 0.12f)
    val out = MeshArrays(0)
    for (index in 0..<propCount) {
        val prop = prop(index)
        if (prop.kind != PropKind.Rock) continue
        val cell = cellAt(prop.x, prop.z) ?: continue
        val center = cellPosition(prop.x, prop.z, cell.elevationTwice)
        val scale = prop.scalePercent / 100f
        val stretch = 0.8f + (index % 6) * 0.1f
        val angle = prop.yawDegrees * 0.017453292f
        val height = (0.075f + (index % 5) * 0.012f) * scale
        val ground = heightAt(center.x, center.z)
        val count = 7
        fun ring(level: Float, reach: Float, lift: Float): List<Point3> = List(count) { step ->
            val bearing = angle + step * (6.2831855f / count)
            val radius = (0.10f + ((step * 5 + index) % 7) * 0.011f) * scale * reach
            val x = center.x + cos(bearing) * radius * stretch
            val z = center.z + sin(bearing) * radius
            Point3(
                x,
                if (level == 0f) {
                    heightAt(x, z) - 0.012f
                } else {
                    ground + height * level + lift * ((step + index) % 3)
                },
                z,
            )
        }
        val base = ring(0f, 1f, 0f)
        val shoulder = ring(0.62f, 0.86f, 0.006f)
        val crown = ring(1f, 0.42f, 0.004f)
        fun face(a: Point3, b: Point3, c: Point3, shade: Int) {
            val normal = ((b - a) cross (c - a)).norm()
            var color = granite.mix(pale, ((shade * 13 + index * 11) % 17) / 20f)
            if (normal.y > 0.72f && (shade + index) % 4 == 0) color = lichen
            if (normal.y > 0.55f && (shade + index * 3) % 9 == 0) color = moss
            out.triangle(out.vertex(a, normal, color), out.vertex(b, normal, color), out.vertex(c, normal, color))
        }
        for (step in 0..<count) {
            val next = (step + 1) % count
            face(base[step], shoulder[step], shoulder[next], step)
            face(base[step], shoulder[next], base[next], step)
            face(shoulder[step], crown[step], crown[next], step + 3)
            face(shoulder[step], crown[next], shoulder[next], step + 3)
        }
        val top = Point3(center.x, ground + height * 1.04f, center.z)
        for (step in 0..<count) face(crown[step], top, crown[(step + 1) % count], step + 5)
    }
    return out.build()
}

/** Meadow flowers: three stems with round heads on a few meadow cells. */
internal fun TerrainMap.meadowFlowers(): SurfaceMesh = ShapeBuilder().apply {
    for (z in grid.min..grid.max) {
        for (x in grid.min..grid.max) {
            val cell = cellAt(x, z) ?: continue
            val pattern = ((x * 107 xor z * 61) * 31) and 127
            if (cell.biome != Biome.Meadow || !cell.walkable || pattern > 10) continue
            val p = cellPosition(x, z, cell.elevationTwice)
            for (blade in 0..2) {
                val offset = blade * 0.038f - 0.038f
                val height = 0.045f + ((pattern + blade * 3) % 7) * 0.009f
                val root = Point3(p.x + offset, heightAt(p.x + offset, p.z + offset), p.z + offset)
                color = Rgba(0.32f, 0.49f, 0.24f)
                cylinder(0.006f, 0.006f, height, Point3(root.x, root.y + height / 2, root.z), 3)
                color = if (pattern % 3 == 0) Rgba(0.86f, 0.62f, 0.20f) else Rgba(0.83f, 0.83f, 0.60f)
                icoSphere(0.019f, Point3(root.x, root.y + height, root.z), 0)
            }
        }
    }
}.build()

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
            Rgba(0.054f, 0.096f, 0.089f, if (pine) 0.39f else 0.27f),
        )
        val edge = List(10) { step ->
            val angle = step * 0.62831855f
            val px = x + cos(angle) * radius
            val pz = z + sin(angle) * radius * 1.44f
            out.vertex(px, heightAt(px, pz) + 0.016f, pz, UP, Rgba(0.06f, 0.14f, 0.13f, 0f))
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
                val stem = Rgba(0.25f, 0.36f, 0.15f, 0f)
                val base = out.vertex(px, root, pz, UP, stem)
                val edge = out.vertex(px + 0.017f, root, pz + 0.012f, UP, stem)
                val tip = out.vertex(
                    px + 0.024f,
                    root + h,
                    pz - 0.013f,
                    UP,
                    if (pattern < 11) Rgba(0.68f, 0.64f, 0.29f) else Rgba(0.41f, 0.57f, 0.24f),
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
                val foot = Rgba(0.32f, 0.43f, 0.17f, 0f)
                val base = out.vertex(px - 0.012f, stem, pz, UP, foot)
                val edge = out.vertex(px + 0.014f, stem, pz + 0.013f, UP, foot)
                val tip = out.vertex(
                    px + lean,
                    root + height,
                    pz + 0.02f,
                    UP,
                    if (blade % 2 == 0) Rgba(0.64f, 0.65f, 0.27f, 0.7f) else Rgba(0.45f, 0.54f, 0.19f, 0.7f),
                )
                out.triangle(base, edge, tip)
                if (blade % 2 == 0) {
                    val head = Rgba(0.54f, 0.40f, 0.19f, 0.7f)
                    val lower = out.vertex(px + lean * 0.82f - 0.017f, root + height * 0.67f, pz + 0.018f, UP, head)
                    val upper = out.vertex(px + lean + 0.014f, root + height * 1.10f, pz + 0.017f, UP, head)
                    out.triangle(lower, tip, upper)
                }
            }
        }
    }
    return out.build()
}
