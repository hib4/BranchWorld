package id.branchworld.game.domain.tales

import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.environment.DAY_LENGTH

/**
 * "Watch until something happens": the world runs at its fastest until it tells a new tale or something turns, then
 * hands the moment back to the player. Begun from what was already known ([lastEventId], [knownTales]) at [fromTick],
 * so only what happens afterwards stops it. Presentation only: it reads the world and never changes it.
 */
internal data class SkipAhead(val fromTick: Long, val lastEventId: Int, val knownTales: Set<String>) {
    /** Why skipping stopped. */
    sealed interface Stop {
        data class Told(val tale: Tale) : Stop

        data class Turned(val event: WorldEvent) : Stop

        /** Nothing happened for [QUIET_TICKS]. */
        data object Quiet : Stop
    }

    /** Whether to stop at [tick], given the world's events and its tales (most telling first). */
    fun check(tick: Long, events: List<WorldEvent>, tales: List<Tale>): Stop? {
        tales.firstOrNull { it.key !in knownTales && it.kind.weight >= WORTH_STOPPING }?.let { return Stop.Told(it) }
        events.firstOrNull { it.id > lastEventId && it.kind in TURNS }?.let { return Stop.Turned(it) }
        return if (tick - fromTick >= QUIET_TICKS) Stop.Quiet else null
    }

    companion object {
        /** The least [TaleKind.weight] worth stopping for: a hunter's tally or an old age alone does not. */
        const val WORTH_STOPPING = 60

        /** Two days: about fifteen seconds at the fastest speed. */
        const val QUIET_TICKS = 2 * DAY_LENGTH

        /** The turns that reshape a world, worth stopping for even at the fastest speed. */
        val TURNS = setOf(
            WorldEventKind.PackFormed,
            WorldEventKind.FirstLitter,
            WorldEventKind.Vanished,
            WorldEventKind.Boom,
            WorldEventKind.Crash,
            WorldEventKind.FireStarted,
        )

        fun from(tick: Long, events: List<WorldEvent>, tales: List<Tale>) = SkipAhead(
            fromTick = tick,
            lastEventId = events.maxOfOrNull { it.id } ?: 0,
            knownTales = tales.mapTo(HashSet()) { it.key },
        )
    }
}
