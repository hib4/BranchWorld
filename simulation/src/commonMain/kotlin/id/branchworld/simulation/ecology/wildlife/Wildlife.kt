package id.branchworld.simulation.ecology.wildlife

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.SplitMix64
import id.branchworld.simulation.core.WILDLIFE_RULES_VERSION
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.CreatureTurn
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.Goal
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.MAX_RESERVE
import id.branchworld.simulation.ecology.Need
import id.branchworld.simulation.ecology.PatchCellIndex
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.ecology.environment.GrowingConditions
import id.branchworld.simulation.ecology.environment.Season
import id.branchworld.simulation.ecology.environment.availableBrowse
import id.branchworld.simulation.ecology.environment.rooted
import id.branchworld.simulation.ecology.environment.seasonAt
import id.branchworld.simulation.ecology.environment.soilMoisture
import id.branchworld.simulation.ecology.fire.FireView
import id.branchworld.simulation.ecology.life.prey
import id.branchworld.simulation.ecology.range.HabitatState
import id.branchworld.simulation.ecology.range.RangeEvent
import id.branchworld.simulation.ecology.range.RangeEventKind
import id.branchworld.simulation.ecology.range.SeasonalRanges
import id.branchworld.simulation.ecology.settlement.record
import id.branchworld.simulation.ecology.terrainCell
import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.abs

/** Rules v10 range context: the seasonal ranges, the cells deer avoid this tick and the habitat record it updates. */
internal class RangeTurn(val ranges: SeasonalRanges, val disturbed: Set<Int>, var habitat: HabitatState) {
    /** No settlement disturbs the wet-season pasture, so the herd can calve there. */
    val quietPasture = disturbed.none { index ->
        ranges.calving(ranges.grid.cell(index))
    }
    var forcedLeader = false
}

/** Rules v7. Paths and cover indices are rebuildable from the authoritative tick. */
@Suppress("LargeClass") // Versioned rule owner; splitting it is an architecture change (AGENTS.md 5.1).
internal class Wildlife(private val island: IslandEcology, private val rulesVersion: Int = WILDLIFE_RULES_VERSION) {
    private val grid = island.grid
    private val terrain = island.terrain
    private val forest = island.reachable.filter { terrain.terrainCell(it).biome == Biome.PineForest }
    private val naturalCover = forest.toHashSet()
    private val edges = forest.filter { cell -> island.navigation.adjacent(cell).any { it !in naturalCover } }
        .ifEmpty { island.roamCells(Species.Deer) }
    private var plantedCover = emptyList<GridCell>()
    private var bareCover: Set<GridCell> = emptySet()
    private var cover = naturalCover

    /** Rules v11: the first animal that turned to flee each nearby fire on the last tick. */
    val fledFromFire = mutableMapOf<Int, Creature>()
    private var fireView: FireView? = null
    private var shelters: List<GridCell> = forest
    private val patchCells = PatchCellIndex(island.grid)

    fun populate(state: EcologyState): EcologyState {
        val animals = state.creatures.map { animal ->
            animal.copy(wildlife = WildlifeLife(0, animal.cell))
        }.toMutableList()
        val rabbits = animals.filter { it.species == Species.Rabbit }
        repeat(2) {
            val lastFox = animals.last().takeIf { it.species == Species.Fox }
            val fromLead = island.terrainDistance(rabbits.first().cell)
            val fromFox = lastFox?.let { island.terrainDistance(it.cell) }
            val candidates = edges.filter { cell -> animals.none { it.cell == cell } }.ifEmpty { edges }
            val selected = candidates.minWith(
                compareBy<GridCell> { cell ->
                    val index = grid.cellId(cell)
                    val nearestRabbit = rabbits.minOf { spacing(cell, it.cell) }
                    val mentorDistance = fromFox?.get(index) ?: 14
                    val browseDistance = state.patches.asSequence().filter { it.kind == ForageKind.Browse }
                        .minOfOrNull { spacing(cell, it.cell) } ?: 0
                    abs(fromLead[index] - if (lastFox == null) 12 else 19) +
                        abs(mentorDistance - 14) + 2 * (5 - nearestRabbit).coerceAtLeast(0) + browseDistance
                }.thenBy(grid::cellId),
            )
            animals.add(
                Creature(
                    animals.size + 1L,
                    Species.Fox,
                    selected,
                    food = 740,
                    wildlife = WildlifeLife(0, selected, huntUntil = 35 + it * 175L),
                ),
            )
        }
        return state.copy(creatures = animals, nextEntityId = animals.size + 1L, wildlife = WildlifeHistory())
    }

