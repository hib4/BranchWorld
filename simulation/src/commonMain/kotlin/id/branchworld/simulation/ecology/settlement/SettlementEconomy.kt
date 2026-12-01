package id.branchworld.simulation.ecology.settlement

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.environment.GrowingConditions
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.environment.availableBrowse
import id.branchworld.simulation.ecology.environment.cropPerWorker
import id.branchworld.simulation.ecology.environment.drinkingBank
import id.branchworld.simulation.ecology.environment.soilMoisture
import id.branchworld.simulation.ecology.terrainCell
import id.branchworld.simulation.terrain.Biome
import kotlin.math.abs

/** One active cohort. The second site is its last opportunity to relocate. */
internal class SettlementEconomy(private val island: IslandEcology) {
    private val grid = island.grid
    private val terrain = island.terrain
    private val plots = island.reachable.toHashSet()
    private val uplands = island.reachable.filter { biome(it) == Biome.RockyUpland }

    fun advance(
        state: SettlementWorld,
        tick: Long,
        weather: Weather,
        patches: MutableList<ForagePatch>,
        springs: List<GridCell>,
        recharge: Int? = null,
        conditions: GrowingConditions? = null,
    ): SettlementWorld {
        if (tick % SETTLEMENT_TURN != 0L) return state
        if (state.sites.isEmpty()) {
            val site = found(1, tick, 4, patches, springs, emptyList()) ?: return state
            val opening = site.withWater(springs, conditions)
            return state.copy(
                sites = listOf(opening),
                events = listOf(opening.event(tick, SettlementEventKind.Founded, 4)),
            )
        }
        val previous = state.sites.last()
        if (previous.residents == 0) return state
        val local = patches.indices.filter { grid.region(patches[it].cell) == grid.region(previous.center) }
        val demand = previous.residents * 2
        val farmers = if (previous.food < demand) (previous.residents * 3 + 3) / 4 else (previous.residents + 1) / 2
        val lumberers = (previous.residents - farmers + 1) / 2
        val miners = previous.residents - farmers - lumberers
        val welfare = previous.welfare?.let {
            it.collect(tick, previous.residents, checkNotNull(conditions).stage(it.bank))
        }
        val fieldWorkers = if ((welfare?.unmet ?: 0) > 0) (farmers - 1).coerceAtLeast(0) else farmers
        val labor = SettlementLabor(fieldWorkers, lumberers, miners)
        val harvest = harvest(patches, local, ForageKind.Meadow, farmers * 2, STOCK_LIMIT - previous.food + demand)
        val woodland = local.count {
            patches[it].kind == ForageKind.Browse &&
                patches[it].biomass > patches[it].capacity / 4
        }
        val gatheredWood = harvest(
            patches,
            local,
            ForageKind.Browse,
            lumberers * (2 + minOf(6, woodland / 2)),
            STOCK_LIMIT - previous.wood,
            protectRoots = conditions != null,
        )
        val quarried = minOf(previous.stoneRemaining, miners * 4, STOCK_LIMIT - previous.stone)
        val produced = if (conditions == null) {
            cropYield(previous.field, fieldWorkers, weather, recharge)
        } else {
            fieldWorkers * cropPerWorker(conditions.moisture(previous.field))
        }
        val availableFood = previous.food + produced + harvest
        val shortage = if (availableFood < demand) minOf(3, previous.shortage + 1) else 0
        val surplus = if (availableFood - demand >= demand * 2) minOf(3, previous.surplus + 1) else 0
        var updated = previous.copy(
            food = (availableFood - demand).coerceIn(0, STOCK_LIMIT),
            wood = previous.wood + gatheredWood,
            stone = previous.stone + quarried,
            stoneRemaining = previous.stoneRemaining - quarried,
            shortage = shortage,
            surplus = surplus,
            labor = labor,
            foodBalance = produced + harvest - demand,
            welfare = welfare?.copy(cropYield = produced),
        )
        val events = mutableListOf<SettlementEvent>()
        if (shortage > 0 && state.events.none { it.siteId == previous.id && it.kind == SettlementEventKind.Shortage }) {
            events.add(previous.event(tick, SettlementEventKind.Shortage, demand - availableFood))
        }
        updated = updated.grown(tick, demand, events)
        val sites = state.sites.dropLast(1).toMutableList()
        if (shortage == 3) {
            val next = if (previous.id == 1) found(2, tick, updated.residents, patches, springs, state.sites) else null
            if (next != null) {
                sites.add(updated.copy(residents = 0, food = 0, wood = 0, stone = 0, labor = SettlementLabor()))
                sites.add(
                    next.withWater(
                        springs,
                        conditions,
                    ).copy(food = updated.food, wood = updated.wood, stone = updated.stone),
                )
                events.add(previous.event(tick, SettlementEventKind.Relocated, next.id))
                events.add(previous.event(tick, SettlementEventKind.Abandoned))
                events.add(next.event(tick, SettlementEventKind.Founded, next.residents))
            } else {
                sites.add(updated.shrunk(tick, events))
            }
        } else {
            sites.add(updated)
        }
        return SettlementWorld(
            sites,
            if (events.isEmpty()) state.events else state.events + events,
            state.gatheredFood + harvest,
            state.gatheredWood + gatheredWood,
        )
    }

