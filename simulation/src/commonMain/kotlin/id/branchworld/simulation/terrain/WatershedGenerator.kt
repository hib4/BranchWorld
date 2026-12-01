package id.branchworld.simulation.terrain

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.mix64
import id.branchworld.simulation.terrain.IslandGenerator.coordinateHash
import id.branchworld.simulation.terrain.IslandGenerator.noise
import kotlin.math.abs

/**
 * Integer height fields, drainage, and habitat placement for versions 2 and 3. Version 3 lays the same three landscapes
 * out on a grid twice as wide: every position, radius and route length is multiplied by [k], and slopes are divided by
 * it, so the island keeps its form and heights over four times the land. At `k = 1` every expression is exactly the
 * version 2 arithmetic.
 */
internal class WatershedGenerator private constructor(private val grid: TerrainGrid) {
    /** How many cells of this grid span one cell of the classic island: 1 for worldgen 2, 2 for worldgen 3. */
    private val k = grid.size / TerrainGrid.CLASSIC.size
    private val area = grid.area

    private fun island(key: TerrainKey): TerrainMap {
        val landscape = IslandLandscape.entries[((key.seed % 3 + 3) % 3).toInt()]
        val seed = mix64(key.seed.toULong())
        for (attempt in 0uL..2uL) {
            build(key, landscape, mix64(seed + attempt), reliefVariation = true)?.let { return it }
        }
        // Each profile has a fixed relief envelope. Placement still varies with the requested seed.
        return checkNotNull(build(key, landscape, seed, reliefVariation = false)) {
            "Unable to form a connected watershed for ${key.seed}"
        }
    }

    private fun build(key: TerrainKey, landscape: IslandLandscape, seed: ULong, reliefVariation: Boolean): TerrainMap? {
        val relief = Relief(landscape, if (reliefVariation) seed else 0uL)
        val corners = IntArray((grid.size + 1) * (grid.size + 1))
        for (z in grid.min..grid.maxCorner) {
            for (x in grid.min..grid.maxCorner) {
                corners[grid.cornerIndex(x, z)] = relief.height(x, z)
            }
        }
        val heights = IntArray(area) { centerHeight(corners, x(it), z(it)) }
        val downstream = drainage(heights)
        val head = grid.cellIndex(relief.guide(HEAD_Z * k), HEAD_Z * k)
        if (heights[head] < 12) return null
        val route = buildList {
            var index = head
            while (downstream[index] >= 0 && heights[index] > 0) {
                add(index)
                index = downstream[index]
            }
            add(index)
        }
        if (route.size < 24 * k || heights[route.last()] > 0) return null
        val basin = Basin.along(route, landscape, k)
        val channels = carveChannels(route, basin.surfaces(route, heights, k), basin, landscape, seed, heights, corners)
        softenBanks(channels.bed, channels.carved)
        val cells = Array(area) { classify(it, channels, landscape, seed) }
        val props = placeProps(seed, cells, channels.retention)
        val provisional = TerrainMap(key, grid, channels.bed, cells, props)
        if (cells.none(TerrainCell::walkable)) return null
        val reachable = TerrainNavigation(provisional).reachableCells()
        if (!enoughLand(provisional, reachable)) return null
        val basinCell = route[basin.index]
        val banks = chooseBanks(provisional, reachable, channels.water, basinCell, head, seed) ?: return null
        val estuary = route[(route.lastIndex - 3 * k).coerceAtLeast(basin.last)]
        val landmarks = listOf(
            TerrainLandmark(LandmarkKind.Headwaters, x(head), z(head)),
            TerrainLandmark(LandmarkKind.Basin, x(basinCell), z(basinCell)),
            TerrainLandmark(LandmarkKind.Estuary, x(estuary), z(estuary)),
        )
        val watershed = Watershed(grid, landscape, channels.water, channels.retention, banks, landmarks)
        return TerrainMap(key, grid, channels.bed, cells, props, watershed)
    }