    fun advance(
        state: EcologyState,
        tick: Long,
        recharge: Int,
        patches: MutableList<ForagePatch>,
        waypoints: Map<Long, GridCell>,
        random: SplitMix64,
        conditions: GrowingConditions? = null,
        range: RangeTurn? = null,
        fire: FireView? = null,
    ): CreatureTurn {
        patchCells.rebuild(patches)
        updateCover(patches, fire?.bare ?: emptySet())
        this.range = range
        fireView = fire
        fledFromFire.clear()
        val events = mutableListOf<WildlifeEvent>()
        val animals = ArrayList<Creature>(state.creatures.size)
        val rabbits = state.creatures.filter { it.species == Species.Rabbit }
        val foxes = state.creatures.filter { it.species == Species.Fox }
        val deer = state.creatures.filter { it.species == Species.Deer }
        val herd = deer.firstOrNull { it.matureAt <= tick } ?: deer.firstOrNull()
        val hunt = foxes.associate { it.id to hunt(it, rabbits, tick) }
        val migration = range?.let { migrate(it, herd, tick) }
        // Rules v10: the rains leave pools on the wet-season pasture, so the herd can drink where it calves.
        seasonalPool = range?.ranges?.wet?.takeIf { seasonAt(tick) == Season.Wet }
        leaderId = if (migration != null) herd?.id else null
        for (animal in state.creatures) {
            val life = checkNotNull(animal.wildlife)
            if (tick - life.bornAt >= animal.lifespan()) {
                events.add(animal.event(tick, WildlifeMilestone.OldAge))
                continue
            }
            val waypoint = waypoints[animal.id] ?: migration?.takeIf { animal.id == leaderId }
            val next = act(
                animal, tick, recharge, patches, state.springs, waypoint,
                herd, foxes, hunt, random, conditions,
            )
            if (next.depletedTicks >= SURVIVAL_TICKS) {
                events.add(next.event(tick, WildlifeMilestone.Scarcity))
                continue
            }
            val movingRange = next.action == CreatureAction.Eating && next.species != Species.Fox &&
                spacing(life.home, next.cell) >= 12
            if (movingRange) {
                animals.add(next.copy(wildlife = checkNotNull(next.wildlife).copy(home = next.cell)))
                events.add(next.event(tick, WildlifeMilestone.NewRange))
            } else {
                animals.add(next)
            }
        }
        resolveHunts(animals, events, tick)
        if (range != null && migration != null) arrive(range, animals, migration, tick)
        var nextId = state.nextEntityId
        if (tick % 120L == 0L) {
            val occupied = animals.mapTo(HashSet()) { it.cell }
            for (species in Species.entries) {
                if (nextId < Long.MAX_VALUE &&
                    breed(animals, patches, occupied, species, tick, nextId, conditions != null)
                ) {
                    val born = animals.last()
                    occupied.add(born.cell)
                    events.add(born.event(tick, WildlifeMilestone.Birth))
                    if (range != null && species == Species.Deer) {
                        val herdRecord = range.habitat.herd
                        range.habitat =
                            range.habitat.copy(herd = herdRecord.copy(calves = minOf(herdRecord.calves + 1, 4096)))
                                .record(
                                    RangeEvent(
                                        tick,
                                        RangeEventKind.CalfBorn,
                                        (born.id and Int.MAX_VALUE.toLong()).toInt(),
                                        born.cell,
                                    ),
                                )
                    }
                    nextId++
                }
            }
        }
        this.range = null
        seasonalPool = null
        fireView = null
        return CreatureTurn(animals, nextId, checkNotNull(state.wildlife).record(events))
    }

    private var range: RangeTurn? = null
    private var leaderId: Long? = null
    private var seasonalPool: GridCell? = null

    /** Turns the herd toward the season's range. Returns the range the leader is still heading for, if any. */
    private fun migrate(turn: RangeTurn, herd: Creature?, tick: Long): GridCell? {
        if (herd == null) return null
        val bound = if (seasonAt(tick) == Season.Wet) 1 else 2
        var passage = turn.habitat.herd
        if (passage.bound != bound) {
            passage = passage.copy(bound = bound, departedAt = tick, arrivedAt = null, pushedThrough = false)
            turn.habitat =
                turn.habitat.copy(herd = passage).record(RangeEvent(tick, RangeEventKind.HerdSetOut, bound, herd.cell))
        }
        return if (passage.arrivedAt == null) turn.ranges.anchor(bound) else null
    }

