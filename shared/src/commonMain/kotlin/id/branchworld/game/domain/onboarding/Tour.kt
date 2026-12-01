package id.branchworld.game.domain.onboarding

import kotlinx.serialization.Serializable

/** Where a player stands with a guided tour. Presentation only: no tour state ever reaches a world or its saves. */
@Serializable
internal enum class TourStatus {
    /** Never shown; it will begin on the next suitable world. */
    NotStarted,

    /** The player already had worlds when the tour arrived; it waits until they ask for it. */
    Offered,
    Active,
    Skipped,
    Completed,
}

/**
 * How far a player has come through a tour, kept in their profile so it survives restarts.
 *
 * [baseline] holds the values a step measured when it began (how many rabbits the player had set down, the tick, the
 * newest chronicle moment), so an activity counts from when its step began, including across a restart. [marks] are
 * the parts of the current step already done; they stay done.
 */
@Serializable
internal data class TourProgress(
    val status: TourStatus = TourStatus.NotStarted,
    val step: String = "",
    /** The world the tour runs in: its save slot. */
    val slot: String = "",
    val baseline: Map<String, Long> = emptyMap(),
    val marks: Set<String> = emptySet(),
) {
    val active: Boolean get() = status == TourStatus.Active
    val finished: Boolean get() = status == TourStatus.Skipped || status == TourStatus.Completed

    fun marked(part: String) = part in marks
    fun base(key: String, otherwise: Long = 0) = baseline[key] ?: otherwise
}

/**
 * One part of a step: it is marked when [done] holds for the facts the interface reports, or, when [done] is null,
 * only when the player answers it directly (see [TourMachine.mark]).
 */
internal class TourPart<F>(val id: String, val done: ((facts: F, progress: TourProgress) -> Boolean)? = null)

/**
 * One step of a tour. It begins by measuring [measure] from the current facts into the progress baseline, and ends when
 * every part is marked or the player moves on manually.
 */
internal class TourStep<F>(
    val id: String,
    val parts: List<TourPart<F>>,
    val measure: (F) -> Map<String, Long> = { emptyMap() },
)

/**
 * A small, event-driven tour: an ordered list of steps advanced by real facts the interface reports, plus the
 * player's own answers. Pure and deterministic, so the same facts always lead to the same progress on every platform.
 */
internal class TourMachine<F>(val steps: List<TourStep<F>>, private val ready: (F) -> Boolean = { true }) {
    init {
        require(steps.isNotEmpty()) { "A tour needs at least one step" }
        require(steps.map { it.id }.toSet().size == steps.size) { "Step ids must be unique" }
    }

    fun step(progress: TourProgress): TourStep<F>? = if (progress.active) {
        steps.firstOrNull {
            it.id == progress.step
        }
    } else {
        null
    }

    fun index(progress: TourProgress): Int = steps.indexOfFirst { it.id == progress.step }

    /** Begins (or begins again) from the first step in the world [slot]. */
    fun start(slot: String, facts: F): TourProgress =
        enter(TourProgress(TourStatus.Active, slot = slot), steps.first(), facts)

    /** Carries the current step into the world [slot], measuring it afresh there; parts already done stay done. */
    fun moveTo(progress: TourProgress, slot: String, facts: F): TourProgress {
        val step = step(progress) ?: return progress
        return progress.copy(slot = slot, baseline = step.measure(facts))
    }

    fun skip(progress: TourProgress): TourProgress = if (progress.finished) {
        progress
    } else {
        progress.copy(
            status = TourStatus.Skipped,
            baseline = emptyMap(),
            marks = emptySet(),
        )
    }

    /** The player answered part [part] of the current step directly. */
    fun mark(progress: TourProgress, part: String, facts: F): TourProgress {
        val step = step(progress) ?: return progress
        if (step.parts.none { it.id == part }) return progress
        return advance(progress.copy(marks = progress.marks + part), facts)
    }

    /** Advances one note without marking any activities done. */
    fun next(progress: TourProgress, facts: F): TourProgress {
        val step = step(progress) ?: return progress
        return if (ready(facts)) moveOn(progress, step, facts) else progress
    }

    /** Marks whatever the [facts] show the player has now done, and moves on through every step that is complete. */
    fun advance(progress: TourProgress, facts: F): TourProgress {
        var current = progress
        // Each pass either marks parts or moves one step on; bounded by the number of steps so it always ends.
        repeat(steps.size + 1) {
            val step = step(current) ?: return current
            if (!ready(facts)) return current
            val newly = step.parts.filter { part ->
                !current.marked(part.id) &&
                    part.done?.invoke(facts, current) == true
            }
            if (newly.isNotEmpty()) current = current.copy(marks = current.marks + newly.map { it.id })
            if (step.parts.any { !current.marked(it.id) }) return current
            current = moveOn(current, step, facts)
        }
        return current
    }

    private fun moveOn(progress: TourProgress, step: TourStep<F>, facts: F): TourProgress {
        val next = steps.getOrNull(steps.indexOf(step) + 1) ?: return progress.copy(
            status = TourStatus.Completed,
            step = "",
            baseline = emptyMap(),
            marks = emptySet(),
        )
        return enter(progress, next, facts)
    }

    private fun enter(progress: TourProgress, step: TourStep<F>, facts: F) =
        progress.copy(step = step.id, baseline = step.measure(facts), marks = emptySet())
}
