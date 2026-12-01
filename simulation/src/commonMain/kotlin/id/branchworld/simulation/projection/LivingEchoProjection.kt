package id.branchworld.simulation.projection

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.RegionalWater
import id.branchworld.simulation.ecology.environment.rainCovers
import id.branchworld.simulation.ecology.environment.rooted
import id.branchworld.simulation.ecology.fire.ScarKind
import id.branchworld.simulation.ecology.fire.Succession
import id.branchworld.simulation.ecology.fire.successionAt
import id.branchworld.simulation.ecology.settlement.Settlement
import id.branchworld.simulation.ecology.settlement.Structure
import id.branchworld.simulation.ecology.settlement.StructureKind
import id.branchworld.simulation.ecology.settlement.VillageState
import id.branchworld.simulation.terrain.TerrainMap
import id.branchworld.simulation.terrain.Watershed
import kotlin.math.abs

/**
 * Where the two reconstructed histories differ at the same moment: changed [sites], and in a living world the
 * [others], every animal the other history holds at that moment, drawn faintly beside this history's own.
 */
data class LivingEchoProjection(val sites: List<EchoSite>, val others: List<EchoCreature> = emptyList()) {
    val isEmpty get() = sites.isEmpty() && others.isEmpty()
}

/** An animal of the other history, where it stands at the compared moment. */
data class EchoCreature(val species: Species, val ground: GroundPoint, val juvenile: Boolean)

/** Structures range from -1 burned to 3 enlarged. Household values count members at home. */
enum class EchoKind { Bank, Field, Grove, Homes, WetGround, Well, Clearing, Household, Burned, Stand }

/** Ground stages run from untouched (0) through active fire (1) to scrub (4). */
private fun EcologyState.burnedGround(): Map<Int, Int> = buildMap {
    val fire = fire ?: return@buildMap
    for (scar in fire.scars) if (scar.kind == ScarKind.Burned) put(scar.tile, 2 + successionAt(tick - scar.at).ordinal)
    for (tile in fire.burning) put(tile.tile, 1)
}

/** Pine stages run from charred (0) and felled (1) through young growth (2) to standing (3). */
private fun EcologyState.changedStands(): Map<Int, Int> = fire?.stands.orEmpty().associate { stand ->
    val stage = when (successionAt(tick - stand.at)) {
        Succession.Ash, Succession.Meadow -> if (stand.kind == ScarKind.Felled) 1 else 0
        Succession.Scrub -> 2
        Succession.Grove -> 3
    }
    stand.prop to stage
}

data class EchoSite(val kind: EchoKind, val ground: GroundPoint, val here: Int, val other: Int)

internal fun livingEcho(terrain: TerrainMap, visible: EcologyState, alternate: EcologyState): LivingEchoProjection {
    val echo = EchoComparison(terrain, visible, alternate)
    echo.compareGroves()
    if (visible.fire != alternate.fire) echo.compareFire()
    echo.compareSettlements()
    echo.compareVillages()
    echo.compareWetGround()
    return LivingEchoProjection(
        echo.sites.sortedWith(compareBy({ it.kind }, { it.ground.z }, { it.ground.x })),
        alternate.echoCreatures(terrain, except = visible),
    )
}

/** The places where the shown history ([visible]) and the other one ([alternate]) differ, in a fixed order. */
private class EchoComparison(val terrain: TerrainMap, val visible: EcologyState, val alternate: EcologyState) {
    val grid = terrain.grid
    val sites = mutableListOf<EchoSite>()

    private fun changed(kind: EchoKind, cell: GridCell, here: Int, other: Int) {
        if (here != other) sites.add(EchoSite(kind, cell.project(terrain), here, other))
    }

    fun compareGroves() {
        fun grove(state: EcologyState) = state.patches.filter { it.planted }.associate {
            it.cell to if (it.rooted()) 2 else 1
        }
        val localGrove = grove(visible)
        val otherGrove = grove(alternate)
        for (cell in localGrove.keys + otherGrove.keys) {
            changed(EchoKind.Grove, cell, localGrove[cell] ?: 0, otherGrove[cell] ?: 0)
        }
    }

    fun compareFire() {
        val localScars = visible.burnedGround()
        val otherScars = alternate.burnedGround()
        for (tile in localScars.keys + otherScars.keys) {
            changed(EchoKind.Burned, grid.tileCell(tile), localScars[tile] ?: 0, otherScars[tile] ?: 0)
        }
        val localStands = visible.changedStands()
        val otherStands = alternate.changedStands()
        for (index in localStands.keys + otherStands.keys) {
            val prop = terrain.prop(index)
            changed(EchoKind.Stand, GridCell(prop.x, prop.z), localStands[index] ?: 3, otherStands[index] ?: 3)
        }
    }

    fun compareSettlements() {
        val localSettlements = visible.settlements?.sites.orEmpty().associateBy { it.center }
        val otherSettlements = alternate.settlements?.sites.orEmpty().associateBy { it.center }
        for (center in localSettlements.keys + otherSettlements.keys) {
            compareSettlement(localSettlements[center], otherSettlements[center])
        }
    }

