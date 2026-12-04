package id.branchworld.simulation.ecology.life

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.Goal
import id.branchworld.simulation.ecology.MAX_RESERVE
import id.branchworld.simulation.ecology.Need
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.availableBrowse
import id.branchworld.simulation.ecology.wildlife.later
import kotlin.math.abs

/** Water, food, rest and burrows, the wolves' day and courtship: what an animal does when nothing hunts it. */
internal class EverydayNeeds(private val ground: LifeGround) {
    private val grid = ground.island.grid
    fun needs(animal: Creature, step: LifeStep): Creature {
        bodilyNeed(animal, step)?.let { return it }
        if (animal.species == Species.Wolf) {
            mate(animal, step)?.let { return it }
            wolfDay(animal, step)?.let { return it }
        }
        // A rabbit with no warren nearby digs one as soon as it is settled.
        if (animal.species == Species.Rabbit && animal.food > 400 && animal.water > 350) {
            burrow(animal, step)?.let { return it }
        }
        val night = step.night
        if (wants(animal, Need.Rest, animal.energy, if (night && animal.species != Species.Wolf) 700 else 360, 930)) {
            rest(animal, step)?.let { return it }
        }
        mate(animal, step)?.let { return it }
        return roam(animal, step)
    }

    /** An errand already under way continues until [stopAt]; a new one starts at [startAt] or below. */
    private fun wants(animal: Creature, need: Need, reserve: Int, startAt: Int, stopAt: Int) =
        reserve <= startAt || (animal.goal?.need == need && reserve < stopAt)

    /** Water, food and rest. The most urgent reserve wins; an errand for one never starves the other. */
    private fun bodilyNeed(animal: Creature, step: LifeStep): Creature? {
        val prior = animal.goal
        val herbivore = !animal.species.predator
        val eats = herbivore || animal.species == Species.Fox
        val thirstFirst = animal.water <= animal.food || !eats
        if (animal.water <= 160 && thirstFirst) water(animal, step)?.let { return it }
        if (animal.food <= 160 && eats) food(animal, step)?.let { return it }
        if (animal.water <= 160) water(animal, step)?.let { return it }
        if (prior?.need == Need.Water && animal.water < 500) water(animal, step)?.let { return it }
        if (prior?.need == Need.Food && animal.food < 500 && eats) food(animal, step)?.let { return it }
        if (animal.water <= 320) water(animal, step)?.let { return it }
        if (animal.food <= 300 && eats) food(animal, step)?.let { return it }
        return toppingUp(animal, step)
    }

    /** Rest when worn out, then top up water and food before they run low. */
    private fun toppingUp(animal: Creature, step: LifeStep): Creature? {
        val herbivore = !animal.species.predator
        val eats = herbivore || animal.species == Species.Fox
        // A starving hunter keeps looking for prey however tired it is.
        val starvingWolf = animal.species == Species.Wolf && animal.food < 300
        // Rules v16: once worn out it rests until refreshed, instead of one moment of rest before the next errand.
        val stillResting = ground.steady && animal.goal?.need == Need.Rest && animal.energy < REFRESHED_ENERGY
        if ((animal.energy < 140 || stillResting) && !starvingWolf) rest(animal, step)?.let { return it }
        val thirstAt = if (animal.species == Species.Rabbit) 360 else 440
        if (wants(animal, Need.Water, animal.water, thirstAt, 900)) water(animal, step)?.let { return it }
        if (eats && wants(animal, Need.Food, animal.food, if (herbivore) 620 else 480, 940)) {
            food(animal, step)?.let { return it }
        }
        return null
    }

