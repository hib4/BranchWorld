package id.branchworld.simulation.ecology.wildlife

import id.branchworld.simulation.core.FireRulesVersion
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LifeRulesVersion
import id.branchworld.simulation.core.WildlifeRulesVersion
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.MaturityTicks
import id.branchworld.simulation.ecology.MaxPerSpecies
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.DayLength
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.ecology.life.lifeLimit
import id.branchworld.simulation.ecology.life.prey
import id.branchworld.simulation.ecology.settlement.record
import id.branchworld.simulation.terrain.TerrainGrid
import kotlinx.serialization.Serializable

private const val RecentWildlifeEvents = 32

@Serializable
data class WildlifeLife(
    val bornAt: Long,
    val home: GridCell,
    val prey: Long? = null,
    val huntUntil: Long = 0,
)

@Serializable
enum class WildlifeMilestone(internal val canonicalId: Int) {
    Birth(1), NewRange(2), Caught(3), Scarcity(4), OldAge(5),
    /** Rules v12: set down or lifted out by the player. */
    Placed(6), Removed(7),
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
data class WildlifeHistory(
    val catches: Long = 0,
    val events: List<WildlifeEvent> = emptyList(),
) {
    fun record(newEvents: List<WildlifeEvent>): WildlifeHistory {
        if (newEvents.isEmpty()) return this
        return copy(
            catches = catches + newEvents.count { it.kind == WildlifeMilestone.Caught },
            events = (events + newEvents.sortedBy { it.id }).takeLast(RecentWildlifeEvents),
        )
    }

    fun validate(state: EcologyState, island: IslandEcology) {
        val livingWorld = state.life != null
        require(catches in 0..state.ledger.deaths)
        require(events.size <= RecentWildlifeEvents)
        require(events.zipWithNext().all { (first, next) ->
            first.tick < next.tick || (first.tick == next.tick && first.id < next.id)
        })
        require(events.all {
            it.tick in 1..state.tick && it.id in 1 until state.nextEntityId && island.navigation.contains(it.cell) &&
                (livingWorld || it.kind != WildlifeMilestone.Birth || it.id >= WildlifeFounderCount + 1L) &&
                (it.kind != WildlifeMilestone.Caught || it.species == Species.Rabbit || livingWorld && it.species == Species.Deer) &&
                (livingWorld || it.kind.canonicalId <= WildlifeMilestone.OldAge.canonicalId)
        })
        require(events.count { it.kind == WildlifeMilestone.Caught }.toLong() <= catches)
        val living = state.creatures.associateBy { it.id }
        require(events.all { event ->
            val animal = living[event.id]
            animal == null || (animal.species == event.species &&
                event.kind in listOf(WildlifeMilestone.Birth, WildlifeMilestone.NewRange, WildlifeMilestone.Placed))
        })
    }
}

internal const val WildlifeFounderCount = 9

internal fun Species.populationLimit(rulesVersion: Int = WildlifeRulesVersion, grid: TerrainGrid = TerrainGrid.Classic) =
    if (rulesVersion >= LifeRulesVersion) {
    LifeLimits.of(grid, rulesVersion).of(this)
} else if (this == Species.Wolf) 0 else if (rulesVersion >= FireRulesVersion) {
    // Rules v11: renewed ground after fire can carry larger herds, warrens and packs.
    when (this) {
        Species.Rabbit -> 12
        Species.Deer -> 10
        Species.Fox -> 5
        Species.Wolf -> 0
    }
} else if (this == Species.Fox) 4 else MaxPerSpecies

internal fun Species.maturityTicks() = when (this) {
    Species.Rabbit -> MaturityTicks
    Species.Deer -> 360L
    Species.Fox -> 420L
    Species.Wolf -> 720L
}

internal fun Creature.lifespan(): Long = when (species) {
    Species.Rabbit -> 9 * DayLength
    Species.Deer -> 15 * DayLength
    Species.Fox -> 13 * DayLength
    Species.Wolf -> 16 * DayLength
} + (id % 7) * 520