    /** A crowded, well-stocked settlement builds a home; a long surplus brings a new resident if there is room. */
    private fun Settlement.grown(tick: Long, demand: Int, events: MutableList<SettlementEvent>): Settlement {
        var updated = this
        val crowded = updated.residents == updated.homes * HOME_CAPACITY && updated.homes < MAXIMUM_HOMES
        val stocked = updated.wood >= 24 && updated.stone >= 12 && updated.food >= demand * 2
        if (crowded && stocked) {
            updated = updated.copy(homes = updated.homes + 1, wood = updated.wood - 24, stone = updated.stone - 12)
            events.add(updated.event(tick, SettlementEventKind.Expanded, updated.homes))
        }
        if (updated.surplus == 3 && updated.residents < updated.homes * HOME_CAPACITY) {
            updated = updated.copy(residents = updated.residents + 1, surplus = 0)
        }
        return updated
    }

    /** A settlement with nowhere to move loses a resident to a long shortage, and is abandoned when none remain. */
    private fun Settlement.shrunk(tick: Long, events: MutableList<SettlementEvent>): Settlement {
        var updated = copy(residents = residents - 1)
        if (updated.residents == 0) {
            updated = updated.copy(labor = SettlementLabor())
            events.add(updated.event(tick, SettlementEventKind.Abandoned))
        }
        return updated
    }

    /** Founding sites in preference order: near a chosen pasture, or by the nearest spring and the most meadow. */
    private fun foundingCandidates(
        patches: List<ForagePatch>,
        springs: List<GridCell>,
        previous: List<Settlement>,
        blocked: Set<GridCell>,
        near: GridCell?,
    ): Sequence<Pair<GridCell, Int>> {
        val localFood = patches.asSequence().filter { it.kind == ForageKind.Meadow }
            .groupBy { grid.region(it.cell) }.mapValues { (_, forage) -> forage.sumOf { it.biomass } }
        val distances = springs.map(island::terrainDistance)
        return if (near != null) {
            // Rules v10 pasture settlement: as close to the chosen pasture as the ground allows.
            island.reachable.asSequence()
                .filter { it !in blocked && suitable(it) && previous.none { site -> distance(it, site.center) < 12 } }
                .map { it to distance(it, near) }.filter { it.second <= 10 }
                .sortedWith(compareBy<Pair<GridCell, Int>> { it.second }.thenBy { grid.cellId(it.first) })
        } else {
            island.reachable.asSequence()
                .filter { it !in blocked && suitable(it) && localFood.getOrElse(grid.region(it)) { 0 } >= 80 }
                .filter { cell -> previous.none { distance(cell, it.center) < 12 } }
                .map { it to (distances.minOfOrNull { field -> field[grid.cellId(it)] } ?: Int.MAX_VALUE) }
                .filter { (_, spring) -> spring <= 24 }
                .sortedWith(
                    compareBy<Pair<GridCell, Int>> { it.second }
                        .thenByDescending { localFood[grid.region(it.first)] }.thenBy { grid.cellId(it.first) },
                )
        }
    }

