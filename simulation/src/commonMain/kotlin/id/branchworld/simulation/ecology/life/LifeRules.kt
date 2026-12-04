package id.branchworld.simulation.ecology.life

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.Goal
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.MAX_RESERVE
import id.branchworld.simulation.ecology.Need
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.KeeperAct
import id.branchworld.simulation.ecology.chronicle.WorldChronicle
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.environment.availableBrowse
import id.branchworld.simulation.ecology.fire.FireView
import id.branchworld.simulation.ecology.settlement.record
import id.branchworld.simulation.ecology.wildlife.SURVIVAL_TICKS
import id.branchworld.simulation.ecology.wildlife.WildlifeEvent
import id.branchworld.simulation.ecology.wildlife.WildlifeHistory
import id.branchworld.simulation.ecology.wildlife.WildlifeLife
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone
import id.branchworld.simulation.ecology.wildlife.later
import id.branchworld.simulation.ecology.wildlife.lifespan
import id.branchworld.simulation.ecology.wildlife.maturityTicks

/** Why the player cannot set something down at a cell. */
enum class PlacementCheck {
    Ok,
    Water,
    Unreachable,
    Unsuitable,
    Occupied,
    Burning,
    SpeciesFull,
    IslandFull,
    PlantsFull,
    NotLiving,
}

/** The rules-v12 creature step's result. The engine builds the ledger from the explicit counts. */
internal class LifeTurn(
    val animals: List<Creature>,
    val nextId: Long,
    val history: WildlifeHistory,
    val life: LifeState,
    val chronicle: WorldChronicle,
    val born: Long,
    val died: Long,
)

/** A player's placement waiting to be applied on this tick. */
internal data class Arrival(val species: Species, val cell: GridCell)

/**
 * Rules v12 creature behaviour. Every animal decides from what it can perceive on the previous tick, so the order in
 * which creatures are processed never changes a decision; random choices are counter-based [lifeRoll]s.
 */
@Suppress("LargeClass") // Versioned rule owner; splitting it is an architecture change (AGENTS.md 5.1).
internal class LifeRules(island: IslandEcology, rules: Int) {
    private val ground = LifeGround(island, rules)
    private val grid = island.grid
    val placement = LifePlacement(ground)
    private val prey = PreyBehaviour(ground)
    private val predators = PredatorBehaviour(ground)
    private val everyday = EverydayNeeds(ground)

    // ----- placement -----

    // ----- the step -----

    fun advance(
        previous: EcologyState,
        tick: Long,
        recharge: Int,
        patches: MutableList<ForagePatch>,
        fire: FireView?,
        removals: List<Long>,
        arrivals: List<Arrival>,
        chronicleIn: WorldChronicle,
    ): LifeTurn = LifeTick(previous, tick, recharge, patches, fire, arrivals, chronicleIn).run(removals)

