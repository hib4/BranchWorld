package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.SplitMix64
import id.branchworld.simulation.core.mix64
import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.TerrainGrid
import id.branchworld.simulation.terrain.TerrainIdentity
import id.branchworld.simulation.terrain.TerrainMap
import id.branchworld.simulation.terrain.TerrainNavigation
import kotlin.math.abs

/** Static habitat queries and rebuildable distance fields for a single island. */
class IslandEcology(val terrain: TerrainMap) {
    val grid = terrain.grid
    val navigation = TerrainNavigation(terrain)
    val identity = TerrainIdentity(terrain.key, terrain.digest)
    val reachable = navigation.reachableCells()
    val forest = reachable.filter { terrain.biome(it) == Biome.PineForest }.ifEmpty { reachable }
    private val meadow = reachable.filter { terrain.biome(it) == Biome.Meadow }.ifEmpty { reachable }
    private val fields = linkedMapOf<GridCell, IntArray>()

    /** The island's opening state, before any tick. Rebuilt from terrain once per instance. */
    val baseline: EcologyState by lazy { initialState() }

    fun initialState(): EcologyState {
        val placement = SplitMix64(mix64(terrain.key.seed.toULong() xor PLACEMENT_SALT))
        val springs = springs()
        // A large island (world generator 3) has four times the land and three times the wild forage.
        val wild = if (grid == TerrainGrid.LARGE) 3 else 1
        val patches = (
            patches(meadow, Biome.Meadow, ForageKind.Meadow, 32 * wild, springs, placement) +
                patches(forest, Biome.PineForest, ForageKind.Browse, 24 * wild, springs, placement)
            ).sortedBy { it.id }
        val animals = mutableListOf<Creature>()
        for (species in LEGACY_SPECIES) {
            val count = if (species == Species.Rabbit) 4 else 3
            val habitat = roamCells(species)
            val inHabitat = habitat.toHashSet()
            val nearSpawn = terrainDistance(navigation.spawn)
            val candidates = (habitat + reachable).distinct().sortedWith(
                compareBy<GridCell> { if (it in inHabitat) 0 else 1 }.thenBy { nearSpawn[grid.cellId(it)] },
            )
            repeat(count) {
                val cell = if (animals.isEmpty()) {
                    navigation.spawn
                } else {
                    candidates.firstOrNull { candidate -> animals.all { spacing(candidate, it.cell) >= 3 } }
                        ?: candidates.firstOrNull { candidate -> animals.none { it.cell == candidate } }
                        ?: navigation.spawn
                }
                animals.add(Creature(animals.size + 1L, species, cell))
            }
        }
        return EcologyState(
            identity,
            0,
            mix64(terrain.key.seed.toULong() xor DECISION_SALT),
            patches,
            springs,
            animals.toList(),
            animals.size + 1L,
        )
    }

    fun roamCells(species: Species): List<GridCell> = if (species == Species.Rabbit) meadow else forest

    fun terrainDistance(from: GridCell): IntArray = fields.getOrPut(from) {
        if (fields.size >= MAX_CACHED_FIELDS) fields.remove(fields.keys.first())
        navigation.distancesTo(from)
    }

    fun nearest(distance: IntArray, cells: List<GridCell>): GridCell? = cells.minByOrNull { distance[grid.cellId(it)] }

    private fun springs(): List<GridCell> {
        terrain.watershed?.let { return it.drinkingBanks.map { (x, z) -> GridCell(x, z) } }
        val distance = terrainDistance(navigation.spawn)
        val byMoisture = reachable.sortedByDescending { terrain.terrainCell(it).moisture }
        val candidates = byMoisture.take((reachable.size + 1) / 2).sortedByDescending {
            terrain.terrainCell(it).moisture - 8 * distance[grid.cellId(it)]
        }
        val first = candidates.first()
        val second = candidates.firstOrNull { spacing(first, it) >= 10 } ?: byMoisture.firstOrNull { it != first }
        return listOfNotNull(first, second).sortedBy(grid::cellId)
    }

    private fun patches(
        cells: List<GridCell>,
        biome: Biome,
        kind: ForageKind,
        limit: Int,
        springs: List<GridCell>,
        random: SplitMix64,
    ): List<ForagePatch> {
        val candidates = cells.filter { terrain.biome(it) == biome && it !in springs }
            .map {
                it to random.next()
            }.sortedWith(compareBy<Pair<GridCell, ULong>> { it.second }.thenBy { grid.cellId(it.first) })
        val patches = mutableListOf<ForagePatch>()
        for ((cell, _) in candidates) {
            if (patches.size == limit) break
            if (patches.any { spacing(cell, it.cell) < 3 }) continue
            val moisture = terrain.terrainCell(cell).moisture
            patches.add(ForagePatch(grid.cellId(cell), cell, kind, 160 + moisture / 3, 1 + moisture / 96))
        }
        return patches
    }

    private companion object {
        const val MAX_CACHED_FIELDS = 48
        const val PLACEMENT_SALT = 0xafce345db2397f51uL
        const val DECISION_SALT = 0x5bf9adf3136e9bc3uL
    }
}

private fun spacing(first: GridCell, second: GridCell) = abs(first.x - second.x) + abs(first.z - second.z)

internal fun TerrainMap.terrainCell(cell: GridCell) = checkNotNull(cellAt(cell.x, cell.z))

private fun TerrainMap.biome(cell: GridCell) = terrainCell(cell).biome
