package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.IslandLandscape
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.PI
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
    val floors = inner.map { z -> inner.map { x -> floor(x, z) } }
    val rows = inner.mapIndexed { j, z ->
        inner.mapIndexed { i, x ->
            builder.vertex(Point3(x * CELL_SIZE, SEA_LEVEL, z * CELL_SIZE), up, seaColor(floors[j][i]))
        }
    }
    val shore = SmoothFloor(floors)
    for (z in 0..<rows.lastIndex) {
        for (x in 0..<rows[z].lastIndex) {
            if (shore.isCoastal(x, z)) {
                // Along the coast each cell is drawn finer over a smooth floor, so the shallows and the foam trace
                // soft curves instead of the cell lattice's zigzag.
                shore.subdivide(builder, x, z, grid.min) { i, j -> rows[z + j][x + i] }
            } else {
                builder.triangle(rows[z][x], rows[z + 1][x], rows[z + 1][x + 1])
                builder.triangle(rows[z][x], rows[z + 1][x + 1], rows[z][x + 1])
            }
        }
    }

    // Around it, out past the archipelago: square tiles, split finer wherever an islet's shallows reach. Their corners
    // lie on one lattice and are shared, each coloured by every islet that reaches it, so neighbouring tiles agree.
    val edge = grid.min * CELL_SIZE
    val tile = CELL_SIZE * SEA_TILE_CELLS
    val step = tile / SEA_TILE_SPLIT
    // The island's half-width is a whole number of tiles, so the tiles meet its grid exactly.
    val tiles = ceil(TILED_SEA_REACH / tile).toInt()
    val reach = tiles * tile
    val lattice = HashMap<Long, Int>()
    fun corner(i: Int, j: Int): Int = lattice.getOrPut((i.toLong() shl 32) or (j.toLong() and 0xffffffffL)) {
        val x = i * step
        val z = j * step
        val floor = islands.islets.filter { it.reaches(x, z, x, z) }.maxOfOrNull { it.height(x, z) }
        builder.vertex(Point3(x, SEA_LEVEL, z), up, seaColor(floor ?: TerrainMap.MIN_ELEVATION.toFloat()))
    }
    fun quad(i0: Int, j0: Int, size: Int) {
        val a = corner(i0, j0)
        builder.triangle(a, corner(i0, j0 + size), corner(i0 + size, j0 + size))
        builder.triangle(a, corner(i0 + size, j0 + size), corner(i0 + size, j0))
    }
    for (row in -tiles..<tiles) {
        for (column in -tiles..<tiles) {
            val x0 = column * tile
            val z0 = row * tile
            if (x0 >= edge && x0 + tile <= -edge && z0 >= edge && z0 + tile <= -edge) continue
            val i0 = column * SEA_TILE_SPLIT
            val j0 = row * SEA_TILE_SPLIT
            val near = islands.islets.filter { it.reaches(x0, z0, x0 + tile, z0 + tile) }
            // Only where an islet's shelf actually rises above the open sea floor is the tile drawn finer.
            val shallow = near.isNotEmpty() && (0..SEA_TILE_SPLIT).any { j ->
                (0..SEA_TILE_SPLIT).any { i ->
                    near.any { it.height(x0 + i * step, z0 + j * step) > TerrainMap.MIN_ELEVATION + SHELF_RISE }
                }
            }
            if (!shallow) {
                quad(i0, j0, SEA_TILE_SPLIT)
                continue
            }
            for (j in 0..<SEA_TILE_SPLIT) {
                for (i in 0..<SEA_TILE_SPLIT) quad(i0 + i, j0 + j, 1)
            }
        }
    }

    // Open water past the horizon: rings easing from the tiled square out to a wide circle. The innermost ring is the
    // square's own edge vertices, so when the far sea curves down no seam opens between them.
    val deep = seaColor(TerrainMap.MIN_ELEVATION.toFloat())
    val edgePoints = squareEdge(reach, tile)
    var inside = edgePoints.map { corner((it.x / step).roundToInt(), (it.z / step).roundToInt()) }
    for (ring in 1..OPEN_SEA_RINGS) {
        val share = ring.toFloat() / OPEN_SEA_RINGS
        val outside = edgePoints.map { p ->
            val from = p.length()
            val to = from + (OPEN_SEA_RADIUS - from) * share
            builder.vertex(Point3(p.x / from * to, SEA_LEVEL, p.z / from * to), up, deep)
        }
        for (i in edgePoints.indices) {
            val next = (i + 1) % edgePoints.size
            builder.upwardTriangle(inside[i], outside[i], outside[next])
            builder.upwardTriangle(inside[i], outside[next], inside[next])
        }
        inside = outside
    }

    return builder.build()
}