    /** Where along the river its basin (lake, tarn or marsh) lies, and how far it spreads up and down the route. */
    private class Basin(val index: Int, val radius: Int, val first: Int, val last: Int) {
        /** The water surface along the route: falling to the sea, level across the basin, stepping up above it. */
        fun surfaces(route: List<Int>, heights: IntArray, k: Int): IntArray {
            val surfaces = IntArray(route.size)
            for ((order, cell) in route.withIndex()) {
                val bedGrade = minOf(heights[cell], (route.lastIndex - order) * 2 / k)
                val spill = if (order == 0) bedGrade else minOf(surfaces[order - 1], bedGrade)
                surfaces[order] = if (order == route.lastIndex) 0 else spill.coerceAtLeast(2)
            }
            for (order in first..last) surfaces[order] = surfaces[last]
            for (order in first - 1 downTo 0) surfaces[order] = minOf(surfaces[order], surfaces[order + 1] + 3)
            return surfaces
        }

        companion object {
            fun along(route: List<Int>, landscape: IslandLandscape, k: Int): Basin {
                val index = when (landscape) {
                    IslandLandscape.Valley -> route.size * 42 / 100
                    IslandLandscape.Tarn -> route.size * 32 / 100
                    IslandLandscape.Marsh -> route.size * 67 / 100
                }
                val radius = when (landscape) {
                    IslandLandscape.Valley -> 3
                    IslandLandscape.Tarn -> 6
                    IslandLandscape.Marsh -> 7
                } * k
                val first = (index - radius).coerceAtLeast(2)
                val last = (index + radius).coerceAtMost(route.lastIndex - 3 * k)
                return Basin(index, radius, first, last)
            }
        }
    }

    /** The carved river bed with its water cells and how long the ground around them holds water. */
    private class Channels(
        val water: Array<WaterCell?>,
        val retention: IntArray,
        val bed: IntArray,
        val carved: BooleanArray,
    )

    private fun carveChannels(
        route: List<Int>,
        surfaces: IntArray,
        basin: Basin,
        landscape: IslandLandscape,
        seed: ULong,
        heights: IntArray,
        corners: IntArray,
    ): Channels {
        val basinFirst = basin.first
        val basinLast = basin.last
        val basinRadius = basin.radius
        val water = arrayOfNulls<WaterCell>(area)
        val retention = IntArray(area)
        val bed = corners.copyOf()
        val carved = BooleanArray(bed.size)
        val territory = channelTerritory(route)
        for (index in territory.order) {
            val cx = x(index)
            val cz = z(index)
            val owner = territory.owner[index]
            val distance = territory.distance[index]
            retention[index] = (12 - 2 * distance / k).coerceAtLeast(0)
            if (heights[index] <= 0 || owner == route.lastIndex) continue
            val kind = when {
                landscape == IslandLandscape.Marsh && owner >= basinFirst -> WaterKind.Marsh
                owner in basinFirst..basinLast -> WaterKind.Lake
                else -> WaterKind.Stream
            }
            val width = channelWidth(landscape, kind, owner, basin.index, basinRadius, route.lastIndex)
            val jaggedness = noise(seed xor BANK_SALT, cx, cz, 4 * k) / 57
            if (distance > (width + jaggedness).coerceAtLeast(1)) continue
            val next = if (distance == 0) route[owner + 1] else territory.parent[index]
            val surface = if (distance == 0) surfaces[owner] else water[next]?.surfaceTwice ?: continue
            if (distance > 1 && heights[index] > surface + 12 + width * 2) continue
            val depth = when (kind) {
                WaterKind.Stream -> if (distance == 0) 5 else 3
                WaterKind.Lake -> if (distance < 3) 7 else 4
                WaterKind.Marsh -> if (distance < 2) 4 else 2
            }
            water[index] = WaterCell(kind, surface, x(next), z(next))
            for (dz in 0..1) {
                for (dx in 0..1) {
                    val corner = grid.cornerIndex(cx + dx, cz + dz)
                    bed[corner] = minOf(bed[corner], (surface - depth) / 2)
                    carved[corner] = true
                }
            }
        }
        return Channels(water, retention, bed, carved)
    }

