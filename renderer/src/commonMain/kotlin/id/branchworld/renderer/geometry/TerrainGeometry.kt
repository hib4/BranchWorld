package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.IslandLandscape
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A linear colour; [mix] matches the engine's own blend so every backend paints the same ground. */
internal data class Rgba(val r: Float, val g: Float, val b: Float, val a: Float = 1f) {
    fun mix(that: Rgba, weight: Float) =
        Rgba(r + (that.r - r) * weight, g + (that.g - g) * weight, b + (that.b - b) * weight, a + (that.a - a) * weight)
}

/** One terrain triangle, wound so its normal faces up. */
internal data class TerrainFacet(val a: Point3, val b: Point3, val c: Point3, val biome: Biome) {
    fun normal() = ((b - a) cross (c - a)).norm()
}

/**
 * Plain mesh arrays any engine can upload: xyz [positions] and [normals], rgba [colors] per vertex, and triangle
 * [indices] into them.
 */
internal class SurfaceMesh(
    val positions: FloatArray,
    val normals: FloatArray,
    val colors: FloatArray,
    val indices: IntArray,
) {
    val vertexCount get() = positions.size / 3
}

internal class TerrainChunk(val chunkX: Int, val chunkZ: Int, val mesh: SurfaceMesh)

/** The land triangles of the [size]-cell square whose first cell is ([chunkX], [chunkZ]); water cells are left to the sea. */
internal fun TerrainMap.facets(chunkX: Int, chunkZ: Int, size: Int = CHUNK_SIZE): List<TerrainFacet> = buildList {
    val relief = displayRelief
    fun corner(x: Int, z: Int) = Point3(x * CELL_SIZE, relief.corner(x, z) * ELEVATION_SCALE, z * CELL_SIZE)
    for (z in chunkZ..<chunkZ + size) {
        for (x in chunkX..<chunkX + size) {
            val biome = checkNotNull(cellAt(x, z)).biome
            if (biome == Biome.Water) continue
            val a = corner(x, z)
            val b = corner(x + 1, z)
            val c = corner(x, z + 1)
            val d = corner(x + 1, z + 1)
            if (relief.splitsFromA(x, z)) {
                add(TerrainFacet(a, c, d, biome))
                add(TerrainFacet(a, d, b, biome))
            } else {
                add(TerrainFacet(a, c, b, biome))
                add(TerrainFacet(b, c, d, biome))
            }
        }
    }
}

/**
 * The painted land, chunk by chunk: smoothly shaded triangles whose corners blend the neighbouring biomes' colours with a
 * slow drift and fine grain, so neighbouring cells melt into each other without a texture.
 */
internal fun TerrainMap.terrainChunks(): List<TerrainChunk> = buildList {
    val landscape = watershed?.landscape
    for (chunkZ in grid.min..grid.max step CHUNK_SIZE) {
        for (chunkX in grid.min..grid.max step CHUNK_SIZE) {
            val faces = facets(chunkX, chunkZ)
            if (faces.isEmpty()) continue
            add(
                TerrainChunk(
                    chunkX,
                    chunkZ,
                    paintLand(faces, landscape, displayRelief::corner) { x, z ->
                        cellAt(x, z)?.biome
                    },
                ),
            )
        }
    }
}

/**
 * Paints smoothly shaded land [faces]: each corner blends the colours of the up-to-four land cells around it ([biomeAt]
 * names a cell's biome, or null beyond the land) with a slow drift and a fine grain.
 */
