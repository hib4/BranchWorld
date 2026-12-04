package id.branchworld.game.domain.onboarding

import id.branchworld.game.data.PlayerProfile
import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.projection.OpeningShot
import id.branchworld.simulation.terrain.LandmarkKind
import id.branchworld.simulation.terrain.TerrainMap

/** The profile mark of a player who has seen the opening film, or chose to skip it. */
internal const val OPENING_HINT = "opening"

/** One beat of the opening film: a line of its story told over one shot of the living island. */
internal enum class OpeningBeat(val shot: OpeningShot.Shot, val seconds: Float) {
    /** Every world has a beginning. */
    Beginning(OpeningShot.Shot.Sea, 6.0f),

    /** And slowly, life found its way. */
    Life(OpeningShot.Shot.Life, 6.5f),

    /** But not every world follows the same story. */
    Choices(OpeningShot.Shot.Branches, 5.0f),

    /** Your world awaits. */
    Awaits(OpeningShot.Shot.Home, 4.5f),
}

/**
 * Where the opening film stands: the [beat] on screen and how many [elapsed] seconds into it. [skipped] films settle
 * quickly into the title without their words; [take] tells one showing of the film from the next. Presentation only.
 */
internal data class OpeningFilmState(
    val beat: OpeningBeat = OpeningBeat.Beginning,
    val elapsed: Float = 0f,
    val skipped: Boolean = false,
    val finished: Boolean = false,
    val take: Int = 0,
) {
    /** How long the current beat lasts: a skipped film only settles the camera. */
    val seconds: Float get() = if (skipped) OpeningFilm.SETTLE_SECONDS else beat.seconds

    /** What the viewport films now, or null once the film has ended. */
    val shot: OpeningShot? get() = if (finished) null else OpeningShot(beat.shot, seconds, take)

    /** The title's menu sets down over the end of the last beat, or at once when the film is skipped. */
    val menuShown: Boolean get() = finished || skipped ||
        (beat == OpeningBeat.Awaits && elapsed >= beat.seconds - OpeningFilm.MENU_LEAD_SECONDS)

    /** The words of the current beat are on screen. */
    val telling: Boolean get() = !finished && !skipped
}

/**
 * The opening film: about twenty seconds of the real island, from dawn at sea to the title, shown once to a new player
 * before their first world. Pure, so every platform tells it the same way; nothing here reaches a world or its saves.
 */
internal object OpeningFilm {
    /** How long a skipped film takes to settle the camera onto the title's view. */
    const val SETTLE_SECONDS = 1.6f

    /** How long before the film's end the title's menu begins to set down, so the two overlap. */
    const val MENU_LEAD_SECONDS = 0.9f

    /** The whole film, start to finish. */
    val SECONDS: Float = OpeningBeat.entries.sumOf { it.seconds.toDouble() }.toFloat()

    /**
     * Whether [profile] should see the film now: a new player who has never seen or skipped it, has made no world
     * and has not begun the first-world tour. Returning players are never made to watch it again.
     */
    fun shouldPlay(profile: PlayerProfile): Boolean = !profile.seen(OPENING_HINT) &&
        profile.worlds.isEmpty() &&
        profile.onboarding.status == TourStatus.NotStarted

    /** A fresh showing, as the next [take]. */
    fun begin(take: Int = 0) = OpeningFilmState(take = take)

    /** Moves [state] on by [seconds] of shown time, entering the next beat when one ends. */
    fun tick(state: OpeningFilmState, seconds: Float): OpeningFilmState {
        if (state.finished) return state
        val elapsed = state.elapsed + seconds.coerceAtLeast(0f)
        if (elapsed < state.seconds) return state.copy(elapsed = elapsed)
        return next(state)
    }

    /** The player asked for the next beat; after the last beat the film ends. */
    fun next(state: OpeningFilmState): OpeningFilmState {
        if (state.finished) return state
        if (state.skipped) return state.copy(finished = true)
        val following = OpeningBeat.entries.getOrNull(state.beat.ordinal + 1)
        return if (following == null) {
            state.copy(finished = true)
        } else {
            state.copy(beat = following, elapsed = 0f)
        }
    }

    /** The player skipped: the camera settles on the title and the menu appears at once. */
    fun skip(state: OpeningFilmState): OpeningFilmState = if (state.finished || state.skipped) {
        state
    } else {
        state.copy(beat = OpeningBeat.Awaits, elapsed = 0f, skipped = true)
    }

    /**
     * Whether [state] counts as seen. A player who reached the last beat, or skipped, is not shown it again; one whose
     * film was interrupted earlier sees it from the start next time.
     */
    fun seen(state: OpeningFilmState): Boolean = state.finished || state.skipped || state.beat == OpeningBeat.Awaits

    /** Marks the film seen in [profile]. */
    fun watched(profile: PlayerProfile): PlayerProfile = profile.see(OPENING_HINT)

    /** Lets [profile] see the film again, as Settings offers. */
    fun replay(profile: PlayerProfile): PlayerProfile = profile.copy(hints = profile.hints - OPENING_HINT)

    /**
     * The creature the life shot settles on: of those nearest the river's basin, where the camera arrives, the one
     * most worth seeing, by [interest]. Null on an island with no animals yet.
     */
    fun subject(creatures: List<CreaturePose>, terrain: TerrainMap?, interest: (CreaturePose) -> Int): Long? {
        if (creatures.isEmpty()) return null
        val basin = terrain?.watershed?.landmarks?.firstOrNull { it.kind == LandmarkKind.Basin }
        val near = if (basin == null) {
            creatures
        } else {
            creatures.sortedWith(
                compareBy<CreaturePose> {
                    val dx = it.ground.x - basin.x
                    val dz = it.ground.z - basin.z
                    dx * dx + dz * dz
                }.thenBy { it.id },
            ).take(NEAREST_SUBJECTS)
        }
        return near.maxWith(compareBy<CreaturePose> { interest(it) }.thenBy { -it.id }).id
    }

    private const val NEAREST_SUBJECTS = 6
}