    /**
     * One tick of rules v12 life. The phases run in a fixed order: the player's lifting out, packs, pack hunts, every
     * animal's action, catches, digging, births, the player's arrivals, the chronicle, and the census.
     */
    private inner class LifeTick(
        val previous: EcologyState,
        val tick: Long,
        val recharge: Int,
        val patches: MutableList<ForagePatch>,
        val fire: FireView?,
        val arrivals: List<Arrival>,
        chronicleIn: WorldChronicle,
    ) {
        var life = checkNotNull(previous.life)
        var chronicle = chronicleIn
        val events = mutableListOf<WildlifeEvent>()
        var start: List<Creature> = emptyList()
        var byId: Map<Long, Creature> = emptyMap()
        val packOf = HashMap<Long, Int>()
        var packs: List<Pack> = emptyList()
        val animals = ArrayList<Creature>(previous.creatures.size + arrivals.size + 8)
        val diggings = mutableListOf<GridCell>()
        var died = 0L
        val deaths = mutableListOf<Creature>()
        var warrens: List<Warren> = emptyList()
        var nextId = previous.nextEntityId
        var born = 0L
        var placed = 0L
        var census: List<Census> = emptyList()

        fun run(removals: List<Long>): LifeTurn {
            ground.begin(previous.terrain.key.seed, patches, fire?.bare ?: emptySet(), life.warrens)
            liftOut(removals)
            byId = start.associateBy { it.id }
            gatherPacks()
            packs = packs.map(::decideHunt)
            act()
            chronicle = predators.drainEscapes(chronicle, tick)
            resolveCatches()
            standDown()
            finishWarrens()
            bearYoung()
            admitArrivals()
            recordVanished()
            takeCensus()
            return finish()
        }

        private fun liftOut(removals: List<Long>) {
            val removed = removals.toSet()
            start = previous.creatures.filter { animal ->
                if (animal.id !in removed) {
                    true
                } else {
                    events.add(animal.event(tick, WildlifeMilestone.Removed))
                    false
                }
            }
        }

        /** Packs: drop the dead, dissolve lone survivors, then let lone wolves join or form packs. */
        private fun gatherPacks() {
            for (animal in start) {
                if (animal.species ==
                    Species.Wolf
                ) {
                    packOf[animal.id] = checkNotNull(animal.life).packId
                }
            }
            packs = life.packs.filter { pack -> packOf.values.count { it == pack.id } >= 2 }
            val kept = packs.mapTo(HashSet()) { it.id }
            for ((id, pack) in packOf) if (pack != 0 && pack !in kept) packOf[id] = 0
            for (wolf in start.filter { it.species == Species.Wolf && packOf[it.id] == 0 && it.matureAt <= tick }) {
                if (packOf[wolf.id] != 0) continue
                val joined = packs.firstOrNull { pack ->
                    val members = packOf.filterValues { it == pack.id }.keys
                    members.size < PACK_LIMIT &&
                        members.any { chebyshev(byId.getValue(it).cell, wolf.cell) <= PACK_REACH }
                }
                if (joined != null) {
                    packOf[wolf.id] = joined.id
                    continue
                }
                if (packs.size >= ground.limits.packs) continue
                val partner = start.firstOrNull {
                    it.id != wolf.id && it.species == Species.Wolf && packOf[it.id] == 0 && it.matureAt <= tick &&
                        chebyshev(it.cell, wolf.cell) <= PACK_REACH
                } ?: continue
                val pack = Pack(life.nextPackId, tick, ground.denFor(wolf.cell, partner.cell, packs))
                packs = (packs + pack).sortedBy { it.id }
                life = life.copy(nextPackId = life.nextPackId + 1)
                packOf[wolf.id] = pack.id
                packOf[partner.id] = pack.id
                val placedWolves = chronicle.events.lastOrNull {
                    it.kind == WorldEventKind.KeeperAct &&
                        it.detail == KeeperAct.Place.code && it.subject == Species.Wolf.canonicalId
                }?.ref
                chronicle =
                    chronicle.record(
                        tick,
                        WorldEventKind.PackFormed,
                        pack.den,
                        pack.id,
                        2,
                        listOfNotNull(placedWolves),
                    ).first
            }
        }

        private fun membersOf(pack: Int) = start.filter { it.species == Species.Wolf && packOf[it.id] == pack }

        /** Pack hunts are decided once per pack from what any member can see. */
        private fun decideHunt(pack: Pack): Pack {
            val members = membersOf(pack.id)
            val leader = members.firstOrNull { it.matureAt <= tick } ?: members.first()
            var current = pack
            val target = byId[pack.target]
            if (pack.target != 0L) {
                val tiring = checkNotNull(leader.life).stamina < GIVE_UP_STAMINA
                val safe = target != null && ground.refuge(target)
                if (target == null || tiring || safe || tick - pack.huntFrom > PACK_HUNT_TICKS) {
                    if (target != null && tick - pack.huntFrom >= ESCAPE_TICKS) {
                        chronicle = predators.escaped(chronicle, tick, target, leader)
                    }
                    current = current.copy(target = 0, huntFrom = 0)
                }
            }
            val settled = members.all { tick >= checkNotNull(it.wildlife).huntUntil || it.wildlife.prey != null }
            // Rules v14: like a lone hunter, a pack sets out only once its leader has its wind back; before, a tired
            // leader started and dropped a hunt every few ticks and never recovered.
            val rested = !ground.land || checkNotNull(leader.life).stamina >= HUNT_STAMINA
            if (current.target == 0L && settled && rested && (tick + pack.id) % SCAN_EVERY == 0L) {
                val hunger = members.sumOf { it.food } / members.size
                // Rules v14: by day a pack sets out once it is hungry enough to follow scent, not only when nearly starving.
                if (hunger < if (ground.land) maxOf(packHunger(tick), SCENT_HUNGER) else packHunger(tick)) {
                    val choice = choosePackPrey(members, leader, hunger)
                    if (choice != null) current = current.copy(target = choice.id, huntFrom = tick)
                }
            }
            return current
        }

        /** The prey a pack chooses from all its members can see: the nearest, young and deer first for big packs. */
        private fun choosePackPrey(members: List<Creature>, leader: Creature, hunger: Int): Creature? {
            val seen = start.asSequence()
                .filter {
                    it.species in Species.Wolf.prey() && (it.species != Species.Deer || members.size >= 2) &&
                        !ground.refuge(it)
                }
                .filter { prey -> members.any { ground.sees(it.cell, prey.cell, WOLF_SIGHT) } }
                .toList()
            // Rules v14: where rabbits are scarce a pack that is not desperate turns to the deer it can see.
            val switching =
                ground.land && hunger >= WOLF_DESPERATE && seen.any { it.species == Species.Deer } &&
                    !rabbitsPlentiful(leader.cell, start, null, members.size, WOLF_PREY_SHARE)
            return seen.asSequence()
                .filter { !switching || it.species != Species.Rabbit }
                .minWithOrNull(
                    compareBy<Creature> { prey ->
                        octile(leader.cell, prey.cell) -
                            (if (prey.species == Species.Deer && members.size >= 3) 40 else 0) -
                            (if (prey.matureAt > tick) 20 else 0)
                    }.thenBy { it.id },
                )
        }

        private fun act() {
            // Rabbits that saw danger themselves thump; neighbours who hear it stand ready to run.
            val thumpers = start.filter {
                it.species == Species.Rabbit &&
                    it.life?.let { l -> l.threat != 0L && !l.heard && l.alarmUntil > tick } == true
            }

            val packById = packs.associateBy { it.id }
            val context = LifeStep(
                tick, recharge, patches, previous.springs, fire, byId, packOf, packById, life.warrens, thumpers,
            )
            for (animal in start) {
                val lived = checkNotNull(animal.wildlife)
                if (tick - lived.bornAt >= animal.lifespan()) {
                    events.add(animal.event(tick, WildlifeMilestone.OldAge))
                    died++
                    deaths.add(animal)
                    continue
                }
                val next = act(animal, context)
                if (next.depletedTicks >= SURVIVAL_TICKS) {
                    events.add(next.event(tick, WildlifeMilestone.Scarcity))
                    died++
                    deaths.add(next)
                    if (next.food == 0 && (next.species.predator || !chronicle.starvedRecently(next.species, tick))) {
                        val hunger = chronicle.events.lastOrNull { event ->
                            (event.kind == WorldEventKind.Crash || event.kind == WorldEventKind.Vanished) &&
                                Species.entries.firstOrNull { it.canonicalId == event.detail } in next.species.prey()
                        }?.ref
                        chronicle = chronicle.record(
                            tick,
                            WorldEventKind.Starved,
                            next.cell,
                            next.id.toSubject(),
                            next.species.canonicalId,
                            listOfNotNull(hunger),
                        ).first
                    }
                    continue
                }
                if (next.action == CreatureAction.Digging &&
                    checkNotNull(next.life).busyUntil == tick + 1
                ) {
                    diggings.add(next.cell)
                }
                animals.add(next)
            }
        }

        private fun resolveCatches() {
            // Catches: a chasing hunter on or beside unsheltered prey.
            val packById = packs.associateBy { it.id }
            val caught = HashSet<Long>()
            val index = HashMap<Long, Int>()
            for (i in animals.indices) index[animals[i].id] = i
            for (i in animals.indices) {
                val hunter = animals[i]
                if (!hunter.species.predator || hunter.action != CreatureAction.Chasing) continue
                val hunterLife = checkNotNull(hunter.life)
                val hunterPack = packOf[hunter.id] ?: hunterLife.packId
                val packTarget = packById[hunterPack]?.target?.takeIf { it != 0L }
                val targetId = packTarget ?: hunter.wildlife?.prey ?: continue
                if (targetId in caught) continue
                val preyIndex = index[targetId] ?: continue
                val prey = animals[preyIndex]
                if (ground.refuge(prey)) continue
                val reach = chebyshev(hunter.cell, prey.cell)
                if (reach > 1) continue
                if (!catchSucceeds(hunter, prey, reach, hunterPack)) continue
                caught.add(prey.id)
                recordCatch(i, hunter, prey, hunterPack)
            }
            if (caught.isNotEmpty()) {
                for (id in caught) deaths.add(animals[checkNotNull(index[id])])
                animals.removeAll { it.id in caught }
                died += caught.size
            }
        }

        /** A catch: the prey's end, the chronicle's first or notable hunt, the meal, and the pack's rest. */
        private fun recordCatch(i: Int, hunter: Creature, prey: Creature, hunterPack: Int) {
            events.removeAll { it.id == prey.id }
            events.add(prey.event(tick, WildlifeMilestone.Caught))
            val packFormed = chronicle.events.lastOrNull {
                it.kind == WorldEventKind.PackFormed && it.subject == hunterPack
            }?.ref
            if (checkNotNull(hunter.life).kills == 0 || prey.species == Species.Deer) {
                chronicle = chronicle.record(
                    tick,
                    WorldEventKind.Hunted,
                    prey.cell,
                    hunter.id.toSubject(),
                    prey.species.canonicalId,
                    listOfNotNull(packFormed),
                ).first
            }
            feedOnKill(i, hunter, prey, hunterPack)
            if (hunterPack != 0) {
                packs = packs.map {
                    if (it.id == hunterPack) it.copy(target = 0, huntFrom = 0, lastKillAt = tick) else it
                }
            }
        }

        /** Whether a hunter beside its prey makes the catch: cover, a deer's size and distance all weigh in. */
        private fun catchSucceeds(hunter: Creature, prey: Creature, reach: Int, hunterPack: Int): Boolean {
            val roll = lifeRoll(ground.seed, tick, hunter.id, ROLL_CATCH, 100)
            return when {
                prey.species == Species.Rabbit && prey.cell in ground.cover -> roll < when {
                    reach == 0 -> 50
                    hunter.species == Species.Wolf -> 25
                    else -> 15
                }

                prey.species == Species.Deer -> packAround(prey, hunterPack) >= 2 && roll < 60

                reach == 0 -> true

                else -> roll < if (hunter.species == Species.Wolf) 55 else 40
            }
        }

        /** Wolves of [pack] within a cell of [prey]; zero for a lone hunter. */
        private fun packAround(prey: Creature, pack: Int) = animals.count {
            it.species == Species.Wolf && (packOf[it.id] ?: checkNotNull(it.life).packId) == pack && pack != 0 &&
                chebyshev(it.cell, prey.cell) <= 1
        }

        /** A pack shares every kill among the members close enough to reach it; a lone hunter eats alone. */
        private fun feedOnKill(i: Int, hunter: Creature, prey: Creature, hunterPack: Int) {
            if (prey.species == Species.Deer || hunterPack != 0) {
                val meat = when {
                    prey.species == Species.Deer -> DEER_MEAT
                    ground.land -> LAND_PACK_RABBIT_MEAT
                    else -> PACK_RABBIT_MEAT
                }
                val feeders = animals.indices.filter {
                    animals[it].species == Species.Wolf &&
                        (packOf[animals[it].id] ?: checkNotNull(animals[it].life).packId) == hunterPack &&
                        chebyshev(animals[it].cell, prey.cell) <= 6
                }
                val share = meat / feeders.size.coerceAtLeast(1)
                for (f in feeders) animals[f] = feed(animals[f], share, tick, f == i)
            } else {
                val meat = when {
                    hunter.species == Species.Wolf -> if (ground.land) LAND_RABBIT_MEAT_WOLF else RABBIT_MEAT_WOLF
                    ground.land -> LAND_RABBIT_MEAT_FOX
                    else -> RABBIT_MEAT_FOX
                }
                animals[i] = feed(hunter, meat, tick, true)
            }
        }

        private fun standDown() {
            // Hunters whose quarry is gone stand down.
            val alive = animals.mapTo(HashSet()) { it.id }
            for (i in animals.indices) {
                val animal = animals[i]
                val prey = animal.wildlife?.prey ?: continue
                if (prey !in alive) {
                    animals[i] = animal.copy(
                        goal = null,
                        wildlife = checkNotNull(
                            animal.wildlife,
                        ).copy(prey = null, huntUntil = later(tick, SOLO_RECOVERY)),
                    )
                }
            }
            packs = packs.map { if (it.target != 0L && it.target !in alive) it.copy(target = 0, huntFrom = 0) else it }
        }

        private fun finishWarrens() {
            // Warrens finished this tick.
            warrens = life.warrens
            for (cell in diggings) {
                if (warrens.size < ground.limits.warrens &&
                    warrens.none { chebyshev(it.cell, cell) < WARREN_SPACING }
                ) {
                    warrens = (warrens + Warren(cell, tick)).sortedBy { grid.cellId(it.cell) }
                }
            }
        }

        private fun bearYoung() {
            // Births.
            val births = mutableListOf<Creature>()
            for (i in animals.indices) {
                val mother = animals[i]
                val motherLife = checkNotNull(mother.life)
                if (motherLife.pregnantUntil == 0L || motherLife.pregnantUntil > tick) continue
                val room = minOf(
                    ground.limits.of(mother.species) - (
                        animals.count { it.species == mother.species } +
                            births.count { it.species == mother.species }
                        ),
                    ground.limits.island - animals.size - births.size,
                )
                val litter = litterSize(mother, tick).let {
                    if (ground.land) fedLitter(mother, it, patches, animals) else it
                }
                val size = minOf(room, litter)
                val nest = if (mother.species == Species.Rabbit) {
                    warrens.filter {
                        chebyshev(it.cell, mother.cell) <= 4
                    }.minByOrNull { octile(it.cell, mother.cell) }?.cell
                        ?: mother.cell
                } else {
                    mother.cell
                }
                repeat(size.coerceAtLeast(0)) {
                    if (nextId == Long.MAX_VALUE) return@repeat
                    val kit = Creature(
                        nextId, mother.species, nest, food = 760, water = 800, energy = 800,
                        matureAt = later(tick, mother.species.maturityTicks()),
                        breedAfter = later(tick, mother.species.maturityTicks()),
                        heading = mother.heading, wildlife = WildlifeLife(tick, nest),
                        life = CreatureLife(sexOf(nextId), Origin.Born, packId = motherLife.packId),
                    )
                    births.add(kit)
                    events.add(kit.event(tick, WildlifeMilestone.Birth))
                    nextId++
                    born++
                }
                if (size > 0 && motherLife.litters == 0 && motherLife.origin != Origin.Born) {
                    val placedAct = chronicle.events.lastOrNull {
                        it.kind == WorldEventKind.KeeperAct &&
                            it.detail == KeeperAct.Place.code && it.subject == mother.species.canonicalId
                    }?.ref
                    chronicle = chronicle.record(
                        tick,
                        WorldEventKind.FirstLitter,
                        nest,
                        mother.id.toSubject(),
                        mother.species.canonicalId,
                        listOfNotNull(placedAct),
                    ).first
                }
                animals[i] = mother.copy(
                    breedAfter = later(tick, mother.species.afterLitter()),
                    life = motherLife.copy(pregnantUntil = 0, litters = motherLife.litters + if (size > 0) 1 else 0),
                )
            }
            animals.addAll(births)
        }

        private fun admitArrivals() {
            // The player's arrivals join last, so they first act on the next tick.
            for (arrival in arrivals) {
                if (nextId == Long.MAX_VALUE) break
                val animal = placement.creature(nextId, arrival.species, arrival.cell, tick, Origin.Placed)
                animals.add(animal)
                events.add(animal.event(tick, WildlifeMilestone.Placed))
                nextId++
                placed++
            }
            animals.sortBy { it.id }
        }

        private fun recordVanished() {
            // A species whose last member died this tick has vanished from the ground.island.
            for (species in Species.entries) {
                if (deaths.none { it.species == species } || animals.any { it.species == species }) continue
                val last = deaths.last { it.species == species }
                chronicle = chronicle.record(tick, WorldEventKind.Vanished, last.cell, 0, species.canonicalId).first
            }
        }

        private fun takeCensus() {
            census = life.census
            if (tick % CENSUS_INTERVAL == 0L) {
                census = Species.entries.mapNotNull { species ->
                    val count = animals.count { it.species == species }
                    val prior = census.firstOrNull { it.species == species } ?: Census(species, count, count)
                    if (count == 0 && prior.high == 0) return@mapNotNull null
                    val where = animals.firstOrNull { it.species == species }?.cell ?: ground.navigation.spawn
                    when {
                        count >= 2 * prior.low && count >= BOOM_FLOOR && count > prior.low -> {
                            chronicle =
                                chronicle.record(tick, WorldEventKind.Boom, where, count, species.canonicalId).first
                            Census(species, count, count)
                        }

                        count * 2 <= prior.high && prior.high >= CRASH_FLOOR -> {
                            val cause = chronicle.events.lastOrNull {
                                it.kind == WorldEventKind.Hunted &&
                                    it.detail == species.canonicalId
                            }?.ref
                            chronicle =
                                chronicle.record(
                                    tick,
                                    WorldEventKind.Crash,
                                    where,
                                    count,
                                    species.canonicalId,
                                    listOfNotNull(cause),
                                ).first
                            Census(species, count, count)
                        }

                        else -> Census(species, minOf(prior.low, count), maxOf(prior.high, count))
                    }
                }
            }
        }

        private fun finish(): LifeTurn {
            // Pack ids of wolves follow the pack table; the dead leave their packs.
            val finalPacks = packs.filter { pack ->
                animals.count { it.species == Species.Wolf && packOf[it.id] == pack.id } >=
                    1
            }
            val withPacks = animals.map { animal ->
                if (animal.species != Species.Wolf) {
                    animal
                } else {
                    val pack = packOf[animal.id] ?: checkNotNull(animal.life).packId
                    val keep = if (finalPacks.any { it.id == pack }) pack else 0
                    if (keep ==
                        checkNotNull(animal.life).packId
                    ) {
                        animal
                    } else {
                        animal.copy(life = animal.life.copy(packId = keep))
                    }
                }
            }
            life = life.copy(
                placed = life.placed + placed,
                removed = life.removed + (start.size.let { previous.creatures.size - it }),
                packs = finalPacks,
                warrens = warrens,
                census = census,
            )
            return LifeTurn(
                withPacks,
                nextId,
                checkNotNull(previous.wildlife).record(events),
                life,
                chronicle,
                born,
                died,
            )
        }
    }