/**
 * Deep water just below the sea, out as far as the open sea reaches. Wherever the bent sea's T-junctions (the island
 * grid against the tiles, an islet's finer tiles against plain ones) open a hairline, it shows more deep water instead
 * of the sky.
 */
internal fun seaBackstop(): SurfaceMesh {
    val builder = MeshArrays(BACKSTOP_RINGS * BACKSTOP_SEGMENTS + 1)
    val up = Point3(0f, 1f, 0f)
    val deep = seaColor(TerrainMap.MIN_ELEVATION.toFloat())
    val center = builder.vertex(Point3(0f, BACKSTOP_DEPTH, 0f), up, deep)
    var previous = List(BACKSTOP_SEGMENTS) { center }
    for (ring in 1..BACKSTOP_RINGS) {
        val radius = OPEN_SEA_RADIUS * ring / BACKSTOP_RINGS
        val current = List(BACKSTOP_SEGMENTS) { i ->
            val angle = i * 2f * PI.toFloat() / BACKSTOP_SEGMENTS
            builder.vertex(Point3(cos(angle) * radius, BACKSTOP_DEPTH, sin(angle) * radius), up, deep)
        }
        for (i in 0..<BACKSTOP_SEGMENTS) {
            val next = (i + 1) % BACKSTOP_SEGMENTS
            builder.upwardTriangle(previous[i], current[i], current[next])
            if (ring > 1) builder.upwardTriangle(previous[i], current[next], previous[next])
        }
        previous = current
    }
    return builder.build()
}

/**
 * The sea floor under the island's grid, smoothed between its corners with Catmull-Rom splines: coastal cells sample
 * it [COAST_SPLIT]² times, so the shallows' colour and the foam band follow curves. Every sample at the same point is
 * computed the same way, so neighbouring fine cells meet exactly.
 */
private class SmoothFloor(private val floors: List<List<Float>>) {
    private val last = floors.lastIndex

    private fun at(i: Int, j: Int) = floors[j.coerceIn(0, last)][i.coerceIn(0, last)]

    /** The cell from corner ([i], [j]) holds shallows worth drawing finely, and is not wholly under land. */
    fun isCoastal(i: Int, j: Int): Boolean {
        val corners = floatArrayOf(at(i, j), at(i + 1, j), at(i, j + 1), at(i + 1, j + 1))
        return corners.max() > COAST_FLOOR && corners.min() < COAST_LAND
    }

    /** The floor at a fractional corner position. */
    fun sample(u: Float, v: Float): Float {
        val i = kotlin.math.floor(u).toInt()
        val j = kotlin.math.floor(v).toInt()
        val fu = u - i
        val fv = v - j
        val column = FloatArray(4) { k ->
            val row = j - 1 + k
            catmullRom(at(i - 1, row), at(i, row), at(i + 1, row), at(i + 2, row), fu)
        }
        return catmullRom(column[0], column[1], column[2], column[3], fv)
    }

