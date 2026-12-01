package id.branchworld.simulation.terrain

import id.branchworld.simulation.core.Fnv64
import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class TerrainKey(val seed: Long, val worldgenVersion: Int = 1)

enum class Biome(internal val id: Int) {
    Water(0),
    Beach(1),
    Meadow(2),
    PineForest(3),
    RockyUpland(4),
    Wetland(5),
}

enum class PropKind(internal val id: Int) { Pine(1), Rock(2) }

/** Land means the entire cell is above sea level. Mixed beach cells form the shoreline. */
data class TerrainCell(
    val elevationTwice: Int,
    val biome: Biome,
    val moisture: Int,
    val temperature: Int,
    val land: Boolean,
    val occupied: Boolean,
    val walkable: Boolean,
)

data class TerrainProp(val kind: PropKind, val x: Int, val z: Int, val scalePercent: Int, val yawDegrees: Int)

/** Coordinates address cells in [grid.min, grid.max] or corners in [grid.min, grid.maxCorner]. */
class TerrainMap internal constructor(
    val key: TerrainKey,
    val grid: TerrainGrid,
    private val elevations: IntArray,
    private val cells: Array<TerrainCell>,
    private val props: List<TerrainProp>,
    val watershed: Watershed? = null,
) {
    val propCount: Int get() = props.size
    val digest: ULong = digestTerrain()

    fun prop(index: Int): TerrainProp = props[index]

    init {
        require(cells.size == grid.area && elevations.size == (grid.size + 1) * (grid.size + 1))
    }

    fun cellAt(x: Int, z: Int): TerrainCell? = if (grid.contains(x, z)) cells[grid.cellIndex(x, z)] else null

    fun cornerElevation(x: Int, z: Int): Int {
        require(x in grid.min..grid.maxCorner && z in grid.min..grid.maxCorner)
        return elevations[grid.cornerIndex(x, z)]
    }

    fun canStep(x: Int, z: Int, toX: Int, toZ: Int): Boolean {
        val from = cellAt(x, z) ?: return false
        val to = cellAt(toX, toZ) ?: return false
        return abs(x - toX) + abs(z - toZ) == 1 && from.walkable && to.walkable &&
            abs(from.elevationTwice - to.elevationTwice) <= MAX_EDGE_RISE_TWICE
    }

    private fun digestTerrain(): ULong = Fnv64().apply {
        addInt(key.worldgenVersion)
        addLong(key.seed.toULong())
        addInt(grid.size)
        elevations.forEach(::addInt)
        for (cell in cells) {
            addInt(cell.elevationTwice)
            addInt(cell.biome.id)
            addInt(cell.moisture)
            addInt(cell.temperature)
            addInt(if (cell.land) 1 else 0)
            addInt(if (cell.occupied) 1 else 0)
            addInt(if (cell.walkable) 1 else 0)
        }
        addInt(props.size)
        for (prop in props) {
            addInt(prop.kind.id)
            addInt(prop.x)
            addInt(prop.z)
            addInt(prop.scalePercent)
            addInt(prop.yawDegrees)
        }
        watershed?.writeDigest(this)
    }.value

    companion object {
        const val MIN_ELEVATION = -24
        const val MAX_ELEVATION = 42
        private const val MAX_EDGE_RISE_TWICE = 12
    }
}