    private fun arrive(turn: RangeTurn, animals: MutableList<Creature>, anchor: GridCell, tick: Long) {
        val leader = animals.firstOrNull { it.id == leaderId } ?: return
        var passage = turn.habitat.herd
        if (turn.forcedLeader && !passage.pushedThrough) {
            passage = passage.copy(pushedThrough = true, forced = minOf(passage.forced + 1, 4096))
            turn.habitat = turn.habitat.copy(herd = passage)
                .record(RangeEvent(tick, RangeEventKind.HerdPushedThrough, passage.bound, leader.cell))
            // Pushing past people and fences scatters the herd and costs it the reserves it needs to breed.
            for ((index, animal) in animals.withIndex()) {
                if (animal.species == Species.Deer && spacing(animal.cell, leader.cell) <= 8) {
                    animals[index] =
                        animal.copy(
                            energy = (animal.energy - 200).coerceAtLeast(0),
                            food = (animal.food - 100).coerceAtLeast(0),
                        )
                }
            }
        }
        if (turn.ranges.arrived(leader.cell, passage.bound)) {
            passage = passage.copy(arrivedAt = tick, crossings = minOf(passage.crossings + 1, 4096))
            turn.habitat = turn.habitat.copy(herd = passage)
                .record(
                    RangeEvent(
                        tick,
                        RangeEventKind.HerdCrossed,
                        (tick - passage.departedAt).toInt().coerceAtMost(DAY_LENGTH.toInt()),
                        anchor,
                    ),
                )
            if (passage.bound == 1 && !turn.quietPasture) {
                turn.habitat = turn.habitat.record(RangeEvent(tick, RangeEventKind.PastureSettled, 0, anchor))
            }
            animals[animals.indexOf(leader)] = leader.copy(waypoint = null)
        }
        turn.forcedLeader = false
    }

    private fun updateCover(patches: List<ForagePatch>, bare: Set<GridCell>) {
        val rooted = patches.filter { it.rooted() }.map { it.cell }
        if (rooted == plantedCover && bare === bareCover) return
        plantedCover = rooted
        bareCover = bare
        cover = naturalCover.toHashSet().apply {
            // Rules v11: burned or felled woods give no cover until young trees return.
            removeAll(bare)
            for (cell in rooted) {
                add(cell)
                addAll(island.navigation.adjacent(cell))
            }
        }
        shelters = cover.sortedBy(grid::cellId)
    }

    private data class Hunt(val life: WildlifeLife, val target: Creature?, val action: CreatureAction)

    private fun hunt(fox: Creature, rabbits: List<Creature>, tick: Long): Hunt {
        val life = checkNotNull(fox.wildlife)
        val prior = rabbits.firstOrNull { it.id == life.prey }
        val exhausted = fox.water <= 140 || fox.energy <= 100 || tick - life.bornAt >= fox.lifespan()
        val pursuing = life.prey != null
        if (pursuing && (prior == null || exhausted || tick >= life.huntUntil)) {
            return Hunt(life.copy(prey = null, huntUntil = later(tick, HUNT_RECOVERY)), null, CreatureAction.Idle)
        }
        if (prior != null) {
            val distance = spacing(fox.cell, prior.cell)
            val action = if (fox.action == CreatureAction.Chasing || distance <= 3 || life.huntUntil - tick <= 18) {
                CreatureAction.Chasing
            } else {
                CreatureAction.Stalking
            }
            return Hunt(life, prior, action)
        }
        val resting = tick < life.huntUntil || exhausted || fox.food > 780
        if (resting || fox.matureAt > tick || fox.goal?.need == Need.Meet) {
            return Hunt(life, null, CreatureAction.Idle)
        }
        val seen = rabbits.filter { it.cell !in cover && spacing(it.cell, fox.cell) <= 11 }
        val distances = if (seen.isNotEmpty()) {
            island.terrainDistance(fox.cell)
        } else {
            return Hunt(life, null, CreatureAction.Idle)
        }
        val target = seen.sortedWith(compareBy<Creature> { distances[grid.cellId(it.cell)] }.thenBy { it.id })
            .firstOrNull { distances[grid.cellId(it.cell)] in 0..12 }
            ?: return Hunt(life, null, CreatureAction.Idle)
        return Hunt(life.copy(prey = target.id, huntUntil = later(tick, 34)), target, CreatureAction.Stalking)
    }

