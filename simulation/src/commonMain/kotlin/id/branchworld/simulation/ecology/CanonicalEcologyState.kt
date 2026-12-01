package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.CanonicalWriter
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LIVING_LAND_RULES_VERSION
import id.branchworld.simulation.core.canonicalHash
import id.branchworld.simulation.ecology.chronicle.EventRef
import id.branchworld.simulation.ecology.chronicle.WorldChronicle
import id.branchworld.simulation.ecology.environment.ShapingState
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.fire.FireState
import id.branchworld.simulation.ecology.life.CreatureLife
import id.branchworld.simulation.ecology.life.LifeState
import id.branchworld.simulation.ecology.life.prey
import id.branchworld.simulation.ecology.range.HabitatState
import id.branchworld.simulation.ecology.settlement.Settlement
import id.branchworld.simulation.ecology.settlement.SettlementWorld
import id.branchworld.simulation.ecology.settlement.VillageState
import id.branchworld.simulation.ecology.wildlife.WildlifeHistory
import id.branchworld.simulation.legacy.canonicalHash

/** All IDs, arrays, and optional keys have explicit little-endian encodings. */
internal fun EcologyState.canonicalBytes(): ByteArray = CanonicalWriter().run {
    writeInt(rulesVersion)
    writeLong(terrain.key.seed)
    writeInt(terrain.key.worldgenVersion)
    writeULong(terrain.digest)
    writeLong(tick)
    writeULong(randomState)
    writeLong(nextEntityId)
    writeLong(ledger.consumed)
    writeLong(ledger.regrown)
    writeLong(ledger.births)
    writeLong(ledger.deaths)
    writeInt(springs.size)
    for (spring in springs) writeCell(spring)
    writeInt(patches.size)
    for (patch in patches) writePatch(patch, wearsGround = rulesVersion >= LIVING_LAND_RULES_VERSION)
    writeInt(creatures.size)
    for (animal in creatures) writeCreature(animal)
    environment?.let {
        writeInt(if (it.weather == Weather.Dry) 0 else 1)
        writeLong(it.nextChange)
        writeULong(it.randomState)
        it.recharge?.let(::writeInt)
        writeLong(ledger.introduced)
        for (patch in patches) writeInt(if (patch.planted) 1 else 0)
    }
    settlements?.let { writeSettlements(it, hasHabitat = habitat != null, hasFire = fire != null) }
    wildlife?.let(::writeWildlifeHistory)
    shaping?.let(::writeShaping)
    habitat?.let(::writeHabitat)
    fire?.let {
        writeFire(it)
        writeChronicle(checkNotNull(chronicle))
    }
    life?.let(::writeLife)
    bytes()
}

private fun CanonicalWriter.writePatch(patch: ForagePatch, wearsGround: Boolean) {
    writeInt(patch.id)
    writeCell(patch.cell)
    writeInt(patch.kind.canonicalId)
    writeInt(patch.capacity)
    writeInt(patch.regrowth)
    writeInt(patch.biomass)
    if (wearsGround) writeLong(patch.wornUntil)
}

private fun CanonicalWriter.writeCreature(animal: Creature) {
    writeLong(animal.id)
    writeInt(animal.species.canonicalId)
    writeCell(animal.cell)
    writeInt(animal.food)
    writeInt(animal.water)
    writeInt(animal.energy)
    writeLong(animal.matureAt)
    writeLong(animal.breedAfter)
    writeInt(animal.depletedTicks)
    writeInt(animal.heading.canonicalId)
    writeInt(animal.action.canonicalId)
    val goal = animal.goal
    writeInt(goal?.need?.canonicalId ?: 0)
    if (goal != null) writeCell(goal.cell)
    writeOptionalCell(animal.waypoint)
    animal.wildlife?.let {
        writeLong(it.bornAt)
        writeCell(it.home)
        writeLong(it.prey ?: 0L)
        writeLong(it.huntUntil)
    }
    animal.life?.let(::writeCreatureLife)
}

private fun CanonicalWriter.writeSettlements(world: SettlementWorld, hasHabitat: Boolean, hasFire: Boolean) {
    writeLong(world.gatheredFood)
    writeLong(world.gatheredWood)
    writeInt(world.sites.size)
    for (site in world.sites) writeSite(site)
    writeInt(world.events.size)
    for (event in world.events) {
        writeLong(event.tick)
        writeInt(event.siteId)
        writeInt(event.kind.code)
        writeInt(event.amount)
    }
    world.village?.let { writeVillage(it, hasHabitat, hasFire) }
}

