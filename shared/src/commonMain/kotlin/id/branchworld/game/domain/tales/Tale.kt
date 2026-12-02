package id.branchworld.game.domain.tales

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.EventRef

/**
 * The kinds of short story a world tells, each found across several events or a whole life rather than one moment.
 * [weight] ranks the rarer and more telling kinds first.
 */
internal enum class TaleKind(val weight: Int) {
    /** The same animal got away from the same hunter more than once. */
    RepeatEscape(70),

    /** An animal that escaped a hunt went on to raise young. */
    SurvivorParent(80),

    /** A hunter reached three, five or ten catches. */
    SeasonedHunter(50),

    /** Only one animal of a kind is left after the others were lost. */
    LastOfKind(95),

    /** A pack that formed has broken apart. */
    PackBroken(85),

    /** A pack grew as large as packs grow. */
    PackGrown(60),

    /** A kind that crashed came back. */
    Comeback(75),

    /** One of the animals the player set down has raised young of its own. */
    FoundersLegacy(65),

    /** An animal lived out its whole life. */
    LongLife(40),
}

/**
 * A story the world told: who it is about ([subjects], named in order), the numbers it quotes, and where and when to go
 * to see it. Derived from the chronicle and the living animals, never stored in the world. [key] is stable, so the
 * same story is told only once.
 */
internal data class Tale(
    val key: String,
    val kind: TaleKind,
    val tick: Long,
    val cell: GridCell,
    val subjects: List<Long> = emptyList(),
    val numbers: List<Int> = emptyList(),
    val species: Species? = null,
    val causes: List<EventRef> = emptyList(),
)
