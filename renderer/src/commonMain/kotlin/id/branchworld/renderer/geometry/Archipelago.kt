package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// The archipelago: islets out at sea around the island, scenery only. They are drawn from the island's seed so every
// visit and every backend shows the same horizon, but nothing in the world's state, saves or rules knows of them, and
// no creature or placement can reach them.

internal enum class IsletKind { Wooded, Rocky, Sandbar }

/**
 * One islet: a wobbling dome centred at ([x], [z]) in scene units, [radiusX] by [radiusZ] across its shore and turned
 * [yaw], rising to [peak] terrain steps. Below its shore the sea floor shelves off to open water.
 */
internal class Islet(
    val kind: IsletKind,
    val x: Float,
    val z: Float,
    private val radiusX: Float,
    private val radiusZ: Float,
    private val yaw: Float,
    val peak: Float,
    private val phase: FloatArray,
) {
    private val cosYaw = cos(yaw)
    private val sinYaw = sin(yaw)

    /** Past this distance from the centre the floor is open-water deep. */
    val reach = max(radiusX, radiusZ) * (1.32f * (1f + SHELF))

    fun reaches(x0: Float, z0: Float, x1: Float, z1: Float) =
        x + reach > x0 && x - reach < x1 && z + reach > z0 && z - reach < z1

    /** The ground or sea floor at a scene point, in terrain steps. */
    fun height(px: Float, pz: Float): Float {
        val dx = px - x
        val dz = pz - z
        if (dx * dx + dz * dz >= reach * reach) return TerrainMap.MIN_ELEVATION.toFloat()
        val u = (dx * cosYaw + dz * sinYaw) / radiusX
        val v = (-dx * sinYaw + dz * cosYaw) / radiusZ
        val bearing = atan2(v, u)
        val wobble = 1f + 0.15f * sin(3f * bearing + phase[0]) + 0.08f * sin(5f * bearing + phase[1]) +
            0.05f * sin(9f * bearing + phase[2])
        val q = sqrt(u * u + v * v) / wobble
        if (q >= 1f) return (TerrainMap.MIN_ELEVATION * ((q - 1f) / SHELF).coerceAtMost(1f))
        val rise = 1f - q * q
        val form = when (kind) {
            IsletKind.Wooded -> rise.pow(1.25f)
            IsletKind.Rocky -> rise.pow(0.55f)
            IsletKind.Sandbar -> rise
        }
        val knolls = sin(px * 3.1f + phase[3]) * cos(pz * 2.7f + phase[4]) * 2.6f * rise
        return peak * form + if (kind == IsletKind.Sandbar) 0f else knolls
    }

    /** What grows on the cell whose corners stand at [a]..[d] steps, or null where the sea covers it. */
    fun biome(cellX: Int, cellZ: Int, a: Float, b: Float, c: Float, d: Float): Biome? {
        val high = maxOf(a, b, c, d)
        val low = minOf(a, b, c, d)
        if (high <= 0f) return null
        val center = (a + d) / 2f
        if (low <= 0f || center < 2.2f) return Biome.Beach
        return when (kind) {
            IsletKind.Sandbar -> if (center < 3.5f) Biome.Beach else Biome.Meadow

            IsletKind.Rocky -> if (center > peak * 0.28f) Biome.RockyUpland else Biome.Beach

            IsletKind.Wooded -> {
                val grove = sin(cellX * 0.41f + phase[5]) * cos(cellZ * 0.33f + phase[6]) + 0.35f
                when {
                    center > peak * 0.82f && peak > 26f -> Biome.RockyUpland
                    center > 4f && grove > 0f -> Biome.PineForest
                    else -> Biome.Meadow
                }
            }
        }
    }

    private companion object {
        /** The shelf below the shore spans this fraction of the islet's radius. */
        const val SHELF = 0.6f
    }
}

/** The islets round one island, their painted land and the pines that stand on them. */
internal class Archipelago(val islets: List<Islet>) {
    /** The sea floor at a scene point outside the island's own grid, in terrain steps. */
    fun height(x: Float, z: Float): Float {
        var best = TerrainMap.MIN_ELEVATION.toFloat()
        for (islet in islets) if (islet.reaches(x, z, x, z)) best = max(best, islet.height(x, z))
        return best
    }

    /** Each islet's land, painted in the island's palette. */
    val land: List<SurfaceMesh> by lazy { islets.mapNotNull { islet -> islet.relief().paint() } }