private fun CanonicalWriter.writeSite(site: Settlement) {
    writeInt(site.id)
    writeLong(site.foundedAt)
    writeCell(site.center)
    writeCell(site.field)
    writeInt(site.lots.size)
    for (lot in site.lots) writeCell(lot)
    writeInt(site.residents)
    writeInt(site.homes)
    writeInt(site.food)
    writeInt(site.wood)
    writeInt(site.stone)
    writeInt(site.stoneRemaining)
    writeInt(site.shortage)
    writeInt(site.surplus)
    writeInt(site.labor.farm)
    writeInt(site.labor.wood)
    writeInt(site.labor.stone)
    writeInt(site.foodBalance)
    site.welfare?.let {
        writeCell(it.bank)
        writeInt(it.water)
        writeInt(it.unmet)
        writeInt(it.cropYield)
        writeLong(it.firstShortage ?: 0L)
        writeLong(it.firstRecovery ?: 0L)
    }
}

private fun CanonicalWriter.writeWildlifeHistory(history: WildlifeHistory) {
    writeLong(history.catches)
    writeInt(history.events.size)
    for (event in history.events) {
        writeLong(event.tick)
        writeLong(event.id)
        writeInt(event.species.canonicalId)
        writeInt(event.kind.canonicalId)
        writeCell(event.cell)
    }
}

private fun CanonicalWriter.writeShaping(shaping: ShapingState) {
    writeInt(if (shaping.spent) 1 else 0)
    writeLong(shaping.refilledSpell)
    writeLong(shaping.warningAt ?: 0L)
    writeLong(shaping.shower?.startedAt ?: 0L)
    shaping.shower?.let { shower -> writeInt(shower.region) }
    writeInt(shaping.pools.size)
    for (pool in shaping.pools) {
        writeInt(pool.region)
        writeInt(pool.retained)
    }
}

/** Rules v12 per-creature section. Absent in earlier rules, so their canonical bytes are unchanged. */
private fun CanonicalWriter.writeCreatureLife(life: CreatureLife) = with(life) {
    writeInt(sex.code)
    writeInt(origin.code)
    writeInt(stamina)
    writeInt(stride)
    writeLong(threat)
    writeLong(alarmUntil)
    writeInt(if (heard) 1 else 0)
    writeInt(packId)
    writeLong(busyUntil)
    writeLong(pregnantUntil)
    writeLong(chaseFrom)
    writeInt(kills)
    writeInt(litters)
}

/** Rules v12 living-world section, appended after the rules-v11 layout. */
private fun CanonicalWriter.writeLife(life: LifeState) = with(life) {
    writeInt(start.code)
    writeLong(placed)
    writeLong(removed)
    writeInt(planted)
    writeInt(cleared)
    writeInt(nextPackId)
    writeInt(packs.size)
    for (pack in packs) {
        writeInt(pack.id)
        writeLong(pack.formedAt)
        writeCell(pack.den)
        writeLong(pack.target)
        writeLong(pack.huntFrom)
        writeLong(pack.lastKillAt)
    }
    writeInt(warrens.size)
    for (warren in warrens) {
        writeCell(warren.cell)
        writeLong(warren.dugAt)
    }
    writeInt(census.size)
    for (entry in census) {
        writeInt(entry.species.canonicalId)
        writeInt(entry.low)
        writeInt(entry.high)
    }
    writeInt(firsts)
}

/** Rules v11 appends fire and Chronicle to the rules-v10 layout. */
private fun CanonicalWriter.writeFire(fire: FireState) = with(fire) {
    writeULong(randomState)
    writeInt(wind)
    writeLong(dryFrom)
    writeLong(testedSpell)
    writeInt(burning.size)
    for (tile in burning) {
        writeInt(tile.tile)
        writeInt(tile.fuel)
        writeInt(tile.fire)
    }
    writeInt(scars.size)
    for (scar in scars) {
        writeInt(scar.tile)
        writeLong(scar.at)
        writeInt(scar.kind.code)
        writeInt(scar.cause)
    }
    writeInt(stands.size)
    for (stand in stands) {
        writeInt(stand.prop)
        writeLong(stand.at)
        writeInt(stand.kind.code)
    }
    writeInt(strikes.size)
    for (strike in strikes) {
        writeInt(strike.tile)
        writeLong(strike.at)
        writeInt(strike.cause)
    }
    writeInt(active.size)
    for (fire in active) {
        writeInt(fire.number)
        writeInt(fire.started)
        writeLong(fire.startedAt)
        writeInt(fire.tile)
        writeInt(fire.tiles)
        writeInt(if (fire.fled) 1 else 0)
        writeInt(fire.heldBy ?: -1)
        writeInt(fire.heldAt ?: -1)
    }
    writeInt(recoveries.size)
    for (recovery in recoveries) {
        writeInt(recovery.number)
        writeInt(recovery.out)
        writeLong(recovery.outAt)
        writeInt(recovery.tile)
        writeInt(recovery.reached)
    }
    writeInt(fires)
    writeInt(tilesBurned)
    writeInt(homesBurned)
    writeLong(lastFireOut ?: -1L)
    writeInt(if (felled) 1 else 0)
}

