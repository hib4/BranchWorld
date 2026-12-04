package id.branchworld.game.domain.onboarding

import id.branchworld.game.data.AtlasEntry
import id.branchworld.game.data.PlayerProfile
import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.core.LARGE_LIFE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.projection.OpeningShot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The opening film's timeline, who sees it, and when it counts as seen. */
class OpeningFilmTest {
    private val livingWorld = AtlasEntry(
        "world-1.json",
        1L,
        LARGE_WATERSHED_WORLDGEN_VERSION,
        LARGE_LIFE_RULES_VERSION,
        name = "Moss",
    )

    @Test
    fun theFilmLastsBetweenFifteenAndTwentyFiveSeconds() {
        assertTrue(OpeningFilm.SECONDS in 15f..25f, "${OpeningFilm.SECONDS} s")
    }

    @Test
    fun theBeatsTellTheStoryInOrderFromTheSeaToTheTitle() {
        assertEquals(
            listOf(OpeningShot.Shot.Sea, OpeningShot.Shot.Life, OpeningShot.Shot.Branches, OpeningShot.Shot.Home),
            OpeningBeat.entries.map { it.shot },
        )
    }

    @Test
    fun playedThroughTheClockMovesBeatByBeatAndEnds() {
        var film = OpeningFilm.begin()
        val seen = mutableListOf(film.beat)
        var shown = 0f
        while (!film.finished) {
            film = OpeningFilm.tick(film, 1f / 60f)
            shown += 1f / 60f
            if (!film.finished && film.beat != seen.last()) seen += film.beat
            check(shown < 60f) { "The film never ended" }
        }
        assertEquals(OpeningBeat.entries.toList(), seen.toList())
        assertEquals(OpeningFilm.SECONDS, shown, 0.1f)
        assertNull(film.shot)
        assertTrue(film.menuShown)
    }

    @Test
    fun theMenuSetsDownJustBeforeTheLastBeatEnds() {
        val last = OpeningFilmState(OpeningBeat.Awaits)
        assertFalse(last.menuShown)
        assertTrue(last.copy(elapsed = OpeningBeat.Awaits.seconds - OpeningFilm.MENU_LEAD_SECONDS).menuShown)
        assertFalse(OpeningFilmState(OpeningBeat.Choices, elapsed = 4.9f).menuShown)
    }

    @Test
    fun nextGoesStraightToTheFollowingBeat() {
        val film = OpeningFilm.next(OpeningFilm.begin().copy(elapsed = 1f))
        assertEquals(OpeningBeat.Life, film.beat)
        assertEquals(0f, film.elapsed)
        assertTrue(OpeningFilm.next(OpeningFilmState(OpeningBeat.Awaits)).finished)
    }

    @Test
    fun skippingSettlesOnTheTitleQuicklyWithTheMenuAndNoWords() {
        val skipped = OpeningFilm.skip(OpeningFilmState(OpeningBeat.Life, elapsed = 2f))
        assertTrue(skipped.menuShown)
        assertFalse(skipped.telling)
        assertEquals(OpeningShot(OpeningShot.Shot.Home, OpeningFilm.SETTLE_SECONDS, 0), skipped.shot)
        assertTrue(OpeningFilm.tick(skipped, OpeningFilm.SETTLE_SECONDS).finished)
        assertEquals(skipped, OpeningFilm.skip(skipped))
    }

    @Test
    fun aNewPlayerSeesTheFilmAndNobodyElseIsMadeToWatchIt() {
        assertTrue(OpeningFilm.shouldPlay(PlayerProfile()))
        assertFalse(OpeningFilm.shouldPlay(PlayerProfile(hints = listOf(OPENING_HINT))))
        assertFalse(OpeningFilm.shouldPlay(PlayerProfile(atlas = listOf(livingWorld))))
        assertFalse(
            OpeningFilm.shouldPlay(PlayerProfile(onboarding = TourProgress(TourStatus.Active, FirstWorldTour.MIND))),
        )
        assertFalse(OpeningFilm.shouldPlay(PlayerProfile(onboarding = TourProgress(TourStatus.Skipped))))
    }

    @Test
    fun theFilmCountsAsSeenFromItsLastBeatOrASkipButNotBefore() {
        for (beat in listOf(OpeningBeat.Beginning, OpeningBeat.Life, OpeningBeat.Choices)) {
            assertFalse(OpeningFilm.seen(OpeningFilmState(beat, elapsed = beat.seconds - 0.1f)), beat.name)
        }
        assertTrue(OpeningFilm.seen(OpeningFilmState(OpeningBeat.Awaits)))
        assertTrue(OpeningFilm.seen(OpeningFilm.skip(OpeningFilm.begin())))
        val watched = OpeningFilm.watched(PlayerProfile())
        assertFalse(OpeningFilm.shouldPlay(watched))
        assertEquals(watched, OpeningFilm.watched(watched))
        assertTrue(OpeningFilm.shouldPlay(OpeningFilm.replay(watched)))
    }

    @Test
    fun aStalledFrameNeverRunsTheClockBackwards() {
        val film = OpeningFilm.begin().copy(elapsed = 2f)
        assertEquals(film, OpeningFilm.tick(film, -5f))
    }

    @Test
    fun theLifeShotSettlesOnTheMostInterestingNearbyCreatureEveryTime() {
        fun animal(id: Long, x: Int, species: Species) =
            CreaturePose(id, species, GroundPoint(x, 0, 0), CreatureHeading.PositiveZ, CreatureAction.Idle)
        val creatures = listOf(animal(3, 2, Species.Rabbit), animal(1, 4, Species.Deer), animal(2, 1, Species.Rabbit))
        val interest = { pose: CreaturePose -> if (pose.species == Species.Deer) 5 else 1 }
        assertEquals(1L, OpeningFilm.subject(creatures, null, interest))
        assertEquals(1L, OpeningFilm.subject(creatures.reversed(), null, interest))
        // Equal interest falls to the lowest id, whatever order the poses come in.
        assertEquals(2L, OpeningFilm.subject(creatures.filter { it.species == Species.Rabbit }, null, interest))
        assertNull(OpeningFilm.subject(emptyList(), null, interest))
    }
}