    /** Wander the home range: walk to a chosen spot, idle there a while, then choose another. */
    private fun roam(animal: Creature, step: LifeStep): Creature {
        val tick = step.tick
        val prior = animal.goal
        if (prior?.need == Need.Roam && prior.cell != animal.cell && (tick + animal.id) % 150L != 0L) {
            return ground.travel(animal, prior, CreatureAction.Walking, animal.species.gait.walk, moving = true)
        }
        if (prior?.need == Need.Roam && prior.cell == animal.cell && (tick + animal.id) % 40L != 0L) {
            return animal.copy(action = CreatureAction.Idle, life = checkNotNull(animal.life).copy(stride = 0))
        }
        val target =
            roamCell(animal, rangeCenter(animal, step), roamRadius(animal.species), habitat(animal.species), tick)
        return ground.travel(
            animal,
            Goal(Need.Roam, target),
            CreatureAction.Walking,
            animal.species.gait.walk,
            moving = true,
        )
    }

    private fun rangeCenter(animal: Creature, step: LifeStep): GridCell = when (animal.species) {
        // A rabbit's range centres on the nearest warren once one is dug.
        Species.Rabbit -> step.warrens.filter { chebyshev(it.cell, animal.cell) <= WARREN_RANGE }
            .minWithOrNull(compareBy<Warren> { octile(it.cell, animal.cell) }.thenBy { grid.cellId(it.cell) })?.cell
            ?: checkNotNull(animal.wildlife).home

        Species.Deer -> step.animals.firstOrNull {
            it.species == Species.Deer && it.id != animal.id &&
                chebyshev(it.cell, animal.cell) <= 20 && it.id < animal.id
        }?.cell ?: checkNotNull(animal.wildlife).home

        else -> checkNotNull(animal.wildlife).home
    }

    private fun habitat(species: Species): (GridCell) -> Boolean = when (species) {
        Species.Rabbit -> { cell -> cell in ground.meadow || cell in ground.edgeSet }
        Species.Deer -> { cell -> cell in ground.naturalCover || cell in ground.meadow }
        Species.Fox -> { cell -> cell in ground.edgeSet || cell in ground.meadow }
        Species.Wolf -> { cell -> cell in ground.reachable }
    }

    private fun roamRadius(species: Species) = when (species) {
        Species.Rabbit -> 6
        Species.Deer -> 9
        Species.Fox -> 10
        Species.Wolf -> 16
    }

    private fun roamCell(
        animal: Creature,
        home: GridCell,
        radius: Int,
        habitat: (GridCell) -> Boolean,
        tick: Long,
    ): GridCell {
        val options = ArrayList<GridCell>()
        for (dz in -radius..radius) {
            for (dx in -radius..radius) {
                val cell = GridCell(home.x + dx, home.z + dz)
                if (cell != animal.cell && cell in ground.reachable && habitat(cell) &&
                    chebyshev(cell, animal.cell) <= 12
                ) {
                    options.add(cell)
                }
            }
        }
        if (options.isEmpty()) return if (home in ground.reachable) home else animal.cell
        return options[lifeRoll(ground.seed, tick, animal.id, ROLL_ROAM, options.size)]
    }

    private fun water(animal: Creature, step: LifeStep): Creature? {
        val prior = animal.goal
        val bank = if (prior?.need == Need.Water && prior.cell in step.springs) {
            prior.cell
        } else {
            step.springs.minWithOrNull(compareBy<GridCell> { octile(animal.cell, it) }.thenBy(grid::cellId))
                ?: return null
        }
        if (bank == animal.cell) {
            return animal.copy(
                goal = Goal(Need.Water, bank),
                water = minOf(MAX_RESERVE, animal.water + 31),
                action = CreatureAction.Drinking,
                life = checkNotNull(animal.life).copy(stride = 0),
            )
        }
        return ground.travel(
            animal,
            Goal(Need.Water, bank),
            CreatureAction.Walking,
            animal.species.gait.walk,
            moving = false,
        )
    }