internal fun paintLand(
    faces: List<TerrainFacet>,
    landscape: IslandLandscape?,
    heightOf: (Int, Int) -> Float,
    biomeAt: (Int, Int) -> Biome?,
): SurfaceMesh {
    val builder = MeshArrays(faces.size * 3)
    for (face in faces) {
        fun painted(p: Point3): Int {
            val drift = 0.5f + sin(p.x * 2.8f + p.z * 1.8f) * cos(p.z * 2.4f) * 0.5f
            val detail = sin(p.x * 17f - p.z * 22f) * 0.018f
            val x = (p.x / CELL_SIZE).roundToInt()
            val z = (p.z / CELL_SIZE).roundToInt()
            var total = 0
            var upland = 0
            var beach = 0
            var source = face.biome.palette()
            for (neighborZ in z - 1..z) {
                for (neighborX in x - 1..x) {
                    val biome = biomeAt(neighborX, neighborZ) ?: continue
                    if (biome == Biome.Water) continue
                    if (biome == Biome.RockyUpland) upland++
                    if (biome == Biome.Beach) beach++
                    val neighbor = biome.paint(landscape, drift)
                    source = source.mix(neighbor, 1f / ++total)
                }
            }
            val share = if (total == 0) 0f else 1f / total
            if (upland > 0) {
                // Upland meadows: soft drifts of heather and cushions of moss break the open ground into patches.
                val patch =
                    sin(p.x * 1.9f + sin(p.z * 1.3f) * 2f) * cos(p.z * 1.7f - p.x * 0.6f) +
                        sin(p.x * 5.1f - p.z * 4.3f) * 0.18f
                val weight = upland * share
                if (patch > 0.2f) source = source.mix(DRY_GRASS, ((patch - 0.2f) * 1.5f).coerceAtMost(0.55f) * weight)
                if (patch > 0.75f) source = source.mix(HEATHER, ((patch - 0.75f) * 2f).coerceAtMost(0.4f) * weight)
                if (patch < -0.35f) source = source.mix(MOSS, ((-0.35f - patch) * 1.8f).coerceAtMost(0.6f) * weight)
            }
            // A smooth normal from the neighbouring corners: every face meeting at a corner shades and paints it
            // alike, so the land reads as one soft surface rather than facets.
            val slopeX = (heightOf(x + 1, z) - heightOf(x - 1, z)) * ELEVATION_SCALE / (2f * CELL_SIZE)
            val slopeZ = (heightOf(x, z + 1) - heightOf(x, z - 1)) * ELEVATION_SCALE / (2f * CELL_SIZE)
            val smooth = Point3(-slopeX, 1f, -slopeZ).norm()
            val around = (heightOf(x - 1, z) + heightOf(x + 1, z) + heightOf(x, z - 1) + heightOf(x, z + 1)) / 4f
            // Steep banks show warm clay in soft bands; the lip of a bank keeps its grass, like turf over a cut.
            val bare = ((0.84f - smooth.y) / 0.26f).coerceIn(0f, 1f) * (1f - beach * share)
            val crest = ((heightOf(x, z) - around) * 0.7f).coerceIn(0f, 1f)
            if (bare > 0f) {
                val strata = 0.5f + sin(p.y * 40f + sin(p.x * 3.1f + p.z * 2.3f) * 1.7f) * 0.5f
                val clay = CLIFF.mix(
                    CLIFF_BAND,
                    strata * 0.7f,
                ).mix(CLIFF_LIGHT, ((strata - 0.8f) * 3f).coerceIn(0f, 1f))
                source = source.mix(clay, bare * 0.95f * (1f - crest * 0.85f))
            }
            // Painted light: hollows hold a little shade and crests catch it, so the relief reads under a soft sky.
            val hollow = ((around - heightOf(x, z)) * 0.03f).coerceIn(-0.06f, 0.14f)
            val tone = 0.97f + detail - hollow
            return builder.vertex(p, smooth, Rgba(source.r * tone, source.g * tone, source.b * tone))
        }
        val a = painted(face.a)
        val b = painted(face.b)
        val c = painted(face.c)
        builder.triangle(a, b, c)
    }
    return builder.build()
}

/** Turquoise over the shallows to deep open water, by the sea floor's height in terrain steps. */
private fun seaColor(floor: Float): Rgba {
    val shallows = ((floor + 18f) / 18f).coerceIn(0f, 1f)
    val water = if (shallows < 0.6f) {
        WorldPalette.DEEP_SEA.mix(WorldPalette.SEA, shallows / 0.6f)
    } else {
        WorldPalette.SEA.mix(WorldPalette.LAGOON, (shallows - 0.6f) / 0.25f).mix(
            WorldPalette.SHALLOWS,
            ((shallows - 0.85f) / 0.15f).coerceIn(0f, 1f),
        )
    }
    return water.copy(a = shallows)
}