    private fun classify(index: Int, channels: Channels, landscape: IslandLandscape, seed: ULong): TerrainCell {
        val bed = channels.bed
        val water = channels.water
        val retention = channels.retention
        val x = x(index)
        val z = z(index)
        val a = bed[grid.cornerIndex(x, z)]
        val b = bed[grid.cornerIndex(x + 1, z)]
        val c = bed[grid.cornerIndex(x, z + 1)]
        val d = bed[grid.cornerIndex(x + 1, z + 1)]
        val low = minOf(a, b, c, d)
        val high = maxOf(a, b, c, d)
        val center = a + d
        val temperature = (
            216 - maxOf(center, 0) * 2 - abs(z) / k +
                noise(seed xor TEMPERATURE_SALT, x, z, 16 * k) / 6
            ).coerceIn(0, 255)
        val moisture = (
            105 + retention[index] * 5 - maxOf(center, 0) / 5 +
                noise(seed xor FOREST_SALT, x, z, 8 * k) / 4
            ).coerceIn(0, 255)
        val biome = when {
            water[index] != null -> Biome.Wetland
            high <= 0 -> Biome.Water
            low <= 0 || center <= 5 -> Biome.Beach
            center >= if (landscape == IslandLandscape.Tarn) 47 else 59 -> Biome.RockyUpland
            landscape == IslandLandscape.Marsh && retention[index] >= 6 && center < 15 -> Biome.Wetland
            retention[index] in 5..10 && center < 37 -> Biome.Meadow
            moisture > 118 || center > 39 -> Biome.PineForest
            else -> Biome.Meadow
        }
        return TerrainCell(
            center,
            biome,
            moisture,
            temperature,
            low > 0,
            false,
            water[index] == null && low > 0 && high - low <= 8,
        )
    }

    /** A playable island has enough reachable land, meadow and pinewood for its size. */
    private fun enoughLand(provisional: TerrainMap, reachable: List<GridCell>): Boolean {
        val land = k * k
        return reachable.size >= 350 * land &&
            reachable.count { provisional.cellAt(it.x, it.z)?.biome == Biome.Meadow } >= 75 * land &&
            reachable.count { provisional.cellAt(it.x, it.z)?.biome == Biome.PineForest } >= 55 * land
    }

    /**
     * The drinking banks: one beside the basin, one far up toward the headwaters, and on a large island more along
     * the water, so a drink is never a march across four times the land.
     */
    private fun chooseBanks(
        provisional: TerrainMap,
        reachable: List<GridCell>,
        water: Array<WaterCell?>,
        basinCell: Int,
        head: Int,
        seed: ULong,
    ): List<Pair<Int, Int>>? {
        val land = k * k
        val bankCandidates = reachable.filter {
            val cell = checkNotNull(provisional.cellAt(it.x, it.z))
            cell.biome in BANK_BIOMES && neighbors(grid.cellIndex(it.x, it.z)).any { next -> water[next] != null }
        }
        val first = bankCandidates.filter { bank ->
            reachable.count {
                abs(bank.x - it.x) + abs(bank.z - it.z) <= 5 * k &&
                    provisional.cellAt(it.x, it.z)?.biome in BANK_BIOMES
            } >= 12 * land
        }.minByOrNull { steps(grid.cellIndex(it.x, it.z), basinCell) } ?: return null
        val second = bankCandidates.filter { abs(first.x - it.x) + abs(first.z - it.z) >= 9 * k }
            .minByOrNull { steps(grid.cellIndex(it.x, it.z), head) } ?: return null
        val chosen = mutableListOf(first, second)
        if (k > 1) {
            val extras = bankCandidates.filter { bank ->
                reachable.count {
                    abs(bank.x - it.x) + abs(bank.z - it.z) <= 5 &&
                        provisional.cellAt(it.x, it.z)?.biome in BANK_BIOMES
                } >= 12
            }.sortedWith(
                compareBy<GridCell> {
                    coordinateHash(seed xor EXTRA_BANK_SALT, it.x, it.z)
                }.thenBy { grid.cellIndex(it.x, it.z) },
            )
            for (bank in extras) {
                if (chosen.size == LARGE_BANKS) break
                if (chosen.all { abs(it.x - bank.x) + abs(it.z - bank.z) >= 9 * k }) chosen.add(bank)
            }
        }
        return chosen.sortedBy { grid.cellIndex(it.x, it.z) }.map { it.x to it.z }
    }