    private fun act(
        animal: Creature,
        tick: Long,
        recharge: Int,
        patches: MutableList<ForagePatch>,
        springs: List<GridCell>,
        waypoint: GridCell?,
        herd: Creature?,
        foxes: List<Creature>,
        hunts: Map<Long, Hunt>,
        random: SplitMix64,
        conditions: GrowingConditions?,
    ): Creature {
        val pursuit = hunts[animal.id]
        val sprinting = animal.action == CreatureAction.Fleeing || animal.action == CreatureAction.Chasing
        val tired = animal.copy(
            food = (animal.food - if (sprinting) 2 else 1).coerceAtLeast(0),
            water = (animal.water - 1).coerceAtLeast(0),
            energy = (animal.energy - 1).coerceAtLeast(0),
            waypoint = (waypoint ?: animal.waypoint)?.takeUnless { it == animal.cell },
            wildlife = pursuit?.life ?: animal.wildlife,
        )
        val fox = if (tired.species == Species.Rabbit) {
            foxes.firstOrNull {
                val hunt = hunts.getValue(it.id)
                (
                    hunt.target?.id == tired.id &&
                        (hunt.action == CreatureAction.Chasing || spacing(tired.cell, it.cell) <= 5)
                    ) ||
                    (
                        hunt.target != null && spacing(tired.cell, it.cell) <= 3 &&
                            island.terrainDistance(it.cell)[grid.cellId(tired.cell)] in 0..3
                        )
            }
        } else {
            null
        }
        val escape = fireView?.let { view -> fireEscape(tired, view, springs) }
        if (escape != null && tired.action != CreatureAction.Fleeing) {
            fireView?.nearestFire(tired.cell, FIRE_ALARM)?.let { fire -> fledFromFire.getOrPut(fire) { tired } }
        }
        val goal = when {
            escape != null -> escape
            pursuit?.target != null -> Goal(Need.Hunt, pursuit.target.cell)
            fox != null -> flee(tired, fox)
            else -> decide(tired, tick, recharge, patches, springs, herd, foxes, random, conditions)
        }
        val result = when (goal.need) {
            Need.Hunt -> travel(
                tired,
                goal,
                tick,
                checkNotNull(pursuit).action,
                if (pursuit.action == CreatureAction.Stalking) 3 else 1,
            )

            Need.Flee -> if (tick % 6L == 0L) {
                tired.copy(action = CreatureAction.Fleeing)
            } else {
                travel(tired, goal, tick, CreatureAction.Fleeing, 1)
            }

            else -> when {
                goal.cell != tired.cell -> travel(
                    tired,
                    goal,
                    tick,
                    CreatureAction.Walking,
                    if (tired.species == Species.Rabbit) 2 else 3,
                )

                goal.need == Need.Food -> eat(tired, tick, patches, conditions != null)

                goal.need == Need.Water -> tired.copy(
                    water = minOf(MAX_RESERVE, tired.water + 31),
                    action = CreatureAction.Drinking,
                )

                goal.need == Need.Rest -> tired.copy(
                    energy = minOf(MAX_RESERVE, tired.energy + 29),
                    action = CreatureAction.Resting,
                )

                else -> tired.copy(action = CreatureAction.Idle)
            }
        }
        return result.copy(
            goal = goal,
            depletedTicks = if (result.food == 0 || result.water == 0) result.depletedTicks + 1 else 0,
            waypoint = result.waypoint?.takeUnless { it == result.cell },
        )
    }

    private fun travel(animal: Creature, goal: Goal, tick: Long, action: CreatureAction, pace: Int): Creature {
        val watching = goal.need == Need.Hunt && goal.cell in cover && spacing(animal.cell, goal.cell) <= 1
        if (watching) return animal.copy(action = CreatureAction.Stalking)
        if (tick % pace != 0L || animal.cell == goal.cell) return animal.copy(action = action)
        val turn = range
        val avoiding = if (turn != null && animal.species == Species.Deer) {
            turn.ranges.avoidingField(goal.cell, animal.cell, turn.disturbed)
        } else {
            null
        }
        val leading = animal.id == leaderId && goal.need == Need.Waypoint
        if (turn != null && avoiding == null && leading) {
            if (turn.disturbed.isNotEmpty() && grid.cellId(animal.cell) !in turn.disturbed) turn.forcedLeader = true
        }
        val next = island.navigation.step(animal.cell, avoiding ?: island.terrainDistance(goal.cell))
        val heading = when {
            next.x > animal.cell.x -> CreatureHeading.PositiveX
            next.x < animal.cell.x -> CreatureHeading.NegativeX
            next.z > animal.cell.z -> CreatureHeading.PositiveZ
            else -> CreatureHeading.NegativeZ
        }
        return animal.copy(
            cell = next,
            heading = heading,
            action = action,
            energy = (animal.energy - if (action == CreatureAction.Chasing) 4 else 1).coerceAtLeast(0),
        )
    }