    private fun compareSettlement(local: Settlement?, other: Settlement?) {
        val a = local?.welfare
        val b = other?.welfare
        val bank = a?.bank ?: b?.bank
        val field = local?.field ?: other?.field
        if (bank != null && (a?.water != b?.water || a?.unmet != b?.unmet || a?.bank != b?.bank)) {
            if (b != null && a != null && a.bank != b.bank) {
                changed(EchoKind.Bank, a.bank, a.water + 1, 0)
                changed(EchoKind.Bank, b.bank, 0, b.water + 1)
            } else {
                val here = a?.let { it.water - it.unmet } ?: 0
                val there = b?.let { it.water - it.unmet } ?: 0
                changed(EchoKind.Bank, bank, here, there)
            }
        }
        if (field != null) changed(EchoKind.Field, field, a?.cropYield ?: 0, b?.cropYield ?: 0)
        if (visible.settlements?.village == null && alternate.settlements?.village == null) {
            val localHomes = local?.lots.orEmpty().take(local?.homes ?: 0)
            val otherHomes = other?.lots.orEmpty().take(other?.homes ?: 0)
            for (lot in (localHomes + otherHomes).distinct()) {
                changed(EchoKind.Homes, lot, if (lot in localHomes) 1 else 0, if (lot in otherHomes) 1 else 0)
            }
        }
    }

    fun compareVillages() {
        val localVillage = visible.settlements?.village
        val otherVillage = alternate.settlements?.village
        if (localVillage != null || otherVillage != null) {
            fun built(village: VillageState?) = village?.structures.orEmpty()
                .filter { it.kind != StructureKind.Field }
                .associate { (it.kind to it.cell) to it.echoStage() }
            val localBuilt = built(localVillage)
            val otherBuilt = built(otherVillage)
            for (key in (localBuilt.keys + otherBuilt.keys).distinct()) {
                val kind = when (key.first) {
                    StructureKind.Home -> EchoKind.Homes
                    StructureKind.Well -> EchoKind.Well
                    StructureKind.Clearing, StructureKind.Field -> EchoKind.Clearing
                }
                changed(kind, key.second, localBuilt[key] ?: 0, otherBuilt[key] ?: 0)
            }
            fun families(village: VillageState?): Map<GridCell, Int> {
                val homes = village?.structures.orEmpty().associateBy { it.id }
                return village?.households.orEmpty().filter { it.active }
                    .mapNotNull { household -> homes[household.home]?.let { it.cell to household.members } }.toMap()
            }
            val localFamilies = families(localVillage)
            val otherFamilies = families(otherVillage)
            for (cell in (localFamilies.keys + otherFamilies.keys).distinct()) {
                changed(EchoKind.Household, cell, localFamilies[cell] ?: 0, otherFamilies[cell] ?: 0)
            }
        }
    }

    fun compareWetGround() {
        val localPools = visible.shaping?.pools.orEmpty()
        val otherPools = alternate.shaping?.pools.orEmpty()
        if (localPools != otherPools) {
            fun held(pools: List<RegionalWater>, cell: GridCell) =
                pools.filter { grid.rainCovers(it.region, cell) }.maxOfOrNull { it.retained } ?: 0

            // Points along real wet banks, spaced to leave the rest of the landscape readable.
            val watershed = terrain.watershed
            if (watershed != null) {
                for (z in grid.min..grid.max step 2) {
                    for (x in grid.min..grid.max step 2) {
                        if (terrain.cellAt(x, z)?.walkable != true) continue
                        if (watershed.dryAround(x, z)) continue
                        val cell = GridCell(x, z)
                        val here = held(localPools, cell)
                        val there = held(otherPools, cell)
                        if (abs(here - there) >= 16) changed(EchoKind.WetGround, cell, here, there)
                    }
                }
            }
        }
    }
}

private fun Structure.echoStage() = when {
    burnedAt != null && !complete -> -1
    !complete && level == 1 -> 1
    complete && level >= 2 -> 3
    else -> 2
}

/**
 * The animals of a living world's [EcologyState] that the shown history ([except]) does not hold where they stand:
 * ones it lost or never had, or that wandered elsewhere. These are the other history's faint figures; earlier rule
 * sets have none.
 */
internal fun EcologyState.echoCreatures(terrain: TerrainMap, except: EcologyState): List<EchoCreature> {
    if (life == null) return emptyList()
    val here = except.creatures.mapTo(HashSet()) { Triple(it.id, it.species, it.cell) }
    return creatures.filter { Triple(it.id, it.species, it.cell) !in here }
        .map { EchoCreature(it.species, it.cell.project(terrain), juvenile = tick < it.matureAt) }
}

/** No water at the cell or at any of its four neighbours. */
private fun Watershed.dryAround(x: Int, z: Int) = waterAt(x, z) == null && waterAt(x + 1, z) == null &&
    waterAt(x - 1, z) == null && waterAt(x, z + 1) == null && waterAt(x, z - 1) == null
