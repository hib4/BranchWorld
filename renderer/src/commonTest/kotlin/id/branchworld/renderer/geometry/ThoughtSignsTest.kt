package id.branchworld.renderer.geometry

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
import kotlin.test.assertTrue

class ThoughtSignsTest {
    private fun thought(kind: ThoughtKind) = CreatureThought(kind, null, null, false)

    @Test
    fun onlyMomentsWorthNoticingGetASign() {
        assertEquals(SignKind.Alarm, signFor(thought(ThoughtKind.Alarmed)))
        assertEquals(SignKind.Alarm, signFor(thought(ThoughtKind.Fleeing)))
        assertEquals(SignKind.Hunt, signFor(thought(ThoughtKind.Chasing)))
        assertEquals(SignKind.Hunt, signFor(thought(ThoughtKind.Stalking)))
        assertEquals(SignKind.Heart, signFor(thought(ThoughtKind.Courting)))
        assertEquals(SignKind.Sleep, signFor(thought(ThoughtKind.Sleeping)))
        assertEquals(SignKind.Howl, signFor(thought(ThoughtKind.Howling)))
        for (quiet in listOf(
            ThoughtKind.Grazing,
            ThoughtKind.Wandering,
            ThoughtKind.Drinking,
            ThoughtKind.Resting,
            ThoughtKind.Patrolling,
        )) {
            assertNull(signFor(thought(quiet)), "$quiet shows no sign")
        }
        assertNull(signFor(null))
    }

    @Test
    fun everySignIsASmallUprightShapeStandingOnItsFoot() {
        for (kind in SignKind.entries) {
            val mesh = thoughtSign(kind)
            assertTrue(mesh.vertexCount > 0 && mesh.indices.size % 3 == 0, "$kind has triangles")
            val ys = mesh.positions.filterIndexed { i, _ -> i % 3 == 1 }
            val zs = mesh.positions.filterIndexed { i, _ -> i % 3 == 2 }
            assertTrue(
                ys.min() >= -0.01f && ys.max() in 0.08f..0.16f,
                "$kind is about 0.12 tall: ${ys.min()}..${ys.max()}",
            )
            assertTrue(zs.all { it in 0f..0.005f }, "$kind is flat, for turning toward the camera")
        }
    }

    @Test
    fun signsGoToTheNearestAnimalsFirstAndStopFarAway() {
        val ground = GroundPoint(0, 0, 0)
        fun pose(id: Long, kind: ThoughtKind, species: Species = Species.Rabbit) =
            CreaturePose(id, species, ground, CreatureHeading.PositiveX, CreatureAction.Idle, thought = thought(kind))
        // Animals in a line along +x; the camera sits at the origin.
        val poses = List(40) { pose(it.toLong() + 1, if (it % 2 == 0) ThoughtKind.Alarmed else ThoughtKind.Grazing) } +
            pose(100, ThoughtKind.Howling, Species.Wolf)
        val at = { id: Long -> Point3(if (id == 100L) 2.5f else id.toFloat(), 0f, 0f) }
        val signs = placeSigns(poses, at, Point3(0f, 0f, 0f), 0f, reducedMotion = true)
        assertTrue(signs.size <= MAX_SIGNS, "capped")
        assertEquals(SignKind.Howl, signs.first { it.x == 2.5f }.kind, "the howling wolf at 2.5 has its sign")
        assertTrue(signs.all { it.x < 30f }, "none far away")
        // Alarmed animals have odd ids (and stand at odd x); the grazing ones between them show no sign.
        assertTrue(
            signs.filter {
                it.kind == SignKind.Alarm
            }.all { it.x.toInt() % 2 == 1 },
            "grazing animals show none",
        )
        assertEquals(signs.sortedBy { it.x }.map { it.x }, signs.map { it.x }, "nearest first")
        assertEquals(
            0.255f * 1.35f * 2.4f,
            signs.first {
                it.kind == SignKind.Howl
            }.y,
            0.0001f,
            "a wolf's sign floats over its head",
        )
    }
}