/**
 * The sea around the island and its archipelago: a flat sheet at sea level whose vertex colour and alpha deepen from
 * the turquoise shallows to open water. It is fine over the island's own grid, finer again round each islet, and
 * coarse out to the horizon. Every vertex lies at sea level, so tiles of different sizes meet without cracks; where
 * they meet the water is deep, so their colours agree too.
 */
internal fun TerrainMap.seaSurface(islands: Archipelago = archipelago()): SurfaceMesh {
    val builder = MeshArrays(0)
    val up = Point3(0f, 1f, 0f)
    fun quad(x0: Float, z0: Float, x1: Float, z1: Float, floor: (Float, Float) -> Float) {
        val a = builder.vertex(Point3(x0, SEA_LEVEL, z0), up, seaColor(floor(x0, z0)))
        val b = builder.vertex(Point3(x1, SEA_LEVEL, z0), up, seaColor(floor(x1, z0)))
        val c = builder.vertex(Point3(x0, SEA_LEVEL, z1), up, seaColor(floor(x0, z1)))
        val d = builder.vertex(Point3(x1, SEA_LEVEL, z1), up, seaColor(floor(x1, z1)))
        builder.triangle(a, c, d)
        builder.triangle(a, d, b)
    }

    // Over the island: one vertex per terrain corner, shared, so the shallows follow the coast exactly. Toward the grid's
    // edge the floor shelves to open water, so the grid's square never shows as a band of shallows.
    val inner = (grid.min..grid.maxCorner).toList()
    fun floor(x: Int, z: Int): Float {
        val edge = minOf(x - grid.min, grid.maxCorner - x, z - grid.min, grid.maxCorner - z)
        val open = (1f - edge / EDGE_SHELF.toFloat()).coerceIn(0f, 1f)
        val deep = TerrainMap.MIN_ELEVATION.toFloat()
        val height = cornerElevation(x, z).toFloat()
        return if (height >= 0f) height else height + (deep - height) * open * open
    }
    val rows = inner.map { z ->
        inner.map { x -> builder.vertex(Point3(x * CELL_SIZE, SEA_LEVEL, z * CELL_SIZE), up, seaColor(floor(x, z))) }
    }
    for (z in 0..<rows.lastIndex) {
        for (x in 0..<rows[z].lastIndex) {
            builder.triangle(rows[z][x], rows[z + 1][x], rows[z + 1][x + 1])
            builder.triangle(rows[z][x], rows[z + 1][x + 1], rows[z][x + 1])
        }
    }

    // Around it, out past the archipelago: square tiles, split finer wherever an islet's shallows reach.
    val edge = grid.min * CELL_SIZE
    val tile = CELL_SIZE * SEA_TILE_CELLS
    // The island's half-width is a whole number of tiles, so the tiles meet its grid exactly.
    val tiles = ceil(SEA_REACH / tile).toInt()
    val reach = tiles * tile
    for (row in -tiles..<tiles) {
        for (column in -tiles..<tiles) {
            val x0 = column * tile
            val z0 = row * tile
            if (x0 >= edge && x0 + tile <= -edge && z0 >= edge && z0 + tile <= -edge) continue
            val near = islands.islets.filter { it.reaches(x0, z0, x0 + tile, z0 + tile) }
            if (near.isEmpty()) {
                quad(x0, z0, x0 + tile, z0 + tile) { _, _ -> TerrainMap.MIN_ELEVATION.toFloat() }
                continue
            }
            val step = tile / SEA_TILE_SPLIT
            for (j in 0..<SEA_TILE_SPLIT) {
                for (i in 0..<SEA_TILE_SPLIT) {
                    quad(x0 + i * step, z0 + j * step, x0 + (i + 1) * step, z0 + (j + 1) * step) { x, z ->
                        near.maxOf { it.height(x, z) }
                    }
                }
            }
        }
    }

    // Open water to the horizon.
    val far = listOf(-72f, -48f, -reach, reach, 48f, 72f)
    for (z in 0..<far.lastIndex) {
        for (x in 0..<far.lastIndex) {
            if (x == 2 && z == 2) continue
            quad(far[x], far[z], far[x + 1], far[z + 1]) { _, _ -> TerrainMap.MIN_ELEVATION.toFloat() }
        }
    }
    return builder.build()
}

