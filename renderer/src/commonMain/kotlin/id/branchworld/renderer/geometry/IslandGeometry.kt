package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.floor
import kotlin.math.sqrt

// The island's scale in scene units, shared by every renderer backend, picking and the camera.

/** Terrain is meshed in square chunks of this many cells. */
internal const val CHUNK_SIZE = 16
internal const val CELL_SIZE = 0.16f
internal const val SEA_LEVEL = 0f

/** Scene height of one terrain elevation step. */
internal const val ELEVATION_SCALE = 1f / 32f

/** A small value vector, kept apart from engine types so geometry, picking and the camera are plain Kotlin. */
internal data class Point3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Point3) = Point3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Point3) = Point3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Point3(x * s, y * s, z * s)
    infix fun dot(o: Point3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Point3) = Point3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun norm(): Point3 = sqrt(this dot this).let { length -> if (length == 0f) this else this * (1f / length) }
}

/** The centre of a cell at its own height ([elevationTwice] is twice the cell's elevation). */
internal fun cellPosition(x: Int, z: Int, elevationTwice: Int) =
    Point3((x + 0.5f) * CELL_SIZE, elevationTwice * (ELEVATION_SCALE / 2), (z + 0.5f) * CELL_SIZE)

/** The drawn ground height at a scene point: the same two triangles per cell the terrain mesh draws, on the [displayRelief]. */
internal fun TerrainMap.heightAt(x: Float, z: Float): Float {
    val cellX = floor(x / CELL_SIZE).toInt().coerceIn(grid.min, grid.max)
    val cellZ = floor(z / CELL_SIZE).toInt().coerceIn(grid.min, grid.max)
    val fx = (x / CELL_SIZE - cellX).coerceIn(0f, 1f)
    val fz = (z / CELL_SIZE - cellZ).coerceIn(0f, 1f)
    val relief = displayRelief
    val a = relief.corner(cellX, cellZ)
    val b = relief.corner(cellX + 1, cellZ)
    val c = relief.corner(cellX, cellZ + 1)
    val d = relief.corner(cellX + 1, cellZ + 1)
    val diagonal = if (relief.splitsFromA(cellX, cellZ)) {
        if (fx <= fz) a + (c - a) * fz + (d - c) * fx else a + (b - a) * fx + (d - b) * fz
    } else {
        if (fx + fz <= 1f) a + (b - a) * fx + (c - a) * fz else d + (c - d) * (1f - fx) + (b - d) * (1f - fz)
    }
    return diagonal * ELEVATION_SCALE
}
