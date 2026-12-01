package id.branchworld.simulation.ecology.life

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.Goal
import id.branchworld.simulation.ecology.Need
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.WorldChronicle
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.settlement.record
import id.branchworld.simulation.ecology.wildlife.later

/** Foxes and wolves: choosing prey, the chase and the catch, and the escapes the chronicle remembers. */
internal class PredatorBehaviour(private val ground: LifeGround) {
    /** Escapes noticed while the solo hunters gave up this tick; recorded by the engine pass that owns the chronicle. */
    val pendingEscapes = mutableListOf<Pair<Creature, Creature>>()

    fun hunt(animal: Creature, step: LifeStep): Creature? {
        val life = checkNotNull(animal.life)
        val packId = step.packOf[animal.id] ?: life.packId
        val pack = step.packs[packId]
        if (pack != null) return if (pack.target != 0L) packChase(animal, step, packId, pack.target) else null
        // Foxes and lone wolves hunt alone.
        return if (checkNotNull(animal.wildlife).prey != null) soloChase(animal, step) else seekPrey(animal, step)
    }

    /** A pack member runs at the pack's quarry; the others cut across its path to head it off. */
    private fun packChase(animal: Creature, step: LifeStep, packId: Int, targetId: Long): Creature? {
        val life = checkNotNull(animal.life)
        val target = step.byId[targetId] ?: return null
        val leader = step.animals.first { it.species == Species.Wolf && step.packOf[it.id] == packId }
        val range = chebyshev(animal.cell, target.cell)
        val aim = if (animal.id == leader.id || range <= 2) target.cell else intercept(target, step)
        val alarmed = checkNotNull(target.life).threat != 0L
        val chasing = range <= CHASE_RANGE || alarmed || animal.action == CreatureAction.Chasing
        val chaseFrom = if (life.chaseFrom == 0L) step.tick else life.chaseFrom
        return ground.travel(
            animal.copy(life = life.copy(chaseFrom = chaseFrom)),
            Goal(Need.Hunt, aim),
            if (chasing) CreatureAction.Chasing else CreatureAction.Stalking,
            if (chasing) ground.sprint(animal) else animal.species.gait.stalk,
            moving = true,
        )
    }

    /** A solo hunter keeps after its prey until it reaches cover, gets away, or the hunter tires. */
    private fun soloChase(animal: Creature, step: LifeStep): Creature {
        val tick = step.tick
        val life = checkNotNull(animal.life)
        val wild = checkNotNull(animal.wildlife)
        val prior = wild.prey?.let(step.byId::get)
        val spent = tick - life.chaseFrom > SOLO_HUNT_TICKS || life.stamina < GIVE_UP_STAMINA
        if (prior == null || ground.refuge(prior) || spent || chebyshev(prior.cell, animal.cell) > 14) {
            if (prior != null && tick - life.chaseFrom >= ESCAPE_TICKS && animal.action == CreatureAction.Chasing) {
                pendingEscapes.add(prior to animal)
            }
            return animal.copy(
                goal = null,
                action = CreatureAction.Idle,
                wildlife = wild.copy(prey = null, huntUntil = later(tick, SOLO_RECOVERY)),
                life = life.copy(chaseFrom = 0),
            )
        }
        val range = chebyshev(animal.cell, prior.cell)
        val chasing =
            range <= CHASE_RANGE || checkNotNull(prior.life).threat != 0L || animal.action == CreatureAction.Chasing
        return ground.travel(
            animal,
            Goal(Need.Hunt, prior.cell),
            if (chasing) CreatureAction.Chasing else CreatureAction.Stalking,
            if (chasing) ground.sprint(animal) else animal.species.gait.stalk,
            moving = true,
        )
    }