/** Over this many cells from the island grid's edge, its sea floor shelves to open water. */
private const val EDGE_SHELF = 10

/** Sea tiles are this many cells wide, split into [SEA_TILE_SPLIT]² near an islet. */
private const val SEA_TILE_CELLS = 8
private const val SEA_TILE_SPLIT = 4

/** How far from the island's centre the tiled sea reaches before open water. */
private const val SEA_REACH = 36f

internal class MeshArrays(expectedVertices: Int) {
    private val positions = ArrayList<Float>(expectedVertices * 3)
    private val normals = ArrayList<Float>(expectedVertices * 3)
    private val colors = ArrayList<Float>(expectedVertices * 4)
    private val indices = ArrayList<Int>(expectedVertices * 2)
    private var count = 0

    fun vertex(p: Point3, n: Point3, color: Rgba): Int {
        positions += p.x
        positions += p.y
        positions += p.z
        normals += n.x
        normals += n.y
        normals += n.z
        colors += color.r
        colors += color.g
        colors += color.b
        colors += color.a
        return count++
    }

    fun triangle(a: Int, b: Int, c: Int) {
        indices += a
        indices += b
        indices += c
    }

    fun build() =
        SurfaceMesh(positions.toFloatArray(), normals.toFloatArray(), colors.toFloatArray(), indices.toIntArray())
}

/** Heath patches on the open uplands. */
private val HEATHER = WorldPalette.HEATHER
private val DRY_GRASS = Rgba(0.80f, 0.79f, 0.47f)
private val MOSS = WorldPalette.MOSS

/** Warm clay on steep banks, banded by height. */
private val CLIFF = WorldPalette.CLIFF
private val CLIFF_BAND = WorldPalette.CLIFF_BAND
private val CLIFF_LIGHT = WorldPalette.CLIFF_LIGHT

private fun Biome.palette() = when (this) {
    Biome.Water -> WorldPalette.LAGOON
    Biome.Beach -> WorldPalette.SAND
    Biome.Meadow -> WorldPalette.MEADOW
    Biome.PineForest -> WorldPalette.FOREST_FLOOR
    Biome.RockyUpland -> WorldPalette.UPLAND
    Biome.Wetland -> WorldPalette.MARSH
}

private fun Biome.accent() = when (this) {
    Biome.Water -> WorldPalette.SHALLOWS
    Biome.Beach -> Rgba(1f, 0.92f, 0.74f)
    Biome.Meadow -> WorldPalette.MEADOW_LIGHT
    Biome.PineForest -> WorldPalette.MEADOW_DEEP
    Biome.RockyUpland -> Rgba(0.75f, 0.77f, 0.47f)
    Biome.Wetland -> Rgba(0.60f, 0.69f, 0.43f)
}

private fun Biome.paint(landscape: IslandLandscape?, drift: Float): Rgba = when {
    this == Biome.RockyUpland && landscape == IslandLandscape.Tarn ->
        WorldPalette.UPLAND.mix(WorldPalette.STONE_WARM, drift * 0.45f)

    this == Biome.Meadow && landscape == IslandLandscape.Marsh ->
        WorldPalette.MARSH.mix(Rgba(0.74f, 0.77f, 0.45f), drift * 0.6f)

    this == Biome.Meadow && landscape == IslandLandscape.Valley ->
        WorldPalette.MEADOW_DEEP.mix(WorldPalette.MEADOW_LIGHT, drift * 0.69f)

    else -> palette().mix(accent(), drift * 0.55f)
}
