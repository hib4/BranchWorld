package id.branchworld.simulation.ecology.wildlife

import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LIFE_RULES_VERSION
import id.branchworld.simulation.core.WILDLIFE_RULES_VERSION
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.MATURITY_TICKS
import id.branchworld.simulation.ecology.MAX_PER_SPECIES
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.ecology.life.lifeLimit
import id.branchworld.simulation.ecology.life.prey
import id.branchworld.simulation.ecology.settlement.record
import id.branchworld.simulation.terrain.TerrainGrid
import kotlinx.serialization.Serializable

private const val RECENT_WILDLIFE_EVENTS = 32

@Serializable
data class WildlifeLife(val bornAt: Long, val home: GridCell, val prey: Long? = null, val huntUntil: Long = 0)

@Serializable
enum class WildlifeMilestone(internal val canonicalId: Int) {
    Birth(1),
    NewRange(2),
    Caught(3),
    Scarcity(4),
    OldAge(5),

    /** Rules v12: set down or lifted out by the player. */
    Placed(6),
    Removed(7),
}

@Serializable
data class WildlifeEvent(
    val tick: Long,
    val id: Long,
    val species: Species,
    val kind: WildlifeMilestone,
    val cell: GridCell,
)

@Serializable
data class WildlifeHistory(val catches: Long = 0, val events: List<WildlifeEvent> = emptyList()) {
    fun record(newEvents: List<WildlifeEvent>): WildlifeHistory {
        if (newEvents.isEmpty()) return this
        return copy(
            catches = catches + newEvents.count { it.kind == WildlifeMilestone.Caught },
            events = (events + newEvents.sortedBy { it.id }).takeLast(RECENT_WILDLIFE_EVENTS),
        )
    }

    fun validate(state: EcologyState, island: IslandEcology) {
        val livingWorld = state.life != null
        require(catches in 0..state.ledger.deaths)
        require(events.size <= RECENT_WILDLIFE_EVENTS)
        require(
            events.zipWithNext().all { (first, next) ->
                first.tick < next.tick || (first.tick == next.tick && first.id < next.id)
            },
        )
        require(
            events.all {
                it.tick in 1..state.tick && it.id in 1..<state.nextEntityId && island.navigation.contains(it.cell) &&
                    (livingWorld || it.kind != WildlifeMilestone.Birth || it.id >= WILDLIFE_FOUNDER_COUNT + 1L) &&
                    (
                        it.kind != WildlifeMilestone.Caught || it.species == Species.Rabbit ||
                            (livingWorld && it.species == Species.Deer)
                        ) &&
                    (livingWorld || it.kind.canonicalId <= WildlifeMilestone.OldAge.canonicalId)
            },
        )
        require(events.count { it.kind == WildlifeMilestone.Caught }.toLong() <= catches)
        val living = state.creatures.associateBy { it.id }
        require(
            events.all { event ->
                val animal = living[event.id]
                animal == null || (
                    animal.species == event.species &&
                        event.kind in
                        listOf(WildlifeMilestone.Birth, WildlifeMilestone.NewRange, WildlifeMilestone.Placed)
                    )
            },
        )
    }
}

internal const val WILDLIFE_FOUNDER_COUNT = 9

internal fun Species.populationLimit(
    rulesVersion: Int = WILDLIFE_RULES_VERSION,
    grid: TerrainGrid = TerrainGrid.CLASSIC,
) = if (rulesVersion >= LIFE_RULES_VERSION) {
    LifeLimits.of(grid, rulesVersion).of(this)
} else if (this == Species.Wolf) {
    0
} else if (rulesVersion >= FIRE_RULES_VERSION) {
    // Rules v11: renewed ground after fire can carry larger herds, warrens and packs.
    when (this) {
        Species.Rabbit -> 12
        Species.Deer -> 10
        Species.Fox -> 5
        Species.Wolf -> 0
    }
} else if (this == Species.Fox) {
    4
} else {
    MAX_PER_SPECIES
}

internal fun Species.maturityTicks() = when (this) {
    Species.Rabbit -> MATURITY_TICKS
    Species.Deer -> 360L
    Species.Fox -> 420L
    Species.Wolf -> 720L
}

internal fun Creature.lifespan(): Long = when (species) {
    Species.Rabbit -> 9 * DAY_LENGTH
    Species.Deer -> 15 * DAY_LENGTH
    Species.Fox -> 13 * DAY_LENGTH
    Species.Wolf -> 16 * DAY_LENGTH
} + (id % 7) * 520