    /** A hungry, rested hunter scans for the nearest prey it can see and begins to stalk it. */
    private fun seekPrey(animal: Creature, step: LifeStep): Creature? {
        val tick = step.tick
        val life = checkNotNull(animal.life)
        val wild = checkNotNull(animal.wildlife)
        val hungerAt = when {
            animal.species == Species.Wolf -> 720
            ground.land -> LAND_FOX_HUNGER
            else -> 640
        }
        val resting = animal.food >= hungerAt || tick < wild.huntUntil || animal.matureAt > tick
        val unready = life.stamina < HUNT_STAMINA || animal.water < 150
        if (resting || (tick + animal.id) % SCAN_EVERY != 0L || unready || preyTooScarce(animal, step)) return null
        val sight = if (animal.species == Species.Wolf) WOLF_SIGHT else FOX_SIGHT
        val target = step.animals.asSequence()
            .filter {
                it.species in animal.species.prey() && (it.species != Species.Deer) && !ground.refuge(it) &&
                    ground.sees(animal.cell, it.cell, sight)
            }
            .minWithOrNull(compareBy<Creature> { octile(animal.cell, it.cell) }.thenBy { it.id }) ?: return null
        return ground.travel(
            animal.copy(
                wildlife = wild.copy(prey = target.id, huntUntil = later(tick, SOLO_HUNT_TICKS)),
                life = life.copy(chaseFrom = tick),
            ),
            Goal(Need.Hunt, target.cell),
            CreatureAction.Stalking,
            animal.species.gait.stalk,
            moving = true,
        )
    }

    /** Rules v14: where rabbits are few, a fox lives on berries and a lone wolf waits until it is desperate. */
    private fun preyTooScarce(animal: Creature, step: LifeStep): Boolean {
        val fox = animal.species == Species.Fox
        return ground.land && animal.food >= (if (fox) FOX_DESPERATE else WOLF_DESPERATE) &&
            !rabbitsPlentiful(
                animal.cell,
                step.animals,
                Species.Fox.takeIf { fox },
                1,
                if (fox) FOX_PREY_SHARE else WOLF_PREY_SHARE,
            )
    }

    fun drainEscapes(chronicle: WorldChronicle, tick: Long): WorldChronicle {
        var log = chronicle
        for ((prey, hunter) in pendingEscapes) log = escaped(log, tick, prey, hunter)
        pendingEscapes.clear()
        return log
    }

    fun escaped(chronicle: WorldChronicle, tick: Long, prey: Creature, hunter: Creature): WorldChronicle {
        if (chronicle.events.any {
                it.kind == WorldEventKind.Escaped && it.subject == prey.id.toSubject() &&
                    tick - it.tick < 300
            }
        ) {
            return chronicle
        }
        return chronicle.record(
            tick,
            WorldEventKind.Escaped,
            prey.cell,
            prey.id.toSubject(),
            hunter.id.toSubject(),
        ).first
    }

    /** Where a flanking wolf should run to cut the prey off: a few cells ahead of it, or on its way to safety. */
    private fun intercept(target: GridCell, ahead: CreatureHeading): GridCell {
        val (dx, dz) = ahead.delta()
        for (lead in 3 downTo 1) {
            val cell = GridCell(target.x + dx * lead, target.z + dz * lead)
            if (cell in ground.reachable) return cell
        }
        return target
    }

    private fun intercept(target: Creature, step: LifeStep): GridCell {
        val goal = target.goal?.takeIf { it.need == Need.Flee || it.need == Need.Hide }?.cell
        if (goal != null && goal != target.cell && ground.reachable.contains(goal)) {
            // Run for the point between the prey and the shelter it is making for.
            val mid = GridCell((target.cell.x + goal.x) / 2, (target.cell.z + goal.z) / 2)
            if (mid in ground.reachable) return mid
        }
        return intercept(target.cell, target.heading)
    }
}

/**
 * Rules v14: are rabbits plentiful around [cell], at least [share] for each hunter within [PREY_REACH]? Hunters are
 * the foxes there when [rivals] is a fox, otherwise [hunters] (a lone wolf or a pack). A hunter that is not desperate
 * leaves scarce rabbits alone, so they find a refuge in their scarcity and predators turn to other food.
 */
internal fun rabbitsPlentiful(
    cell: GridCell,
    animals: Collection<Creature>,
    rivals: Species?,
    hunters: Int,
    share: Int,
): Boolean {
    var rabbits = 0
    var others = 0
    for (other in animals) {
        if (chebyshev(other.cell, cell) > PREY_REACH) continue
        if (other.species == Species.Rabbit) {
            rabbits++
        } else if (other.species == rivals) {
            others++
        }
    }
    return rabbits >= share * maxOf(hunters, others, 1)
}
