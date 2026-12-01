package id.branchworld.simulation.ecology.environment

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.settlement.SETTLEMENT_TURN
import id.branchworld.simulation.terrain.TerrainGrid
import id.branchworld.simulation.terrain.TerrainMap
import kotlinx.serialization.Serializable

internal const val OPENING_DRY_END = 480L
internal const val SHOWER_LENGTH = 120L
internal const val REFILL_RECHARGE = 96
internal const val LOW_BANK_STAGE = 32
private const val WATER_LIMIT = 120

@Serializable
data class ShapingState(
    val spent: Boolean = false,
    val refilledSpell: Long = 0,
    val warningAt: Long? = null,
    val shower: CalledShower? = null,
    val pools: List<RegionalWater> = emptyList(),
) {
    fun advance(tick: Long, environment: Environment, soils: List<RainGround>): ShapingState {
        val shower = shower?.takeIf { tick - it.startedAt < SHOWER_LENGTH }
        val refill = environment.weather == Weather.Rain && checkNotNull(environment.recharge) >= REFILL_RECHARGE &&
            environment.nextChange != refilledSpell
        val pools = if (tick % 10L != 0L || (shower == null && pools.isEmpty())) {
            pools
        } else {
            buildList {
                for (region in soils.indices) {
                    val held = pools.firstOrNull { it.region == region }?.retained ?: 0
                    val water = if (shower?.region == region) {
                        (held + soils[region].infiltration).coerceAtMost(WATER_LIMIT)
                    } else {
                        (held - 2).coerceAtLeast(0)
                    }
                    if (water > 0) add(RegionalWater(region, water))
                }
            }
        }
        if (!refill && shower == this.shower && pools == this.pools) return this
        return copy(
            spent = if (refill) false else spent,
            refilledSpell = if (refill) environment.nextChange else refilledSpell,
            shower = shower,
            pools = pools,
        )
    }

    fun validate(tick: Long, chapter: Boolean, regionCount: Int) {
        require(refilledSpell >= 0 && (refilledSpell <= tick || refilledSpell - tick <= 360))
        require(
            warningAt == null || (chapter && warningAt in SETTLEMENT_TURN..tick && warningAt % SETTLEMENT_TURN == 0L),
        )
        require(
            shower?.let {
                it.region in 0..<regionCount && it.startedAt in 1..tick &&
                    tick - it.startedAt < SHOWER_LENGTH
            } != false,
        )
        require(pools.size <= regionCount && pools.zipWithNext().all { (a, b) -> a.region < b.region })
        require(pools.all { it.region in 0..<regionCount && it.retained in 1..WATER_LIMIT })
    }
}

@Serializable
data class CalledShower(val region: Int, val startedAt: Long)

@Serializable
data class RegionalWater(val region: Int, val retained: Int)

data class RainGround(val available: Boolean, val infiltration: Int)
enum class ShapeBlock { AwaitWarning, Spent, AlreadyRaining, NoGround, NoSites, Reserved, AlreadyProtected, NoFuel }
data class ShapePreview(
    val sites: List<GridCell>,
    val field: GridCell?,
    val bank: GridCell?,
    val blocked: ShapeBlock?,
    /** Rules v11: the cells a firebreak would clear. */
    val cut: List<GridCell> = emptyList(),
)

/** A shower or pool wets its region and a two-cell margin around it. */
internal fun TerrainGrid.rainCovers(region: Int, cell: GridCell): Boolean {
    val x = min + region % TerrainGrid.REGIONS_ACROSS * regionSize
    val z = min + region / TerrainGrid.REGIONS_ACROSS * regionSize
    return cell.x in x - 2..x + regionSize + 1 && cell.z in z - 2..z + regionSize + 1
}

internal fun rainGround(terrain: TerrainMap, region: Int): RainGround {
    val watershed = checkNotNull(terrain.watershed)
    var cells = 0
    var retention = 0
    val grid = terrain.grid
    val left = grid.min + region % TerrainGrid.REGIONS_ACROSS * grid.regionSize
    val top = grid.min + region / TerrainGrid.REGIONS_ACROSS * grid.regionSize
    for (z in top - 2..top + grid.regionSize + 1) {
        for (x in left - 2..left + grid.regionSize + 1) {
            if (terrain.cellAt(x, z)?.walkable != true) continue
            cells++
            retention += watershed.retentionAt(x, z)
        }
    }
    return RainGround(available = cells > 0, infiltration = if (cells == 0) 0 else 8 + retention / cells / 3)
}

internal fun ForagePatch.rooted() = planted && biomass >= rootBiomass()

internal fun ForagePatch.availableBrowse(protectRoots: Boolean): Int =
    if (protectRoots && planted) (biomass - rootBiomass()).coerceAtLeast(0) else biomass

private fun ForagePatch.rootBiomass() = (capacity + 1) / 2

internal class GrowingConditions(
    private val terrain: TerrainMap,
    private val base: Int,
    private val pools: List<RegionalWater>,
    patches: List<ForagePatch>,
) {
    private val grid = terrain.grid
    private val roots = patches.filter(ForagePatch::rooted).mapTo(HashSet(), ForagePatch::cell)

    fun stage(cell: GridCell): Int {
        var held = 0
        for (pool in pools) {
            if (grid.rainCovers(pool.region, cell)) held = maxOf(held, pool.retained)
        }
        return (base + held).coerceAtMost(255)
    }

    fun moisture(cell: GridCell): Int {
        val soil = terrain.soilMoisture(cell, stage(cell))
        if (roots.isEmpty()) return soil
        for (dz in -2..2) {
            val reach = 2 - kotlin.math.abs(dz)
            for (dx in -reach..reach) {
                if (GridCell(cell.x + dx, cell.z + dz) in roots) return (soil + 8).coerceAtMost(255)
            }
        }
        return soil
    }
}

internal fun IslandEcology.drinkingBank(center: GridCell, springs: List<GridCell>): GridCell? =
    nearest(terrainDistance(center), springs)