    private fun feed(animal: Creature, meat: Int, tick: Long, catcher: Boolean): Creature {
        val life = checkNotNull(animal.life)
        return animal.copy(
            food = minOf(MAX_RESERVE, animal.food + meat),
            action = CreatureAction.Eating,
            goal = null,
            depletedTicks = 0,
            wildlife = checkNotNull(animal.wildlife).copy(prey = null, huntUntil = later(tick, SOLO_RECOVERY)),
            life = life.copy(kills = life.kills + if (catcher) 1 else 0, chaseFrom = 0),
        )
    }

    private fun act(animal: Creature, step: LifeStep): Creature {
        val tick = step.tick
        val life = checkNotNull(animal.life)
        val gait = animal.species.gait
        val wasSprinting = animal.action == CreatureAction.Fleeing || animal.action == CreatureAction.Chasing
        // Wolves gorge and then go long between kills; everything else eats a little all day.
        val base = if (animal.species == Species.Wolf) (if (tick % 2L == 0L) 1 else 0) else 1
        val hungerRate = base + if (wasSprinting) 1 else 0
        var self = animal.copy(
            food = (animal.food - hungerRate).coerceAtLeast(0),
            water = (animal.water - 1).coerceAtLeast(0),
            energy = (animal.energy - 1).coerceAtLeast(0),
            // Rules v16 keep the cell each animal last left (LifeGround.travel); earlier rules have no use for it.
            waypoint = if (ground.steady) animal.waypoint else null,
            life = if (life.alarmUntil <= tick && life.threat != 0L) {
                life.copy(threat = 0, heard = false, alarmUntil = 0)
            } else {
                life
            },
        )
        val result = decideAndMove(self, step)
        self = result
        val after = checkNotNull(self.life)
        val sprinting = self.action == CreatureAction.Fleeing || self.action == CreatureAction.Chasing
        val stamina = if (sprinting && after.stamina > 0) {
            (after.stamina - gait.sprintCost).coerceAtLeast(0)
        } else {
            (after.stamina + gait.recovery).coerceAtMost(MAX_STAMINA)
        }
        return self.copy(
            depletedTicks = if (self.food == 0 || self.water == 0) self.depletedTicks + 1 else 0,
            life = after.copy(stamina = stamina),
        )
    }