    private fun food(animal: Creature, step: LifeStep): Creature? {
        val prior = animal.goal
        val patches = step.patches
        val current = prior?.takeIf { it.need == Need.Food }?.let { patches.getOrNull(ground.patchCells[it.cell]) }
        // A patch others are already working is worth less; a grazed-out one is left for fresher grass.
        // Rules v16: an animal on its way keeps to the patch it chose while it can still eat there, rather than
        // turning between two thin patches as the crowd at each shifts.
        val onTheWay = ground.steady && current != null && current.cell != animal.cell
        val patch =
            current?.takeIf { edible(it, animal.species) && (it.biomass >= FRESH_GRASS || onTheWay) }
                ?: bestPatch(animal, patches, step)
                ?: return null
        if (patch.cell != animal.cell) {
            return ground.travel(
                animal,
                Goal(Need.Food, patch.cell),
                CreatureAction.Walking,
                animal.species.gait.walk,
                moving = false,
            )
        }
        val life = checkNotNull(animal.life).copy(stride = 0)
        if ((step.tick + animal.id) % 4L != 0L) {
            return animal.copy(goal = Goal(Need.Food, patch.cell), action = CreatureAction.Eating, life = life)
        }
        val index = ground.patchCells[patch.cell]
        val eaten = minOf(patch.availableBrowse(true), if (animal.species == Species.Fox) 5 else 10)
        val nutrition = when (animal.species) {
            Species.Rabbit -> if (patch.kind == ForageKind.Meadow) 4 else 3
            Species.Deer -> if (patch.kind == ForageKind.Browse) 5 else 3
            else -> 4
        }
        val left = patch.biomass - eaten
        // Rules v14: ground grazed to the roots wears thin and regrows slowly for a while.
        val worn = ground.land && left * 100 < patch.capacity * WORN_PERCENT
        patches[index] = patch.copy(biomass = left, wornUntil = if (worn) step.tick + WORN_TICKS else patch.wornUntil)
        // Rabbits take most of their water from the grass they eat.
        val moisture = if (animal.species == Species.Rabbit) eaten * 3 else 0
        return animal.copy(
            goal = Goal(Need.Food, patch.cell),
            food = minOf(MAX_RESERVE, animal.food + eaten * nutrition),
            water = minOf(MAX_RESERVE, animal.water + moisture),
            action = CreatureAction.Eating,
            life = life,
        )
    }

    /** The edible patch with the lowest cost (distance and crowding, less liking and biomass), lowest id on a tie; one pass. */
    private fun bestPatch(animal: Creature, patches: List<ForagePatch>, step: LifeStep): ForagePatch? {
        // Others at each patch: everyone feeding there, less this animal itself.
        val own = step.byId[animal.id]?.goal?.takeIf { it.need == Need.Food }?.cell
        fun crowd(cell: GridCell) = (step.feeding[cell] ?: 0) - if (cell == own) 1 else 0
        var best: ForagePatch? = null
        var bestCost = 0
        for (it in patches) {
            if (!edible(it, animal.species)) continue
            val run = octile(animal.cell, it.cell) + crowd(it.cell) * 25
            val liked = when (animal.species) {
                Species.Rabbit -> (if (it.kind == ForageKind.Meadow) 60 else 0) + if (nearCover(it.cell)) 40 else 0
                Species.Deer -> if (it.kind == ForageKind.Browse) 50 else 0
                else -> 0
            }
            val cost = run - liked - it.biomass / 8
            if (best == null || cost < bestCost || (cost == bestCost && it.id < best.id)) {
                best = it
                bestCost = cost
            }
        }
        return best
    }

    private fun edible(patch: ForagePatch, species: Species): Boolean {
        val available = patch.availableBrowse(true)
        return when (species) {
            // Rules v14: rabbits graze; the shrubs are left to the deer that browse them.
            Species.Rabbit -> available >= 5 && (patch.kind == ForageKind.Meadow || (!ground.land && available >= 22))

            Species.Deer -> available >= 5

            Species.Fox -> patch.kind == ForageKind.Browse && available >= 14

            Species.Wolf -> false
        }
    }

    private fun nearCover(cell: GridCell) = cell in ground.nearCover

