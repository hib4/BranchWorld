package id.branchworld.game.domain.journal

import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import kotlinx.serialization.Serializable

/**
 * One thing the player has seen a world do for the first time, kept across every world they make: which discovery,
 * and where and when it happened (world slot, history and tick) so they can go back to it.
 */
@Serializable
internal data class JournalEntry(val discovery: String, val slot: String, val branchId: Int, val tick: Long)

/** The kinds of discovery a journal holds. Each is written once per player, the first time a world produces it. */
internal enum class Discovery(val id: String) {
    RabbitCaught("caught-rabbit"),
    DeerCaught("caught-deer"),
    PackFormed("pack"),
    PackOfSix("pack-of-six"),
    RabbitLitter("litter-rabbit"),
    DeerLitter("litter-deer"),
    FoxLitter("litter-fox"),
    WolfLitter("litter-wolf"),
    Escape("escape"),
    Boom("boom"),
    Crash("crash"),
    Vanished("vanished"),
    Fire("fire"),
    Regrowth("regrowth"),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id }
    }
}

/**
 * Reads discoveries from what a world really did: its chronicle and its packs. Nothing is written for a moment that did
 * not happen in the history being played, and nothing is asked of the player.
 */
internal object FieldJournal {
    /** Journals keep at most this many entries, the first found. */
    const val MAX_ENTRIES = 200

    fun discoveries(events: List<WorldEvent>, largestPack: Int, tick: Long): List<Pair<Discovery, Long>> = buildList {
        for (event in events) {
            val found = when (event.kind) {
                WorldEventKind.Hunted -> when (speciesOf(event.detail)) {
                    Species.Rabbit -> Discovery.RabbitCaught
                    Species.Deer -> Discovery.DeerCaught
                    else -> null
                }

                WorldEventKind.PackFormed -> Discovery.PackFormed

                WorldEventKind.FirstLitter -> when (speciesOf(event.detail)) {
                    Species.Rabbit -> Discovery.RabbitLitter
                    Species.Deer -> Discovery.DeerLitter
                    Species.Fox -> Discovery.FoxLitter
                    Species.Wolf -> Discovery.WolfLitter
                    null -> null
                }

                WorldEventKind.Escaped -> Discovery.Escape

                WorldEventKind.Boom -> Discovery.Boom

                WorldEventKind.Crash -> Discovery.Crash

                WorldEventKind.Vanished -> Discovery.Vanished

                WorldEventKind.FireStarted -> Discovery.Fire

                WorldEventKind.MeadowReturned, WorldEventKind.YoungWood -> Discovery.Regrowth

                else -> null
            }
            if (found != null) add(found to event.tick)
        }
        if (largestPack >= 6) add(Discovery.PackOfSix to tick)
    }

    /** [journal] with the discoveries it does not hold yet, each at its first moment. */
    fun record(
        journal: List<JournalEntry>,
        found: List<Pair<Discovery, Long>>,
        slot: String,
        branchId: Int,
    ): List<JournalEntry> {
        val known = journal.mapTo(HashSet()) { it.discovery }
        val added = found.filter { (discovery, _) -> known.add(discovery.id) }
            .map { (discovery, tick) -> JournalEntry(discovery.id, slot, branchId, tick) }
        return if (added.isEmpty()) journal else (journal + added).take(MAX_ENTRIES)
    }

    private fun speciesOf(code: Int) = Species.entries.firstOrNull { it.canonicalId == code }
}