    /**
     * Rules v11: within three tiles of fire an animal runs for the drinking bank farthest from the flames that it can
     * reach, or simply away from them when every bank is close to the fire.
     */
    private fun fireEscape(animal: Creature, view: FireView, springs: List<GridCell>): Goal? {
        if (view.distance(animal.cell, FIRE_ALARM) > FIRE_ALARM) return null
        val prior = animal.goal
        if (prior?.need == Need.Flee && prior.cell != animal.cell &&
            view.distance(prior.cell, FIRE_ALARM) > FIRE_ALARM
        ) {
            return prior
        }
        val steps = island.terrainDistance(animal.cell)
        val bank = springs.filter { steps[grid.cellId(it)] in 1..40 && view.distance(it, FIRE_ALARM) > FIRE_ALARM }
            .minWithOrNull(compareBy<GridCell> { steps[grid.cellId(it)] }.thenBy(grid::cellId))
        if (bank != null) return Goal(Need.Flee, bank)
        val away =
            island.navigation.adjacent(animal.cell).maxWithOrNull(
                compareBy<GridCell> {
                    view.distance(it, FIRE_ALARM + 2)
                }
                    .thenBy { -grid.cellId(it) },
            ) ?: return null
        return Goal(Need.Flee, away)
    }

    private fun flee(rabbit: Creature, fox: Creature): Goal {
        if (rabbit.cell in cover) return Goal(Need.Flee, rabbit.cell)
        val fromFox = island.terrainDistance(fox.cell)
        val fromRabbit = island.terrainDistance(rabbit.cell)
        val previous = rabbit.goal
        if (previous?.need == Need.Flee && previous.cell in cover &&
            fromFox[grid.cellId(previous.cell)] >= fromRabbit[grid.cellId(previous.cell)]
        ) {
            return previous
        }
        val refuge = shelters.asSequence().filter { fromRabbit[grid.cellId(it)] in 1..10 }
            .minWithOrNull(
                compareBy<GridCell> {
                    val id = grid.cellId(it)
                    fromRabbit[id] * 3 - fromFox[id].coerceAtMost(12)
                }.thenBy(grid::cellId),
            )
        val escape = refuge ?: island.navigation.adjacent(rabbit.cell)
            .maxByOrNull { fromFox[grid.cellId(it)] } ?: rabbit.cell
        return Goal(Need.Flee, escape)
    }

    private fun decide(
        animal: Creature,
        tick: Long,
        recharge: Int,
        patches: List<ForagePatch>,
        springs: List<GridCell>,
        herd: Creature?,
        foxes: List<Creature>,
        random: SplitMix64,
        conditions: GrowingConditions?,
    ): Goal {
        needGoal(animal, tick, recharge, patches, springs, herd, conditions)?.let { return it }
        if (animal.species == Species.Fox && foxes.size in 2..<Species.Fox.populationLimit(rulesVersion, grid) &&
            seasonAt(tick) == Season.Wet && readyToBreed(animal, tick)
        ) {
            val den = checkNotNull(foxes.first().wildlife).home
            return Goal(Need.Meet, den)
        }
        val prior = animal.goal
        if (prior?.need == Need.Roam && prior.cell != animal.cell) return prior
        if (prior?.need == Need.Roam && (tick + animal.id % 90) % 90L != 0L) return prior
        return roamGoal(animal, herd, random)
    }

    /**
     * Water, food, rest and the player's waypoint, most urgent first. An urgent trip is finished through a recovery
     * reserve, so a first bite or sip does not send an animal straight back to the other resource across the island.
     */
    private fun needGoal(
        animal: Creature,
        tick: Long,
        recharge: Int,
        patches: List<ForagePatch>,
        springs: List<GridCell>,
        herd: Creature?,
        conditions: GrowingConditions?,
    ): Goal? {
        val prior = animal.goal
        fun wants(need: Need, reserve: Int, start: Int, stop: Int) =
            reserve <= start || (prior?.need == need && reserve < stop)
        fun water() = waterGoal(animal, springs, recharge, conditions)
        fun food() = foodGoal(animal, patches, recharge, herd, conditions)
        if (prior?.need == Need.Water && animal.water < 490 && animal.food > 85) water()?.let { return it }
        if (prior?.need == Need.Food && animal.food < 490 && animal.water > 90) food()?.let { return it }
        if (animal.water <= 185 && animal.water <= animal.food) water()?.let { return it }
        if (animal.food <= 185) food()?.let { return it }
        if (animal.water <= 185) water()?.let { return it }
        if (animal.energy < 130) restGoal(animal)?.let { return it }
        animal.waypoint?.let { return Goal(Need.Waypoint, it) }
        return toppingUpGoal(animal, tick, recharge, patches, springs, herd, conditions)
    }