    private fun softenBanks(elevations: IntArray, carved: BooleanArray) {
        val initial = elevations.copyOf()
        for (z in grid.min + 1..<grid.maxCorner) {
            for (x in grid.min + 1..<grid.maxCorner) {
                val index = grid.cornerIndex(x, z)
                if (carved[index] || initial[index] <= 0) continue
                for (dz in -1..1) {
                    for (dx in -1..1) {
                        val shore = grid.cornerIndex(x + dx, z + dz)
                        if (carved[shore]) {
                            elevations[index] =
                                minOf(elevations[index], initial[shore] + 4 + abs(dx) + abs(dz))
                        }
                    }
                }
            }
        }
    }

    private inner class ChannelTerritory {
        val owner = IntArray(area) { -1 }
        val distance = IntArray(area)
        val parent = IntArray(area)
        val order = IntArray(area)
    }

    /** Fill banks outward from the whole channel. Every wet tile points toward an existing outlet. */
    private fun channelTerritory(route: List<Int>): ChannelTerritory = ChannelTerritory().apply {
        for ((source, index) in route.withIndex()) {
            owner[index] = source
            order[source] = index
        }
        var end = route.size
        for (index in order.indices) {
            val cell = order[index]
            visitNeighbors(cell) { next ->
                if (owner[next] < 0) {
                    owner[next] = owner[cell]
                    distance[next] = distance[cell] + 1
                    parent[next] = cell
                    order[end++] = next
                }
            }
        }
    }

    private fun channelWidth(
        landscape: IslandLandscape,
        kind: WaterKind,
        order: Int,
        basin: Int,
        radius: Int,
        end: Int,
    ): Int = when (kind) {
        WaterKind.Stream -> if (order < 5 * k) {
            1
        } else if (order >= end - 5 * k) {
            3
        } else {
            2
        }

        WaterKind.Lake -> {
            val widest = (if (landscape == IslandLandscape.Tarn) 7 else 4) * k
            (widest - abs(order - basin) * (widest - 1) / radius).coerceAtLeast(1)
        }

        WaterKind.Marsh -> (6 * k - abs(order - basin) / 3).coerceIn(2, 6 * k)
    }

    /** Version 3 holds about three times the trees and stones: denser stands would only crowd the larger meadows. */
    private val pineLimit = if (k == 1) 82 else 240
    private val rockLimit = if (k == 1) 37 else 110

    private fun placeProps(seed: ULong, cells: Array<TerrainCell>, retention: IntArray): List<TerrainProp> {
        val ranked = cells.indices.filter {
            val cell = cells[it]
            cell.walkable && ((cell.biome == Biome.PineForest && retention[it] <= 5) || cell.biome == Biome.RockyUpland)
        }.sortedWith(
            compareBy<Int> {
                coordinateHash(seed xor PROPS_SALT, x(it), z(it))
            }.thenBy { it },
        )
        val placed = ArrayList<TerrainProp>()
        var pines = 0
        var rocks = 0
        for (index in ranked) {
            val cell = cells[index]
            if (!cell.walkable) continue
            val x = x(index)
            val z = z(index)
            val kind = if (cell.biome == Biome.PineForest) PropKind.Pine else PropKind.Rock
            if ((kind == PropKind.Pine && pines >= pineLimit) || (kind == PropKind.Rock && rocks >= rockLimit)) continue
            val spacing = if (kind == PropKind.Pine) 3 else 4
            if (placed.any { abs(x - it.x) + abs(z - it.z) < spacing }) continue
            val draw = coordinateHash(seed xor VARIATION_SALT, x, z)
            val size = if (kind == PropKind.Pine) 62 + (draw % 66uL).toInt() else 74 + (draw % 69uL).toInt()
            placed.add(TerrainProp(kind, x, z, size, ((draw shr 16) % 360uL).toInt()))
            cells[index] = cell.copy(occupied = true, walkable = false)
            if (kind == PropKind.Pine) pines++ else rocks++
        }
        return placed.sortedWith(compareBy(TerrainProp::z, TerrainProp::x))
    }