    private fun decideAndMove(animal: Creature, step: LifeStep): Creature {
        val tick = step.tick
        val life = checkNotNull(animal.life)
        // Fire overrides everything: run for the farthest safe bank.
        step.fire?.let { view ->
            if (view.distance(animal.cell, FIRE_ALARM) <= FIRE_ALARM) {
                val bank = step.springs.filter { view.distance(it, FIRE_ALARM) > FIRE_ALARM }
                    .minWithOrNull(compareBy<GridCell> { octile(animal.cell, it) }.thenBy(grid::cellId))
                val goal = bank ?: ground.navigation.adjacent8(animal.cell)
                    .maxWithOrNull(
                        compareBy<GridCell> {
                            view.distance(it, FIRE_ALARM + 2)
                        }.thenBy { -grid.cellId(it) },
                    )
                    ?: animal.cell
                return ground.travel(
                    animal,
                    Goal(Need.Flee, goal),
                    CreatureAction.Fleeing,
                    ground.sprint(animal),
                    moving = false,
                )
            }
        }

        if (!animal.species.predator || animal.species == Species.Fox) {
            val threatened = prey.perceiveThreat(animal, step)
            // Hunger and thirst eventually outweigh fear: a desperate animal leaves ground.cover unless it is being run down.
            // Rules v16: having braved the danger to drink or eat, it takes its fill instead of one gulp at a time.
            val braving = ground.steady && (
                (animal.goal?.need == Need.Water && animal.water < BRAVE_WATER) ||
                    (animal.goal?.need == Need.Food && animal.food < BRAVE_FOOD)
                )
            val desperate = animal.water < 150 || animal.food < 150 || braving
            val pressed = threatened?.life?.threat?.let(step.byId::get)?.let {
                it.action == CreatureAction.Chasing && chebyshev(it.cell, animal.cell) <= 4
            } == true
            if (threatened != null && (!desperate || pressed)) return prey.flee(threatened, step)
        }

        if (life.busyUntil > tick) {
            val action = when (animal.goal?.need) {
                Need.Den -> if (animal.species == Species.Wolf) CreatureAction.Howling else CreatureAction.Digging
                Need.Mate -> CreatureAction.Courting
                else -> animal.action
            }
            return animal.copy(action = action, life = life.copy(stride = 0))
        }

        if (animal.species.predator) predators.hunt(animal, step)?.let { return it }

        return everyday.needs(animal, step)
    }

