package id.branchworld.game.ui.home.opening

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import id.branchworld.game.domain.onboarding.OpeningBeat
import id.branchworld.game.domain.onboarding.OpeningFilm
import id.branchworld.game.domain.onboarding.OpeningFilmState

/**
 * Holds one showing of the opening film. The film's clock changes every frame, so readers that only care which shot
 * is on, or whether the menu has appeared, read [shot] and [menuShown] and are not recomposed for each frame.
 */
@Stable
internal class OpeningFilmPlayer(initial: OpeningFilmState? = null) {
    /** The showing on screen, or null when no film is playing. */
    var film: OpeningFilmState? by mutableStateOf(initial)

    /** What the viewport films now, changing only from shot to shot. */
    val shot by derivedStateOf { film?.shot }

    /** Whether the title's menu is set down (true when no film is playing). */
    val menuShown by derivedStateOf { film?.menuShown ?: true }

    /** The beat the soundscape follows, while the film tells one. */
    val beat by derivedStateOf { film?.takeIf { it.telling }?.beat }

    /** The film is on screen: its shots hold the camera, and back or Escape skips it. */
    val playing: Boolean get() = film?.finished == false

    fun play(take: Int) {
        film = OpeningFilm.begin(take)
    }

    fun next() {
        film = film?.let(OpeningFilm::next)
    }

    fun skip() {
        film = film?.let(OpeningFilm::skip)
    }

    companion object {
        /** Keeps the showing across a configuration change: its beat, how far into it, and whether it was skipped. */
        val saver = listSaver<OpeningFilmPlayer, Any>(
            save = { player ->
                player.film?.let { listOf(it.beat.ordinal, it.elapsed, it.skipped, it.finished, it.take) }.orEmpty()
            },
            restore = { values ->
                val beat = (values.getOrNull(0) as? Int)?.let(OpeningBeat.entries::getOrNull)
                OpeningFilmPlayer(
                    beat?.let {
                        OpeningFilmState(
                            it,
                            values.getOrNull(1) as? Float ?: 0f,
                            values.getOrNull(2) as? Boolean ?: false,
                            values.getOrNull(3) as? Boolean ?: false,
                            values.getOrNull(4) as? Int ?: 0,
                        )
                    },
                )
            },
        )
    }
}
