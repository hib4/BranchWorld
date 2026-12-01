package id.branchworld.game.domain.watch

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.projection.CreatureThought
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.projection.ThoughtKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WatchDirectorTest {
    private fun pose(id: Long, kind: ThoughtKind?, juvenile: Boolean = false) = CreaturePose(
        id,
        Species.Rabbit,
        GroundPoint(0, 0, 0),
        CreatureHeading.PositiveX,
        CreatureAction.Idle,
        juvenile = juvenile,
        thought = kind?.let {
            CreatureThought(it)
        },
    )

    @Test
    fun aChaseWinsOverEverydayLife() {
        val world =
            listOf(
                pose(1, ThoughtKind.Grazing),
                pose(2, ThoughtKind.Alarmed),
                pose(3, ThoughtKind.Chasing),
                pose(4, ThoughtKind.Courting),
            )
        assertEquals(3L, WatchDirector.choose(world, current = null, heldSeconds = 0f))
    }

    @Test
    fun theCameraHoldsItsSubjectUntilItHasBeenWatched() {
        val world = listOf(pose(2, ThoughtKind.Alarmed), pose(3, ThoughtKind.Chasing))
        assertEquals(2L, WatchDirector.choose(world, current = 2, heldSeconds = 5f), "held while still doing something")
        assertEquals(3L, WatchDirector.choose(world, current = 2, heldSeconds = 13f), "then moves to the better scene")
        val quiet = listOf(pose(2, ThoughtKind.Grazing), pose(3, ThoughtKind.Chasing))
        assertEquals(
            3L,
            WatchDirector.choose(quiet, current = 2, heldSeconds = 1f),
            "a subject gone quiet is left at once",
        )
        assertEquals(
            3L,
            WatchDirector.choose(listOf(pose(3, ThoughtKind.Chasing)), current = 2, heldSeconds = 1f),
            "and one that is gone",
        )
    }

    @Test
    fun aQuietWorldKeepsWhatItHasOrWaits() {
        val calm = listOf(pose(1, ThoughtKind.Grazing), pose(2, ThoughtKind.Wandering))
        assertNull(WatchDirector.choose(calm, current = null, heldSeconds = 0f))
        assertEquals(2L, WatchDirector.choose(calm, current = 2, heldSeconds = 30f))
        assertEquals(
            1L,
            WatchDirector.choose(
                listOf(pose(1, ThoughtKind.Grazing, juvenile = true), pose(2, ThoughtKind.Grazing)),
                null,
                0f,
            ),
            "a young one is worth a look",
        )
    }
}