    /** Before water, food or rest run low: drink, eat and rest, the night's rest starting earlier. */
    private fun toppingUpGoal(
        animal: Creature,
        tick: Long,
        recharge: Int,
        patches: List<ForagePatch>,
        springs: List<GridCell>,
        herd: Creature?,
        conditions: GrowingConditions?,
    ): Goal? {
        val prior = animal.goal
        fun wants(need: Need, reserve: Int, start: Int, stop: Int) =
            reserve <= start || (prior?.need == need && reserve < stop)
        if (wants(Need.Water, animal.water, 395, 900)) {
            waterGoal(animal, springs, recharge, conditions)?.let {
                return it
            }
        }
        if (wants(Need.Food, animal.food, 610, 940)) {
            foodGoal(animal, patches, recharge, herd, conditions)?.let {
                return it
            }
        }
        val tired = if (tick % DAY_LENGTH >= 660) 650 else 350
        if (wants(Need.Rest, animal.energy, tired, 920)) restGoal(animal)?.let { return it }
        return null
    }

    /** A new spot in the home range: deer roam around the herd, rabbits stay closer to home than the rest. */
    private fun roamGoal(animal: Creature, herd: Creature?, random: SplitMix64): Goal {
        val home = checkNotNull(animal.wildlife).home
        val origin = if (animal.species == Species.Deer) herd?.cell ?: home else home
        val habitat = when (animal.species) {
            Species.Fox, Species.Wolf -> edges
            else -> island.roamCells(animal.species)
        }
        val radius = if (animal.species == Species.Rabbit) 5 else 8
        val options = habitat.filter { spacing(it, origin) <= radius && spacing(it, animal.cell) in 1..10 }
        return Goal(Need.Roam, if (options.isEmpty()) origin else options[random.nextBounded(options.size)])
    }

    private fun waterGoal(
        animal: Creature,
        springs: List<GridCell>,
        recharge: Int,
        conditions: GrowingConditions?,
    ): Goal? {
        val prior = animal.goal
        val pool = seasonalPool?.takeIf { animal.species == Species.Deer }
        val sources = if (pool == null) springs else springs + pool
        if (prior?.need == Need.Water && prior.cell in sources) return prior
        return sources.minWithOrNull(
            compareBy<GridCell> {
                val distance = island.terrainDistance(animal.cell)[grid.cellId(it)]
                distance * 5 -
                    (conditions?.moisture(it) ?: terrain.soilMoisture(it, recharge)) / if (recharge < 64) 5 else 12
            }.thenBy(grid::cellId),
        )?.let { Goal(Need.Water, it) }
    }

    private fun restGoal(animal: Creature): Goal? {
        val prior = animal.goal
        if (prior?.need == Need.Rest && (prior.cell in cover || shelters.isEmpty())) return prior
        if (animal.cell in cover || shelters.isEmpty()) return Goal(Need.Rest, animal.cell)
        val distances = island.terrainDistance(animal.cell)
        return island.nearest(distances, shelters)?.let { Goal(Need.Rest, it) }
    }

    private fun foodGoal(
        animal: Creature,
        patches: List<ForagePatch>,
        recharge: Int,
        herd: Creature?,
        conditions: GrowingConditions?,
    ): Goal? {
        val prior = animal.goal
        if (prior?.need == Need.Food && patches.getOrNull(patchCells[prior.cell])
                ?.let { edible(it, animal.species, conditions != null) } == true
        ) {
            return prior
        }
        val distance = island.terrainDistance(animal.cell)
        val home = checkNotNull(animal.wildlife).home
        val patch = patches.asSequence().filter { edible(it, animal.species, conditions != null) }
            .minWithOrNull(
                compareBy<ForagePatch> {
                    val steps = distance[it.id]
                    val habitat = when (animal.species) {
                        Species.Rabbit -> {
                            val sheltered = it.cell in cover || island.navigation.adjacent(it.cell).any(cover::contains)
                            (if (sheltered) 16 else 0) + if (it.kind == ForageKind.Meadow) 23 else 0
                        }

                        Species.Deer -> (if (it.kind == ForageKind.Browse) 24 else 0) -
                            spacing(it.cell, herd?.cell ?: home).coerceAtMost(16) * 2

                        Species.Fox, Species.Wolf -> -spacing(it.cell, home).coerceAtMost(20) * 2
                    }
                    steps * 6 - habitat - it.availableBrowse(conditions != null) / 9 -
                        (conditions?.moisture(it.cell) ?: terrain.soilMoisture(it.cell, recharge)) / 5
                }.thenBy { it.id },
            )
        return patch?.let { Goal(Need.Food, it.cell) }
    }