    // ----- prey -----

    // ----- predators -----

    // ----- everyday needs -----

    // ----- movement -----

    // ----- perception -----

    // ----- validation -----

    fun validate(state: EcologyState) {
        val life = checkNotNull(state.life)
        require(state.settlements == null && state.habitat == null && state.fire != null && state.chronicle != null)
        require(state.creatures.size <= ground.limits.island)
        require(life.placed >= 0 && life.removed >= 0 && life.planted >= 0 && life.cleared in 0..life.planted)
        validatePacksAndWarrens(life, state.tick)
        require(life.census.size <= Species.entries.size && life.census.all { it.low in 0..it.high })
        val byId = state.creatures.associateBy { it.id }
        val packIds = life.packs.mapTo(HashSet()) { it.id }
        require(life.packs.all { pack -> pack.target == 0L || byId[pack.target]?.species in Species.Wolf.prey() })
        require(state.creatures.all { consistent(it, state.tick, byId, packIds) })
        require(
            Species.entries.all { species ->
                state.creatures.count { it.species == species } <=
                    ground.limits.of(species)
            },
        )
    }

    private fun validatePacksAndWarrens(life: LifeState, tick: Long) {
        require(life.packs.size <= ground.limits.packs && life.packs.zipWithNext().all { (a, b) -> a.id < b.id })
        require(life.packs.all { it.id in 1..<life.nextPackId && it.formedAt in 0..tick && it.den in ground.reachable })
        require(
            life.warrens.size <= ground.limits.warrens &&
                life.warrens.zipWithNext().all { (a, b) -> grid.cellId(a.cell) < grid.cellId(b.cell) },
        )
        require(life.warrens.all { it.cell in ground.reachable && it.dugAt in 0..tick })
    }