    /** The home lots around a [center], nearest first, kept [lotSpacing] apart when homes would overlap. */
    private fun layOutLots(
        clear: List<GridCell>,
        center: GridCell,
        field: GridCell,
        lotCount: Int,
        lotSpacing: Int,
    ): List<GridCell> {
        val ordered = clear.asSequence().filter { it != field }
            .sortedWith(compareBy<GridCell> { distance(it, center) }.thenBy(grid::cellId))
        return if (lotSpacing <= 1) {
            ordered.take(lotCount).toList()
        } else {
            buildList {
                // Spaced lots keep homes from overlapping at their rendered size.
                val taken = mutableListOf(center, field)
                for (cell in ordered) {
                    if (size == lotCount) break
                    if (taken.any { maxOf(abs(it.x - cell.x), abs(it.z - cell.z)) < lotSpacing }) continue
                    add(cell)
                    taken.add(cell)
                }
            }
        }
    }

    private fun validateSite(
        state: SettlementWorld,
        index: Int,
        site: Settlement,
        tick: Long,
        springs: List<GridCell>,
        shaping: Boolean,
    ) {
        require(
            site.id == index + 1 && site.foundedAt in SETTLEMENT_TURN..tick &&
                site.foundedAt % SETTLEMENT_TURN == 0L,
        )
        require(
            site.lots.size == MAXIMUM_HOMES && site.homes in 1..MAXIMUM_HOMES &&
                site.residents in 0..site.homes * HOME_CAPACITY,
        )
        require(
            site.food in 0..STOCK_LIMIT && site.wood in 0..STOCK_LIMIT &&
                site.stone in 0..STOCK_LIMIT && site.stoneRemaining in 0..STOCK_LIMIT,
        )
        require(site.shortage in 0..3 && site.surplus in 0..3)
        require(site.labor.farm in 0..16 && site.labor.wood in 0..16 && site.labor.stone in 0..16)
        require(site.foodBalance in -32..64)
        require((site.welfare != null) == shaping)
        site.welfare?.let { validateWelfare(it, site, tick, springs) }
        require(index == state.sites.lastIndex || site.residents == 0)
        require(
            state.events.count {
                it.siteId == site.id && it.kind == SettlementEventKind.Founded &&
                    it.tick == site.foundedAt
            } == 1,
        )
        require(
            state.events.count { it.siteId == site.id && it.kind == SettlementEventKind.Abandoned } ==
                if (site.residents == 0) 1 else 0,
        )
    }

    private fun validateWelfare(welfare: SettlementWelfare, site: Settlement, tick: Long, springs: List<GridCell>) {
        require(
            welfare.bank == island.drinkingBank(site.center, springs) && welfare.water in 0..64 &&
                welfare.unmet in 0..16 && welfare.cropYield in 0..48,
        )
        require(
            welfare.firstShortage?.let { first ->
                first in site.foundedAt..tick && first % SETTLEMENT_TURN == 0L
            } != false,
        )
        require(
            welfare.firstRecovery?.let { recovered ->
                welfare.firstShortage != null && recovered > welfare.firstShortage && recovered <= tick &&
                    recovered % SETTLEMENT_TURN == 0L
            } != false,
        )
    }

    private fun Settlement.withWater(springs: List<GridCell>, conditions: GrowingConditions?): Settlement =
        if (conditions == null) {
            this
        } else {
            copy(
                welfare = SettlementWelfare(
                    checkNotNull(island.drinkingBank(center, springs)),
                    residents * 2,
                ),
            )
        }

    internal fun cropYield(field: GridCell, workers: Int, weather: Weather, recharge: Int? = null): Int {
        if (recharge != null) return workers * cropPerWorker(terrain.soilMoisture(field, recharge))
        val soil = if (terrain.terrainCell(field).moisture >= 120) 2 else 1
        return workers * (soil + if (weather == Weather.Rain) 1 else 0)
    }