    /** Draws cell ([i], [j]) as [COAST_SPLIT]² quads; [corner] gives the shared vertex at each of its four corners. */
    fun subdivide(builder: MeshArrays, i: Int, j: Int, gridMin: Int, corner: (Int, Int) -> Int) {
        val up = Point3(0f, 1f, 0f)
        val ids = Array(COAST_SPLIT + 1) { b ->
            IntArray(COAST_SPLIT + 1) { a ->
                val atCorner = (a == 0 || a == COAST_SPLIT) && (b == 0 || b == COAST_SPLIT)
                if (atCorner) {
                    corner(a / COAST_SPLIT, b / COAST_SPLIT)
                } else {
                    val u = i + a.toFloat() / COAST_SPLIT
                    val v = j + b.toFloat() / COAST_SPLIT
                    val point = Point3((u + gridMin) * CELL_SIZE, SEA_LEVEL, (v + gridMin) * CELL_SIZE)
                    builder.vertex(point, up, seaColor(sample(u, v)))
                }
            }
        }
        for (b in 0..<COAST_SPLIT) {
            for (a in 0..<COAST_SPLIT) {
                builder.triangle(ids[b][a], ids[b + 1][a], ids[b + 1][a + 1])
                builder.triangle(ids[b][a], ids[b + 1][a + 1], ids[b][a + 1])
            }
        }
    }
}

private fun catmullRom(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val t2 = t * t
    val t3 = t2 * t
    return 0.5f *
        (2f * p1 + (p2 - p0) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 + (3f * p1 - p0 - 3f * p2 + p3) * t3)
}

/** Coastal cells: some corner reaches the foam band, shallower than this (terrain steps)... */
private const val COAST_FLOOR = -4f

/** ...and some corner still lies below this, so the sea there is not wholly hidden under the land. */
private const val COAST_LAND = 0.5f

/** Coastal cells are drawn as this many quads a side. */
private const val COAST_SPLIT = 3

/** Over this many cells from the island grid's edge, its sea floor shelves to open water. */
private const val EDGE_SHELF = 10

/** A tile is split only where an islet's floor rises at least this far (terrain steps) above the open sea's. */
private const val SHELF_RISE = 0.5f

/** Sea tiles are this many cells wide, split into [SEA_TILE_SPLIT]² near an islet. */
private const val SEA_TILE_CELLS = 8
private const val SEA_TILE_SPLIT = 4

/** How far from the island's centre the tiled sea (which paints shallows round every islet) reaches before open water. */
internal const val TILED_SEA_REACH = 58f

/**
 * How far the open sea reaches: past the horizon seen from the farthest camera, which lies about `sqrt(2Rh)` beyond
 * the flat core (about 111 units out from 32 units up).
 */
internal const val OPEN_SEA_RADIUS = 130f

/** The backstop's depth below the sea and its polar grid. */
private const val BACKSTOP_DEPTH = -0.04f
private const val BACKSTOP_RINGS = 28
private const val BACKSTOP_SEGMENTS = 96

/** Rings of open sea: about 3 units apart, so the bent sea stays round. */
private const val OPEN_SEA_RINGS = 26

/** The edge of the square [reach] units from the centre, walked once around in steps of [step]. */
private fun squareEdge(reach: Float, step: Float): List<Point3> {
    val count = (2f * reach / step).roundToInt()
    val corners = listOf(
        Point3(-reach, SEA_LEVEL, -reach) to Point3(1f, 0f, 0f),
        Point3(reach, SEA_LEVEL, -reach) to Point3(0f, 0f, 1f),
        Point3(reach, SEA_LEVEL, reach) to Point3(-1f, 0f, 0f),
        Point3(-reach, SEA_LEVEL, reach) to Point3(0f, 0f, -1f),
    )
    return corners.flatMap { (start, along) -> (0..<count).map { start + along * (it * step) } }
}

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

    /** A triangle wound so its face looks up (+y), whichever order its corners come in. */
    fun upwardTriangle(a: Int, b: Int, c: Int) {
        val ab = point(b) - point(a)
        val ac = point(c) - point(a)
        if ((ab cross ac).y >= 0f) triangle(a, b, c) else triangle(a, c, b)
    }

    private fun point(index: Int) = Point3(positions[index * 3], positions[index * 3 + 1], positions[index * 3 + 2])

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