    /** Whether a saved animal's rules v12 state is one the rules could have produced by [tick]. */
    private fun consistent(animal: Creature, tick: Long, byId: Map<Long, Creature>, packIds: Set<Int>): Boolean {
        val creature = animal.life ?: return false
        val wild = animal.wildlife ?: return false
        val matured = when (creature.origin) {
            Origin.Born -> wild.bornAt > 0 && animal.matureAt == later(wild.bornAt, animal.species.maturityTicks())
            Origin.Placed -> wild.bornAt > 0 && animal.matureAt == wild.bornAt
            Origin.Seeded -> wild.bornAt == 0L && animal.matureAt == 0L
        }
        val settled =
            matured && wild.bornAt <= tick && creature.sex == sexOf(animal.id) && wild.home in ground.reachable
        val fit = creature.stamina in 0..MAX_STAMINA && creature.stride in 0..DIAGONAL_STRIDE &&
            creature.kills >= 0 && creature.litters >= 0
        val pack = creature.packId == 0 || (animal.species == Species.Wolf && creature.packId in packIds)
        val prey = wild.prey == null || (animal.species.predator && byId[wild.prey]?.species in animal.species.prey())
        val pregnancy = creature.pregnantUntil == 0L || (creature.sex == Sex.Female && creature.pregnantUntil > tick)
        return settled && fit && pack && prey && pregnancy
    }

