package id.branchworld.game.domain.watch

import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.projection.ThoughtKind

/**
 * Watch mode's choice of subject, like a nature film's: whichever animal is doing the most worth seeing, held long
 * enough to watch it happen. Presentation only, from the read-only poses; it never changes the world.
 */
internal object WatchDirector {
    /** Seconds the camera stays with a subject that is still doing something, before it looks for a better one. */
    const val HOLD_SECONDS = 12f

    /** How much is worth watching in what [pose] is doing; 0 when nothing is. */
    fun interest(pose: CreaturePose): Int {
        val thought = pose.thought ?: return 0
        val base = when (thought.kind) {
            ThoughtKind.Chasing -> 100
            ThoughtKind.Stalking -> 70
            ThoughtKind.Howling -> if (thought.withPack) 65 else 50
            ThoughtKind.Courting -> 55
            ThoughtKind.Fleeing, ThoughtKind.FleeingFire -> 50
            ThoughtKind.Alarmed -> 30
            ThoughtKind.Feeding -> 25
            ThoughtKind.Hunting -> 20
            else -> 0
        }
        // Young animals are worth a look even when grazing.
        return base + if (pose.juvenile) 12 else 0
    }

    /**
     * The animal to watch next: [current] while it is still there, still doing something and held less than
     * [HOLD_SECONDS]; otherwise the most interesting animal (lowest id on a tie), or [current] if nothing beats it.
     */
    fun choose(creatures: List<CreaturePose>, current: Long?, heldSeconds: Float): Long? {
        val now = creatures.firstOrNull { it.id == current }
        val nowInterest = now?.let(::interest) ?: 0
        if (now != null && nowInterest > 0 && heldSeconds < HOLD_SECONDS) return current
        val best = creatures.asSequence().filter { interest(it) > 0 }
            .maxWithOrNull(compareBy<CreaturePose> { interest(it) }.thenByDescending { it.id }) ?: return now?.id
        return if (now != null && nowInterest >= interest(best)) current else best.id
    }
}