    /** Pines on the wooded islets, never on the island's own props: their [PinePlacement.prop] is negative. */
    val pines: List<PinePlacement> by lazy {
        var next = -1
        islets.flatMap { islet ->
            val relief = islet.relief()
            buildList {
                for (cellZ in relief.z0..<relief.z1) {
                    for (cellX in relief.x0..<relief.x1) {
                        if (relief.biome(cellX, cellZ) != Biome.PineForest) continue
                        // Stands of pines, close but not touching, as on the island's own woods.
                        val pattern = (cellX * 73 xor cellZ * 151) and 15
                        if (pattern > 4 || (cellX * 3 + cellZ) % 3 != 0) continue
                        val variant = treeVariantFor((cellX * 37 xor cellZ * 53) and 15, Biome.PineForest)
                        val px = (cellX + 0.5f) * CELL_SIZE
                        val pz = (cellZ + 0.5f) * CELL_SIZE
                        val variation = 0.82f + ((cellX * 17 + cellZ * 41) and 15) / 38f
                        val scale = variant.height * variation
                        add(
                            PinePlacement(
                                variant, next--, cellX, cellZ, px, relief.surfaceAt(px, pz), pz,
                                ((cellX * 131 + cellZ * 71) and 359).toFloat(), scale,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** An islet sampled on the terrain's own cell lattice, so it is drawn with the island's facets and colours. */
private class IsletRelief(private val islet: Islet) {
    val x0 = floor((islet.x - islet.reach) / CELL_SIZE).toInt()
    val z0 = floor((islet.z - islet.reach) / CELL_SIZE).toInt()
    val x1 = ceil((islet.x + islet.reach) / CELL_SIZE).toInt()
    val z1 = ceil((islet.z + islet.reach) / CELL_SIZE).toInt()
    private val across = x1 - x0 + 1
    private val corners = FloatArray(across * (z1 - z0 + 1)) { index ->
        islet.height((x0 + index % across) * CELL_SIZE, (z0 + index / across) * CELL_SIZE)
    }

    fun corner(x: Int, z: Int): Float = corners[(z - z0) * across + x - x0]

    fun biome(x: Int, z: Int): Biome? {
        if (x !in x0..<x1 || z !in z0..<z1) return null
        return islet.biome(x, z, corner(x, z), corner(x + 1, z), corner(x, z + 1), corner(x + 1, z + 1))
    }

    /** The drawn ground height at a scene point: the same two triangles per cell the mesh draws. */
    fun surfaceAt(px: Float, pz: Float): Float {
        val cellX = floor(px / CELL_SIZE).toInt().coerceIn(x0, x1 - 1)
        val cellZ = floor(pz / CELL_SIZE).toInt().coerceIn(z0, z1 - 1)
        val fx = (px / CELL_SIZE - cellX).coerceIn(0f, 1f)
        val fz = (pz / CELL_SIZE - cellZ).coerceIn(0f, 1f)
        val a = corner(cellX, cellZ)
        val d = corner(cellX + 1, cellZ + 1)
        val height = if (fx <= fz) {
            val c = corner(cellX, cellZ + 1)
            a + (c - a) * fz + (d - c) * fx
        } else {
            val b = corner(cellX + 1, cellZ)
            a + (b - a) * fx + (d - b) * fz
        }
        return height * ELEVATION_SCALE
    }

    fun paint(): SurfaceMesh? {
        fun point(x: Int, z: Int) = Point3(x * CELL_SIZE, corner(x, z) * ELEVATION_SCALE, z * CELL_SIZE)
        val faces = buildList {
            for (z in z0..<z1) {
                for (x in x0..<x1) {
                    val biome = biome(x, z) ?: continue
                    val a = point(x, z)
                    val b = point(x + 1, z)
                    val c = point(x, z + 1)
                    val d = point(x + 1, z + 1)
                    add(TerrainFacet(a, c, d, biome))
                    add(TerrainFacet(a, d, b, biome))
                }
            }
        }
        return if (faces.isEmpty()) {
            null
        } else {
            paintLand(faces, null, { x, z ->
                corner(x.coerceIn(x0, x1), z.coerceIn(z0, z1))
            }, ::biome)
        }
    }
}

private fun Islet.relief() = IsletRelief(this)

/** A small, fixed random stream for laying out scenery: the same seed gives the same islets on every backend. */
private class SceneryRandom(seed: Long) {
    private var state = seed xor 0x6a09e667f3bcc909L

    fun next(): Float {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        z = z xor (z ushr 31)
        return ((z ushr 40).toFloat() / (1L shl 24).toFloat())
    }

    fun between(low: Float, high: Float) = low + (high - low) * next()
}

/**
 * Lays out the islets for an island: wooded humps, sea stacks and sandbars in a broken ring that starts a little off
 * the island's own grid and runs out toward the horizon, so some sit close and clear and others soften in the haze.
 */
internal fun archipelagoFor(key: TerrainKey, gridSize: Int): Archipelago {
    val random = SceneryRandom(key.seed * 31 + key.worldgenVersion)
    val edge = gridSize / 2 * CELL_SIZE
    val kinds = listOf(
        IsletKind.Wooded, IsletKind.Sandbar, IsletKind.Wooded, IsletKind.Rocky, IsletKind.Wooded,
        IsletKind.Wooded, IsletKind.Sandbar, IsletKind.Wooded, IsletKind.Rocky, IsletKind.Wooded, IsletKind.Wooded,
    )
    val start = random.between(0f, 2f * PI.toFloat())
    val islets = mutableListOf<Islet>()
    for ((index, kind) in kinds.withIndex()) {
        for (attempt in 0..<8) {
            val bearing = start + index * 2f * PI.toFloat() / kinds.size + random.between(-0.32f, 0.32f)
            val (radius, peak) = when (kind) {
                IsletKind.Wooded -> random.between(1.8f, 4.6f) to random.between(18f, 40f)
                IsletKind.Rocky -> random.between(0.6f, 1.4f) to random.between(28f, 50f)
                IsletKind.Sandbar -> random.between(1.0f, 2.6f) to random.between(3.2f, 5.2f)
            }
            val stretch = when (kind) {
                IsletKind.Sandbar -> random.between(0.32f, 0.55f)
                else -> random.between(0.58f, 0.92f)
            }
            val phase = FloatArray(7) { random.between(0f, 2f * PI.toFloat()) }
            // The near ring leaves open water off the island's own coast; larger islets stand farther out.
            val near = edge + 1.6f + radius * 1.6f
            val distance = near + random.between(0f, 13f) * (0.4f + radius / 7f)
            val candidate = Islet(
                kind,
                cos(bearing) * distance,
                sin(bearing) * distance,
                radius,
                radius * stretch,
                random.between(0f, PI.toFloat()),
                peak,
                phase,
            )
            // Keep every islet's shelf off the island's grid, and islets from crowding each other.
            val clear = maxOf(abs(candidate.x), abs(candidate.z)) - candidate.reach > edge + 0.6f
            val apart = islets.all { other ->
                val dx = other.x - candidate.x
                val dz = other.z - candidate.z
                sqrt(dx * dx + dz * dz) > (other.reach + candidate.reach) * 0.85f
            }
            if (clear && apart) {
                islets.add(candidate)
                break
            }
        }
    }
    placeFarIslands(random, edge, islets)
    return Archipelago(islets.toList())
}

/**
 * A far ring toward the horizon, laid out after the near ring so the near islets never move: larger islands, some
 * with high wooded peaks, that sit on the far sea as it curves toward the horizon.
 */
private fun placeFarIslands(random: SceneryRandom, edge: Float, islets: MutableList<Islet>) {
    val kinds = listOf(
        IsletKind.Wooded, IsletKind.Wooded, IsletKind.Rocky, IsletKind.Wooded, IsletKind.Sandbar,
        IsletKind.Wooded, IsletKind.Wooded, IsletKind.Rocky, IsletKind.Wooded, IsletKind.Wooded,
    )
    val start = random.between(0f, 2f * PI.toFloat())
    for ((index, kind) in kinds.withIndex()) {
        for (attempt in 0..<8) {
            val bearing = start + index * 2f * PI.toFloat() / kinds.size + random.between(-0.3f, 0.3f)
            val (radius, peak) = when (kind) {
                IsletKind.Wooded -> random.between(2.4f, 5.6f) to random.between(22f, 62f)
                IsletKind.Rocky -> random.between(0.9f, 2f) to random.between(34f, 58f)
                IsletKind.Sandbar -> random.between(1.6f, 3.2f) to random.between(3.2f, 5.2f)
            }
            val stretch = when (kind) {
                IsletKind.Sandbar -> random.between(0.32f, 0.55f)
                else -> random.between(0.55f, 0.95f)
            }
            val phase = FloatArray(7) { random.between(0f, 2f * PI.toFloat()) }
            val distance = edge + random.between(FAR_ISLANDS_FROM, FAR_ISLANDS_TO)
            val candidate = Islet(
                kind,
                cos(bearing) * distance,
                sin(bearing) * distance,
                radius,
                radius * stretch,
                random.between(0f, PI.toFloat()),
                peak,
                phase,
            )
            // Off the island's grid, inside the tiled sea so its shallows are painted, and clear of every other islet.
            val clear = maxOf(abs(candidate.x), abs(candidate.z)) - candidate.reach > edge + 0.6f
            val inSea = maxOf(abs(candidate.x), abs(candidate.z)) + candidate.reach < TILED_SEA_REACH - 1f
            val apart = islets.all { other ->
                val dx = other.x - candidate.x
                val dz = other.z - candidate.z
                sqrt(dx * dx + dz * dz) > (other.reach + candidate.reach) * 0.9f
            }
            if (clear && inSea && apart) {
                islets.add(candidate)
                break
            }
        }
    }
}

/** The far ring lies this far beyond the island's own grid. */
private const val FAR_ISLANDS_FROM = 14f
private const val FAR_ISLANDS_TO = 38f

private class LaidOut(val key: TerrainKey, val archipelago: Archipelago)

private var lastLaidOut: LaidOut? = null

/** The archipelago round this island; the last one laid out is kept, since every mesh of a scene asks for it. */
internal fun TerrainMap.archipelago(): Archipelago {
    lastLaidOut?.takeIf { it.key == key }?.let { return it.archipelago }
    return archipelagoFor(key, grid.size).also { lastLaidOut = LaidOut(key, it) }
}