    private fun Creature.event(tick: Long, kind: WildlifeMilestone) = WildlifeEvent(tick, id, species, kind, cell)

    /**
     * Rules v14: a mother raises only as many young as her ground can feed, and one fewer when she is herself hungry.
     * A grazer counts the forage within [FOOD_REACH] shared among her kind there. A fox counts the rabbits within
     * [PREY_REACH] shared among foxes, so berries may keep a fox alive but only prey lets foxes multiply. A she-wolf
     * counts the prey within [WOLF_LITTER_REACH] for each wolf there, so a pack does not breed past what it can catch.
     */
    private fun fedLitter(mother: Creature, litter: Int, patches: List<ForagePatch>, animals: List<Creature>): Int {
        fun near(species: Species, reach: Int) = animals.count {
            it.species == species &&
                chebyshev(it.cell, mother.cell) <= reach
        }
        val fed = when (mother.species) {
            Species.Wolf -> {
                val prey =
                    near(Species.Rabbit, WOLF_LITTER_REACH) + near(Species.Deer, WOLF_LITTER_REACH) * DEER_AS_RABBITS
                val share = prey * 10 / near(Species.Wolf, WOLF_LITTER_REACH).coerceAtLeast(1)
                when {
                    share >= 60 -> litter
                    share >= 30 -> 1
                    else -> 0
                }
            }

            Species.Fox -> {
                val share = near(Species.Rabbit, PREY_REACH) * 10 / near(Species.Fox, PREY_REACH).coerceAtLeast(1)
                when {
                    share >= 40 -> litter
                    share >= 20 -> litter - 1
                    share >= 10 -> 1
                    else -> 0
                }
            }

            else -> {
                val food = patches.sumOf {
                    if (chebyshev(it.cell, mother.cell) <= FOOD_REACH) {
                        it.availableBrowse(true)
                    } else {
                        0
                    }
                }
                val perHead = food / near(mother.species, FOOD_REACH).coerceAtLeast(1)
                when {
                    perHead >= 90 -> litter
                    perHead >= 45 -> (litter - 1).coerceAtLeast(1)
                    perHead >= 20 -> if (mother.species == Species.Deer) 0 else 1
                    else -> 0
                }
            }
        }
        return (if (mother.food < 520) fed - 1 else fed).coerceIn(0, litter)
    }