    internal fun harvest(
        patches: MutableList<ForagePatch>,
        local: List<Int>,
        kind: ForageKind,
        capacity: Int,
        space: Int,
        protectRoots: Boolean = false,
        retainDivisor: Int = 4,
    ): Int {
        val budget = minOf(capacity, space).coerceAtLeast(0)
        var remaining = budget
        for (index in local) {
            if (remaining == 0) break
            val patch = patches[index]
            if (patch.kind != kind) continue
            val available = if (protectRoots && patch.planted) {
                patch.availableBrowse(true)
            } else {
                (patch.biomass - patch.capacity / retainDivisor).coerceAtLeast(0)
            }
            val taken = minOf(remaining, available)
            if (taken == 0) continue
            patches[index] = patch.copy(biomass = patch.biomass - taken)
            remaining -= taken
        }
        return budget - remaining
    }

    internal fun found(
        id: Int,
        tick: Long,
        residents: Int,
        patches: List<ForagePatch>,
        springs: List<GridCell>,
        previous: List<Settlement>,
        lotCount: Int = MAXIMUM_HOMES,
        blockedCells: Collection<GridCell> = emptyList(),
        lotSpacing: Int = 1,
        near: GridCell? = null,
    ): Settlement? {
        val blocked = patches.mapTo(springs.toMutableSet()) { it.cell }
        for (site in previous) blocked.addAll(site.lots + site.center + site.field)
        blocked.addAll(blockedCells)
        val candidates = foundingCandidates(patches, springs, previous, blocked, near)
        for ((center, _) in candidates) {
            val clear = buildList {
                for (z in center.z - 4..center.z + 4) {
                    for (x in center.x - 4..center.x + 4) {
                        val cell = GridCell(x, z)
                        if (cell != center && cell in plots && cell !in blocked && suitable(cell)) add(cell)
                    }
                }
            }
            if (clear.size < lotCount + 1) continue
            val field = clear.maxWith(
                compareBy<GridCell> {
                    terrain.terrainCell(it).moisture
                }.thenByDescending(grid::cellId),
            )
            val lots = layOutLots(clear, center, field, lotCount, lotSpacing)
            if (lots.size < lotCount) continue
            val quarry = uplands.count { cell ->
                distance(cell, center) <= 12 && previous.none { distance(cell, it.center) <= 12 }
            } * 8
            return Settlement(
                id,
                tick,
                center,
                field,
                lots,
                residents = residents,
                homes = (residents + HOME_CAPACITY - 1) / HOME_CAPACITY,
                stoneRemaining = minOf(STOCK_LIMIT, quarry),
            )
        }
        return null
    }

    fun validate(
        state: SettlementWorld,
        tick: Long,
        patches: List<ForagePatch>,
        springs: List<GridCell>,
        shaping: Boolean = false,
    ) {
        require(state.sites.size <= 2 && state.events.size <= 14)
        require(state.gatheredFood >= 0 && state.gatheredWood >= 0)
        val reserved = state.reservedCells()
        require(reserved.size == reserved.distinct().size && reserved.all { it in plots && suitable(it) })
        require(reserved.none { it in springs } && patches.none { it.cell in reserved })
        for ((index, site) in state.sites.withIndex()) validateSite(state, index, site, tick, springs, shaping)
        require(state.events.zipWithNext().all { (a, b) -> a.tick <= b.tick })
        require(
            state.events.all { event ->
                val site = state.sites.getOrNull(event.siteId - 1) ?: return@all false
                event.tick in site.foundedAt..tick && event.tick % SETTLEMENT_TURN == 0L && when (event.kind) {
                    SettlementEventKind.Founded -> event.amount in 1..16
                    SettlementEventKind.Shortage -> event.amount in 1..32
                    SettlementEventKind.Expanded -> event.amount in 2..MAXIMUM_HOMES
                    SettlementEventKind.Relocated -> event.siteId == 1 && event.amount == 2 && state.sites.size == 2
                    SettlementEventKind.Abandoned -> event.amount == 0
                }
            },
        )
    }

    internal fun suitable(cell: GridCell): Boolean =
        cell in plots && biome(cell) in listOf(Biome.Meadow, Biome.PineForest)
    private fun biome(cell: GridCell) = terrain.terrainCell(cell).biome
    private fun distance(a: GridCell, b: GridCell) = abs(a.x - b.x) + abs(a.z - b.z)
    private fun Settlement.event(tick: Long, event: SettlementEventKind, amount: Int = 0) =
        SettlementEvent(tick, id, event, amount)
}