    private fun rest(animal: Creature, step: LifeStep): Creature? {
        val tick = step.tick
        val life = checkNotNull(animal.life)
        val shelter: GridCell = when (animal.species) {
            Species.Rabbit -> {
                val warren = step.warrens.filter { chebyshev(it.cell, animal.cell) <= 10 }
                    .minWithOrNull(
                        compareBy<Warren> {
                            octile(it.cell, animal.cell)
                        }.thenBy { grid.cellId(it.cell) },
                    )?.cell
                val mayDig = warren == null && step.warrens.size < ground.limits.warrens && animal.matureAt <= tick
                if (mayDig && step.warrens.none { chebyshev(it.cell, animal.cell) < WARREN_SPACING } &&
                    diggable(animal.cell)
                ) {
                    return animal.copy(
                        goal = Goal(Need.Den, animal.cell),
                        action = CreatureAction.Digging,
                        life = life.copy(busyUntil = tick + DIG_TICKS, stride = 0),
                    )
                }
                warren ?: nearestCover(animal.cell) ?: animal.cell
            }

            Species.Wolf -> step.packs[step.packOf[animal.id] ?: 0]?.den ?: nearestCover(animal.cell) ?: animal.cell

            else -> nearestCover(animal.cell) ?: animal.cell
        }
        if (shelter == animal.cell || chebyshev(shelter, animal.cell) <= 0) {
            val sleeping = step.night != (animal.species == Species.Wolf)
            return animal.copy(
                goal = Goal(Need.Rest, animal.cell),
                energy = minOf(MAX_RESERVE, animal.energy + 29),
                action = if (sleeping) CreatureAction.Sleeping else CreatureAction.Resting,
                life = life.copy(stride = 0),
            )
        }
        return ground.travel(
            animal,
            Goal(Need.Rest, shelter),
            CreatureAction.Walking,
            animal.species.gait.walk,
            moving = true,
        )
    }

    private fun burrow(animal: Creature, step: LifeStep): Creature? {
        val tick = step.tick
        if (animal.matureAt > tick || step.warrens.size >= ground.limits.warrens) return null
        if (step.warrens.any { chebyshev(it.cell, animal.cell) <= WARREN_RANGE }) return null
        if (!diggable(animal.cell)) return null
        if (step.animals.any {
                it.id != animal.id && it.action == CreatureAction.Digging &&
                    chebyshev(it.cell, animal.cell) < WARREN_SPACING
            }
        ) {
            return null
        }
        return animal.copy(
            goal = Goal(Need.Den, animal.cell),
            action = CreatureAction.Digging,
            life = checkNotNull(animal.life).copy(busyUntil = tick + DIG_TICKS, stride = 0),
        )
    }

    private fun diggable(cell: GridCell) = cell in ground.meadow && ground.navigation.adjacent(cell).size >= 3 &&
        (nearCover(cell) || ground.navigation.adjacent8(cell).any { it in ground.edgeSet })

    private fun nearestCover(from: GridCell): GridCell? {
        if (from in ground.cover) return from
        for (ring in 1..12) {
            var best: GridCell? = null
            for (dz in -ring..ring) {
                for (dx in -ring..ring) {
                    if (maxOf(abs(dx), abs(dz)) != ring) continue
                    val cell = GridCell(from.x + dx, from.z + dz)
                    if (cell in ground.cover && cell in ground.reachable &&
                        (best == null || grid.cellId(cell) < grid.cellId(best))
                    ) {
                        best = cell
                    }
                }
            }
            if (best != null) return best
        }
        return null
    }

    private fun wolfDay(animal: Creature, step: LifeStep): Creature? {
        val packId = step.packOf[animal.id] ?: 0
        val pack = step.packs[packId] ?: return loneWolf(animal, step)
        val members = step.animals.filter { it.species == Species.Wolf && step.packOf[it.id] == packId }
        // Rules v14: the pack follows the grown wolf that leads its hunts, never a pup that happens to come first.
        val leader = if (ground.land) {
            members.firstOrNull {
                it.matureAt <= step.tick
            } ?: members.first()
        } else {
            members.first()
        }
        denTime(animal, step, pack, members)?.let { return it }
        // Night patrol: the leader ranges the territory; the others keep with it.
        if (animal.id != leader.id) return keepWithLeader(animal, leader)
        return patrol(animal, step, pack, members)
    }