    /** Priority flood visits low spill levels first. Cell IDs resolve ties across targets. */
    private fun drainage(heights: IntArray): IntArray {
        val downstream = IntArray(area) { UNVISITED }
        val queue = FloodQueue()
        for (index in heights.indices) {
            if (x(index) in grid.min + 1..<grid.max && z(index) in grid.min + 1..<grid.max) continue
            downstream[index] = -1
            queue.add(heights[index], index)
        }
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            val index = next % area
            val level = next / area + TerrainMap.MIN_ELEVATION * 2
            visitNeighbors(index) { neighbor ->
                if (downstream[neighbor] == UNVISITED) {
                    downstream[neighbor] = index
                    queue.add(maxOf(heights[neighbor], level), neighbor)
                }
            }
        }
        return downstream
    }

    private inner class FloodQueue {
        private val heap = IntArray(area)
        private var size = 0

        fun isNotEmpty() = size != 0

        fun add(height: Int, index: Int) {
            val value = (height - TerrainMap.MIN_ELEVATION * 2) * area + index
            var child = size++
            while (child > 0) {
                val parent = (child - 1) / 2
                if (heap[parent] <= value) break
                heap[child] = heap[parent]
                child = parent
            }
            heap[child] = value
        }

        fun removeFirst(): Int {
            val first = heap[0]
            val value = heap[--size]
            var parent = 0
            while (parent * 2 + 1 < size) {
                val left = parent * 2 + 1
                val right = left + 1
                val smallest = if (right < size && heap[right] < heap[left]) right else left
                if (heap[smallest] >= value) break
                heap[parent] = heap[smallest]
                parent = smallest
            }
            heap[parent] = value
            return first
        }
    }

    private inner class Relief(private val landscape: IslandLandscape, private val seed: ULong) {
        private val offset = noise(seed xor RELIEF_SALT, -9, 7, 16) / 24 * k
        private val radius = noise(seed xor RELIEF_SALT, 13, 22, 16) / 28

        fun guide(z: Int): Int {
            val phase = (z + 24 * k).coerceIn(0, 56 * k)
            val s = when {
                phase < 17 * k -> -7 * k + phase * 8 / 17
                phase < 31 * k -> k + (phase - 17 * k) * 6 / 14
                phase < 44 * k -> 7 * k - (phase - 31 * k) * 9 / 13
                else -> -2 * k - (phase - 44 * k) / 3
            }
            return offset + when (landscape) {
                IslandLandscape.Marsh -> -s - 4 * k
                IslandLandscape.Tarn -> -s / 2 + 4 * k
                IslandLandscape.Valley -> s
            }
        }

        fun height(x: Int, z: Int): Int {
            if (x == grid.min || x == grid.maxCorner || z == grid.min || z == grid.maxCorner) {
                return TerrainMap.MIN_ELEVATION
            }
            val crag = noise(seed xor RELIEF_SALT, x, z, 8 * k)
            val coarse = noise(seed xor COAST_SALT, x, z, 16 * k)
            // The larger island gains a finer octave, so its ground is more varied rather than only stretched.
            val fine = if (k == 1) 0 else noise(seed xor FINE_SALT, x, z, 8) / 40
            val form = when (landscape) {
                IslandLandscape.Valley -> maxOf(
                    mound(x, z, -8, -4, 23 + radius / 2, 28, 34),
                    mound(x, z, 11, -4, 20, 25, 34),
                ) + ridge(x, z, -12, -10, 13, 16, 10)

                IslandLandscape.Tarn -> maxOf(
                    mound(x, z, -9, -6, 23, 25 + radius / 2, 39),
                    mound(x, z, 13, 3, 18, 24, 27),
                ) + ridge(x, z, -13, -13, 11, 10, 12) + ridge(x, z, 14, -10, 10, 12, 16)

                IslandLandscape.Marsh -> maxOf(
                    mound(x, z, -10, -2, 19 + radius / 2, 28, 26),
                    mound(x, z, 7, -12, 22, 17, 33),
                    mound(x, z, 19, 11, 11, 17, 22),
                    mound(x, z, 13, 20, 13, 12, 13),
                ) - ridge(x, z, 10, 15, 12, 15, 19)
            }
            val natural = form + coarse / 18 + crag / 29 + fine
            val distance = abs(x - guide(z))
            val grade = maxOf(0, (22 * k - z) * 2 / (3 * k))
            val valley = grade + maxOf(0, distance - k) * 2 / k
            // A continuous apron around the headwaters lets the channel fall down the
            // island's long axis. Taper the apron back into the profile's coast and ridges.
            val apron = valley - maxOf(0, distance - 7 * k) * 7 / k - maxOf(0, -20 * k - z) * 9 / k -
                maxOf(0, z - 16 * k) * 4 / k
            return minOf(maxOf(natural, apron), valley).coerceIn(TerrainMap.MIN_ELEVATION, TerrainMap.MAX_ELEVATION)
        }

        private fun ridge(x: Int, z: Int, cx: Int, cz: Int, rx: Int, rz: Int, height: Int) =
            mound(x, z, cx, cz, rx, rz, height).coerceAtLeast(0)

        /** A dome given in classic-island cells; [k] scales its centre and radii to this grid. */
        private fun mound(x: Int, z: Int, cx: Int, cz: Int, rx0: Int, rz0: Int, height: Int): Int {
            val dx = x - cx * k
            val dz = z - cz * k
            val rx = rx0 * k
            val rz = rz0 * k
            val radial = 1024 * dx * dx / (rx * rx) + 1024 * dz * dz / (rz * rz)
            return (1024 - radial) * height / 1024
        }
    }

    private fun centerHeight(corners: IntArray, x: Int, z: Int): Int =
        corners[grid.cornerIndex(x, z)] + corners[grid.cornerIndex(x + 1, z + 1)]

    private fun neighbors(index: Int) = buildList(4) { visitNeighbors(index) { add(it) } }

    private inline fun visitNeighbors(index: Int, visit: (Int) -> Unit) {
        val x = x(index)
        val z = z(index)
        if (grid.contains(x - 1, z)) visit(index - 1)
        if (grid.contains(x + 1, z)) visit(index + 1)
        if (grid.contains(x, z - 1)) visit(index - grid.size)
        if (grid.contains(x, z + 1)) visit(index + grid.size)
    }

    private fun steps(from: Int, to: Int): Int = abs(x(from) - x(to)) + abs(z(from) - z(to))
    private fun x(index: Int) = grid.min + index % grid.size
    private fun z(index: Int) = grid.min + index / grid.size

    companion object {
        fun generate(key: TerrainKey): TerrainMap = WatershedGenerator(TerrainGrid.of(key.worldgenVersion)).island(key)

        private val BANK_BIOMES = setOf(Biome.Meadow, Biome.PineForest)
        private const val HEAD_Z = -15
        private const val UNVISITED = -2
        private const val RELIEF_SALT = 0x916e69f4c8a5b733uL
        private const val COAST_SALT = 0xadc0baa1482357f5uL
        private const val FINE_SALT = 0x7a3c1e5bd2f40968uL
        private const val BANK_SALT = 0xd1748e7557f8b3f9uL
        private const val FOREST_SALT = 0x3794bef2555a07bduL
        private const val TEMPERATURE_SALT = 0x4c76323960ebc84duL
        private const val PROPS_SALT = 0x39761e04bf6e2e11uL
        private const val VARIATION_SALT = 0xf5f92db9c7bdc635uL
        private const val EXTRA_BANK_SALT = 0x2b7e151628aed2a6uL

        /** Drinking banks on a world generator 3 island. */
        private const val LARGE_BANKS = 6
    }
}