    private fun edible(patch: ForagePatch, species: Species, protectRoots: Boolean) =
        patch.availableBrowse(protectRoots) >= when (species) {
            Species.Fox, Species.Wolf -> 14
            else -> 5
        } && when (species) {
            Species.Rabbit -> patch.kind == ForageKind.Meadow || patch.availableBrowse(protectRoots) >= 22
            Species.Fox, Species.Wolf -> patch.kind == ForageKind.Browse
            Species.Deer -> true
        }

    private fun eat(animal: Creature, tick: Long, patches: MutableList<ForagePatch>, protectRoots: Boolean): Creature {
        val index = patchCells[animal.cell]
        val patch = patches.getOrNull(index)
        if (patch == null ||
            !edible(patch, animal.species, protectRoots)
        ) {
            return animal.copy(action = CreatureAction.Idle)
        }
        if (tick % (if (animal.species == Species.Fox) 5L else 4L) != 0L) {
            return animal.copy(action = CreatureAction.Eating)
        }
        val eaten = minOf(patch.availableBrowse(protectRoots), if (animal.species == Species.Fox) 5 else 10)
        val nutrition = when (animal.species) {
            Species.Rabbit -> if (patch.kind == ForageKind.Meadow) 4 else 3
            Species.Deer -> if (patch.kind == ForageKind.Browse) 5 else 3
            Species.Fox, Species.Wolf -> 4
        }
        patches[index] = patch.copy(biomass = patch.biomass - eaten)
        return animal.copy(food = minOf(MAX_RESERVE, animal.food + eaten * nutrition), action = CreatureAction.Eating)
    }

    private fun resolveHunts(animals: MutableList<Creature>, events: MutableList<WildlifeEvent>, tick: Long) {
        val caught = mutableSetOf<Long>()
        for (index in animals.indices) {
            val fox = animals[index]
            val life = checkNotNull(fox.wildlife)
            if (fox.action != CreatureAction.Chasing || life.prey == null) continue
            val prey = animals.firstOrNull { it.id == life.prey } ?: continue
            if (prey.cell != fox.cell || prey.cell in cover || !caught.add(prey.id)) continue
            events.removeAll { it.id == prey.id }
            events.add(prey.event(tick, WildlifeMilestone.Caught))
            animals[index] = fox.copy(
                food = (fox.food + 410).coerceAtMost(MAX_RESERVE),
                action = CreatureAction.Eating,
                goal = null,
                wildlife = life.copy(prey = null, huntUntil = later(tick, HUNT_RECOVERY)),
            )
        }
        if (caught.isNotEmpty()) animals.removeAll { it.id in caught }
        val livingRabbits = animals.filter { it.species == Species.Rabbit }.mapTo(mutableSetOf()) { it.id }
        for ((index, fox) in animals.withIndex()) {
            val life = checkNotNull(fox.wildlife)
            if (life.prey != null && life.prey !in livingRabbits) {
                animals[index] = fox.copy(
                    action = CreatureAction.Idle,
                    goal = null,
                    wildlife = life.copy(prey = null, huntUntil = later(tick, HUNT_RECOVERY)),
                )
            }
        }
    }

    /**
     * Rules v10: deer calve in the wet season on their quiet pasture. Driven from it, the scattered herd raises at most
     * one calf late in the rains, and not in two seasons running.
     */
    private fun deerMayCalve(turn: RangeTurn, tick: Long, displaced: Boolean): Boolean {
        if (seasonAt(tick) != Season.Wet) return false
        if (!displaced) return true
        val passage = turn.habitat.herd
        val recentCalf = turn.habitat.log.any {
            it.kind == RangeEventKind.CalfBorn && it.tick >= passage.departedAt - 2 * DAY_LENGTH
        }
        return tick - passage.departedAt >= DAY_LENGTH / 2 && !recentCalf
    }

    /** A sheltered den close by with enough forage around it, or null when there is none. */
    private fun denFor(
        distances: IntArray,
        patches: List<ForagePatch>,
        species: Species,
        protectRoots: Boolean,
    ): GridCell? {
        val shelter = island.nearest(distances, shelters) ?: return null
        if (distances[grid.cellId(shelter)] !in 0..10) return null
        if (forageNear(distances, patches, species, protectRoots) < 100) return null
        return shelter
    }