    /** A lone wolf looks for company, and on the living land follows the scent of prey when hungry. */
    private fun loneWolf(animal: Creature, step: LifeStep): Creature? {
        val other = step.animals.firstOrNull {
            it.species == Species.Wolf && it.id != animal.id && hasRoomFor(step, step.packOf[it.id] ?: 0) &&
                chebyshev(it.cell, animal.cell) <= ground.limits.loneSearch
        }
        if (other != null && chebyshev(other.cell, animal.cell) > 2) {
            return ground.travel(
                animal,
                Goal(Need.Rally, other.cell),
                CreatureAction.Walking,
                animal.species.gait.walk,
                moving = true,
            )
        }
        if (!ground.land || animal.food >= SCENT_HUNGER) return null
        val goal = animal.goal
        val following =
            goal?.need == Need.Roam && goal.cell != animal.cell && (step.tick + animal.id) % SCENT_REFRESH != 0L
        val trail = if (following) checkNotNull(goal).cell else scent(animal, 1, step)
        return trail?.let {
            ground.travel(animal, Goal(Need.Roam, it), CreatureAction.Walking, animal.species.gait.walk, moving = true)
        }
    }

    /** A lone wolf may join a wolf with no pack, or one whose pack is not yet full. */
    private fun hasRoomFor(step: LifeStep, pack: Int) =
        pack == 0 || step.animals.count { m -> step.packOf[m.id] == pack } < PACK_LIMIT

    /** Dusk howling at the den, the day's rest when the pack is fed, and the walk home before dusk. */
    private fun denTime(animal: Creature, step: LifeStep, pack: Pack, members: List<Creature>): Creature? {
        val tick = step.tick
        val life = checkNotNull(animal.life)
        val phase = step.phase
        // Dusk: the pack gathers at the den and howls.
        if (phase in 600..<610 && chebyshev(animal.cell, pack.den) <= 4) {
            return animal.copy(
                goal = Goal(Need.Den, pack.den),
                action = CreatureAction.Howling,
                life = life.copy(busyUntil = tick + HOWL_TICKS, stride = 0),
            )
        }
        // By day a fed pack rests at the den. Rules v14: the pack rests only when it is fed as a whole, so a hungry pack
        // keeps hunting through the day instead of sleeping while its leader starves.
        val fed = if (ground.land) members.sumOf { it.food } / members.size >= SCENT_HUNGER else animal.food >= 420
        if (!step.night && phase < 560 && fed && chebyshev(animal.cell, pack.den) <= 1) {
            return animal.copy(
                goal = Goal(Need.Den, pack.den),
                energy = minOf(MAX_RESERVE, animal.energy + 20),
                action = CreatureAction.Sleeping,
                life = life.copy(stride = 0),
            )
        }
        if ((!step.night && phase < 560 && fed) || phase in 560..<600) {
            return ground.travel(
                animal,
                Goal(Need.Den, pack.den),
                CreatureAction.Walking,
                animal.species.gait.walk,
                moving = false,
            )
        }
        return null
    }

    /** A pack member keeps within a few cells of its leader, running when it falls far behind. */
    private fun keepWithLeader(animal: Creature, leader: Creature): Creature {
        val apart = chebyshev(animal.cell, leader.cell)
        val rally = Goal(Need.Rally, leader.cell)
        return when {
            apart > 8 -> ground.travel(
                animal,
                rally,
                CreatureAction.Walking,
                ground.sprint(animal) * 3 / 4,
                moving = true,
            )

            apart > 3 -> ground.travel(animal, rally, CreatureAction.Walking, animal.species.gait.walk, moving = true)

            else -> animal.copy(
                goal = rally,
                action = CreatureAction.Idle,
                life = checkNotNull(animal.life).copy(stride = 0),
            )
        }
    }