private fun CanonicalWriter.writeChronicle(chronicle: WorldChronicle) {
    writeInt(chronicle.nextId)
    writeInt(chronicle.events.size)
    for (event in chronicle.events) {
        writeEventRef(event.ref)
        writeCell(event.cell)
        writeInt(event.subject)
        writeInt(event.detail)
        writeInt(event.causes.size)
        event.causes.forEach(::writeEventRef)
    }
}

private fun CanonicalWriter.writeEventRef(ref: EventRef) {
    writeInt(ref.id)
    writeLong(ref.tick)
    writeInt(ref.kind.code)
}

/** Rules v10 habitat section. Absent in earlier rules, so their canonical bytes are unchanged. */
private fun CanonicalWriter.writeHabitat(habitat: HabitatState) {
    writeInt(habitat.chapter)
    writeInt(habitat.refuges.size)
    for (refuge in habitat.refuges) {
        writeInt(refuge.region)
        writeLong(refuge.declaredAt)
    }
    with(habitat.herd) {
        writeInt(bound)
        writeLong(departedAt)
        writeLong(arrivedAt ?: -1L)
        writeInt(if (pushedThrough) 1 else 0)
        writeInt(crossings)
        writeInt(forced)
        writeInt(calves)
    }
    writeInt(habitat.log.size)
    for (event in habitat.log) {
        writeLong(event.tick)
        writeInt(event.kind.code)
        writeInt(event.detail)
        writeCell(event.cell)
    }
}

fun EcologyState.canonicalHash(): String = canonicalBytes().canonicalHash()

private fun CanonicalWriter.writeOptionalCell(cell: GridCell?) {
    writeInt(if (cell == null) 0 else 1)
    if (cell != null) writeCell(cell)
}

/** Rules v9 village section. Absent in earlier rules, so their canonical bytes are unchanged. */
private fun CanonicalWriter.writeVillage(village: VillageState, ranges: Boolean, fire: Boolean) {
    if (ranges) writeInt(village.crowding)
    writeInt(village.nextId)
    writeInt(village.thirstTurns)
    writeInt(village.grazing)
    writeLong(village.lastGrazed ?: -1L)
    writeLong(village.lastFlood ?: -1L)
    writeInt(village.cleared.size)
    village.cleared.forEach(::writeInt)
    writeInt(village.households.size)
    for (household in village.households) {
        writeInt(household.id)
        writeInt(household.name)
        writeInt(household.siteId)
        writeInt(household.home)
        writeInt(household.members)
        writeInt(household.trade.code)
        writeLong(household.joinedAt)
        writeInt(household.hardship)
        writeInt(household.task.code)
        writeLong(household.leftAt ?: -1L)
        writeInt(household.leftBecause?.code ?: 0)
    }
    writeInt(village.structures.size)
    for (structure in village.structures) {
        writeInt(structure.id)
        writeInt(structure.siteId)
        writeInt(structure.kind.code)
        writeCell(structure.cell)
        writeLong(structure.startedAt)
        writeInt(structure.required)
        writeInt(structure.progress)
        writeInt(structure.level)
        writeLong(structure.completedAt ?: -1L)
        if (fire) writeLong(structure.burnedAt ?: -1L)
    }
    writeInt(village.petitions.size)
    for (petition in village.petitions) {
        writeInt(petition.id)
        writeInt(petition.kind.code)
        writeInt(petition.siteId)
        writeLong(petition.raisedAt)
        writeLong(petition.deadline)
        writeInt(petition.options.size)
        for (option in petition.options) writeInt(option.code)
        writeInt(petition.choice?.code ?: 0)
        writeLong(petition.decidedAt ?: -1L)
        writeInt(if (petition.byKeeper) 1 else 0)
    }
    writeInt(village.chronicle.size)
    for (event in village.chronicle) {
        writeLong(event.tick)
        writeInt(event.kind.code)
        writeInt(event.siteId)
        writeInt(event.subject)
        writeInt(event.detail)
    }
}