    /** The edible forage a parent can reach from its den. */
    private fun forageNear(
        distances: IntArray,
        patches: List<ForagePatch>,
        species: Species,
        protectRoots: Boolean,
    ): Int {
        val forageRadius = if (species == Species.Fox) 17 else 11
        return patches.sumOf {
            if (distances[it.id] in 0..forageRadius &&
                edible(it, species, protectRoots)
            ) {
                it.availableBrowse(protectRoots)
            } else {
                0
            }
        }
    }

    private fun pairRange(species: Species) = when (species) {
        Species.Rabbit -> 21
        Species.Deer -> 15
        Species.Fox, Species.Wolf -> 38
    }

    private fun breed(
        animals: MutableList<Creature>,
        patches: List<ForagePatch>,
        occupied: Set<GridCell>,
        species: Species,
        tick: Long,
        id: Long,
        protectRoots: Boolean,
    ): Boolean {
        if (animals.count { it.species == species } >= species.populationLimit(rulesVersion, grid)) return false
        val adults = animals.indices.filter {
            val animal = animals[it]
            animal.species == species && readyToBreed(animal, tick)
        }
        if (adults.size < 2) return false
        val turn = range
        // Rules v10: deer calve in the wet season on their quiet pasture. Driven from it, the scattered herd raises at
        // most one calf late in the rains, and not in two seasons running.
        val displaced = turn != null && species == Species.Deer && !turn.quietPasture
        if (turn != null && species == Species.Deer && !deerMayCalve(turn, tick, displaced)) return false
        for (firstIndex in adults) {
            val first = animals[firstIndex]
            if (turn != null && species == Species.Deer && !displaced && !turn.ranges.calving(first.cell)) continue
            val distances = island.terrainDistance(first.cell)
            val shelter = denFor(distances, patches, species, protectRoots) ?: continue
            val pairRange = pairRange(species)
            val secondIndex =
                adults.firstOrNull { it > firstIndex && distances[grid.cellId(animals[it].cell)] in 0..pairRange }
                    ?: continue
            val nursery = (listOf(shelter) + island.navigation.adjacent(shelter)).firstOrNull { it !in occupied }
                ?: continue
            raiseYoung(animals, firstIndex, secondIndex, nursery, species, tick, id)
            return true
        }
        return false
    }

    /** Both parents spend reserves and wait before breeding again; their young is born at the [nursery]. */
    private fun raiseYoung(
        animals: MutableList<Creature>,
        firstIndex: Int,
        secondIndex: Int,
        nursery: GridCell,
        species: Species,
        tick: Long,
        id: Long,
    ) {
        for (index in listOf(firstIndex, secondIndex)) {
            val parent = animals[index]
            animals[index] = parent.copy(
                food = parent.food - 80,
                energy = parent.energy - 65,
                breedAfter = later(tick, if (species == Species.Rabbit) 530 else 900),
            )
        }
        val young = Creature(
            id,
            species,
            nursery,
            food = 790,
            water = 800,
            energy = 790,
            matureAt = later(tick, species.maturityTicks()),
            wildlife = WildlifeLife(tick, nursery),
        )
        animals.add(young)
    }

    private fun readyToBreed(animal: Creature, tick: Long): Boolean {
        val (food, water, energy) = when (animal.species) {
            Species.Rabbit -> ReserveThresholds(660, 490, 490)
            Species.Deer -> ReserveThresholds(740, 610, 610)
            Species.Fox, Species.Wolf -> ReserveThresholds(620, 420, 320)
        }
        return animal.matureAt <= tick && animal.breedAfter <= tick && animal.food >= food &&
            animal.water >= water && animal.energy >= energy &&
            animal.action != CreatureAction.Fleeing && animal.action != CreatureAction.Chasing
    }

    private data class ReserveThresholds(val food: Int, val water: Int, val energy: Int)

    private fun Creature.event(tick: Long, kind: WildlifeMilestone) = WildlifeEvent(tick, id, species, kind, cell)
}

internal const val SURVIVAL_TICKS = 100
private const val FIRE_ALARM = 3
internal const val HUNT_RECOVERY = 360L

private fun spacing(a: GridCell, b: GridCell) = abs(a.x - b.x) + abs(a.z - b.z)

internal fun later(tick: Long, interval: Long) = minOf(tick, Long.MAX_VALUE - interval) + interval