    private fun litterSize(mother: Creature, tick: Long) = when (mother.species) {
        Species.Rabbit -> 2 + lifeRoll(ground.seed, tick, mother.id, ROLL_LITTER, 3)
        Species.Deer -> 1
        Species.Fox -> 1 + lifeRoll(ground.seed, tick, mother.id, ROLL_LITTER, 3)
        Species.Wolf -> 2 + lifeRoll(ground.seed, tick, mother.id, ROLL_LITTER, 2)
    }
}

internal fun Species.gestation(): Long = when (this) {
    Species.Rabbit -> 300L
    Species.Deer -> 900L
    Species.Fox -> 600L
    Species.Wolf -> 720L
}

internal fun Species.afterLitter(): Long = when (this) {
    Species.Rabbit -> 300L
    Species.Deer -> 1200L
    Species.Fox -> 900L
    Species.Wolf -> 2400L
}

internal fun mateReach(species: Species) = when (species) {
    Species.Rabbit -> 14
    Species.Deer -> 16
    Species.Fox -> 24
    Species.Wolf -> 20
}

internal fun headingOf(from: GridCell, to: GridCell): CreatureHeading {
    val dx = (to.x - from.x).coerceIn(-1, 1)
    val dz = (to.z - from.z).coerceIn(-1, 1)
    return when {
        dx > 0 && dz > 0 -> CreatureHeading.PositiveXPositiveZ
        dx < 0 && dz > 0 -> CreatureHeading.NegativeXPositiveZ
        dx > 0 && dz < 0 -> CreatureHeading.PositiveXNegativeZ
        dx < 0 && dz < 0 -> CreatureHeading.NegativeXNegativeZ
        dx > 0 -> CreatureHeading.PositiveX
        dx < 0 -> CreatureHeading.NegativeX
        dz > 0 -> CreatureHeading.PositiveZ
        else -> CreatureHeading.NegativeZ
    }
}

internal fun CreatureHeading.delta(): Pair<Int, Int> = when (this) {
    CreatureHeading.PositiveX -> 1 to 0
    CreatureHeading.NegativeX -> -1 to 0
    CreatureHeading.PositiveZ -> 0 to 1
    CreatureHeading.NegativeZ -> 0 to -1
    CreatureHeading.PositiveXPositiveZ -> 1 to 1
    CreatureHeading.NegativeXPositiveZ -> -1 to 1
    CreatureHeading.PositiveXNegativeZ -> 1 to -1
    CreatureHeading.NegativeXNegativeZ -> -1 to -1
}

internal fun Long.toSubject() = (this and Int.MAX_VALUE.toLong()).toInt()

/** Whether this [species] already starved within the last census interval before [tick]. */
private fun WorldChronicle.starvedRecently(species: Species, tick: Long) = events.any {
    it.kind == WorldEventKind.Starved && it.detail == species.canonicalId && tick - it.tick < CENSUS_INTERVAL
}