    /** The leader ranges the territory, wider when the pack is hungry. */
    private fun patrol(animal: Creature, step: LifeStep, pack: Pack, members: List<Creature>): Creature {
        val tick = step.tick
        val prior = animal.goal
        val hunger = members.sumOf { it.food } / members.size
        val range = if (hunger < 450) ground.limits.hungryTerritory else TERRITORY
        // Rules v14: a hungry pack re-reads the scent often, so it closes on prey that moved instead of the cell it left.
        val keep = if (ground.land && hunger < SCENT_HUNGER) SCENT_REFRESH else 200L
        val onRound = prior?.need == Need.Roam && prior.cell != animal.cell && (tick + animal.id) % keep != 0L
        val target = if (onRound) {
            checkNotNull(prior).cell
        } else {
            // Rules v14: a hungry pack follows the scent of prey beyond its usual round.
            (if (ground.land && hunger < SCENT_HUNGER) scent(animal, members.size, step) else null)
                ?: roamCell(animal, pack.den, range, { true }, tick)
        }
        return ground.travel(
            animal,
            Goal(Need.Roam, target),
            CreatureAction.Walking,
            animal.species.gait.walk,
            moving = true,
        )
    }

    /** Rules v14: the nearest prey a hungry wolf (or its pack of [hunters]) could take, within [SCENT_REACH]. */
    private fun scent(wolf: Creature, hunters: Int, step: LifeStep): GridCell? = step.animals.asSequence()
        .filter {
            it.species in Species.Wolf.prey() && (it.species != Species.Deer || hunters >= 2) &&
                !ground.refuge(it) &&
                chebyshev(it.cell, wolf.cell) <= SCENT_REACH
        }
        .minWithOrNull(compareBy<Creature> { octile(it.cell, wolf.cell) }.thenBy { it.id })?.cell

    private fun mate(animal: Creature, step: LifeStep): Creature? {
        val tick = step.tick
        val life = checkNotNull(animal.life)
        if (!readyToMate(animal, tick)) return null
        val partner = step.animals.asSequence().filter {
            it.species == animal.species && checkNotNull(it.life).sex != life.sex && readyToMate(it, tick) &&
                chebyshev(it.cell, animal.cell) <= mateReach(animal.species) &&
                (animal.species != Species.Wolf || breedingPair(animal, it, step))
        }.minWithOrNull(compareBy<Creature> { octile(it.cell, animal.cell) }.thenBy { it.id }) ?: return null
        if (chebyshev(partner.cell, animal.cell) <= 1) {
            val female = life.sex == Sex.Female
            val room = step.animals.count { it.species == animal.species } < ground.limits.of(animal.species)
            return animal.copy(
                goal = Goal(Need.Mate, partner.cell),
                action = CreatureAction.Courting,
                breedAfter = if (female) animal.breedAfter else later(tick, MALE_REST),
                life = life.copy(
                    busyUntil = tick + COURT_TICKS,
                    stride = 0,
                    pregnantUntil = if (female && room) {
                        later(tick, animal.species.gestation())
                    } else {
                        life.pregnantUntil
                    },
                ),
            )
        }
        return ground.travel(
            animal,
            Goal(Need.Mate, partner.cell),
            CreatureAction.Walking,
            animal.species.gait.walk,
            moving = true,
        )
    }

    private fun readyToMate(animal: Creature, tick: Long): Boolean {
        val life = checkNotNull(animal.life)
        val reserve = when (animal.species) {
            Species.Rabbit -> 560
            Species.Deer -> 650
            Species.Fox -> 560
            Species.Wolf -> 500
        }
        return animal.matureAt <= tick && animal.breedAfter <= tick && life.pregnantUntil == 0L &&
            animal.action != CreatureAction.Fleeing && (life.threat == 0L || life.heard) &&
            animal.food >= reserve && animal.water >= 380 && animal.energy >= 300
    }

    private fun breedingPair(a: Creature, b: Creature, step: LifeStep): Boolean {
        val pack = step.packOf[a.id] ?: 0
        if (pack == 0 || step.packOf[b.id] != pack) return false
        val members = step.animals.filter {
            it.species == Species.Wolf && step.packOf[it.id] == pack &&
                it.matureAt <= step.tick
        }
        val female = members.firstOrNull { checkNotNull(it.life).sex == Sex.Female }?.id
        val male = members.firstOrNull { checkNotNull(it.life).sex == Sex.Male }?.id
        return setOf(a.id, b.id) == setOf(female, male)
    }
}
