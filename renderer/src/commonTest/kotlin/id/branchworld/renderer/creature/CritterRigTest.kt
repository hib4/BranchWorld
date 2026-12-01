package id.branchworld.renderer.creature

import id.branchworld.renderer.assets.gltf.NodeTransform
import id.branchworld.renderer.geometry.Mat4
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.renderer.geometry.WorldPalette
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.Species
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The shared rounded animals every renderer draws: their shapes, sizes, colours and poses. */
class CritterRigTest {
    private fun look(
        action: CreatureAction,
        gait: Gait = Gait.Stand,
        clock: Float = 1.3f,
        phase: Float = 0.25f,
        still: Boolean = false,
        male: Boolean = true,
        juvenile: Boolean = false,
    ) = CritterLook(action, gait, phase, if (gait == Gait.Stand) 0f else 1f, clock, 5, male, juvenile, still)

    @Test
    fun everyAnimalIsACompleteLightRigInTheOldModelSpace() {
        // The old Cube Pets stood 1.6 to 2 units tall; the shared body scales keep their meaning only if this holds.
        val expected = mapOf(Species.Rabbit to 2.0f, Species.Deer to 2.05f, Species.Fox to 1.7f, Species.Wolf to 1.6f)
        for (species in Species.entries) {
            val design = critterDesign(species)
            val roles =
                listOf(CritterRole.Body, CritterRole.Head, CritterRole.EyeLeft, CritterRole.EyeRight, CritterRole.Tail)
            for (role in roles) {
                assertTrue(design.indexOf(role) >= 0, "$species has a $role")
            }
            assertTrue(design.triangles <= 1_600, "$species has ${design.triangles} triangles")
            val (low, high) = design.restBounds()
            assertTrue(abs(high.y - expected.getValue(species)) < 0.3f, "$species stands ${high.y} tall")
            assertTrue(low.y > -0.05f && low.y < 0.05f, "$species stands on the ground (${low.y})")
            for ((index, node) in design.nodes.withIndex()) assertTrue(node.parent < index, "$species parts in order")
        }
        // Deer are tallest without antlers too; wolves are bigger than foxes.
        fun neck(species: Species) = critterDesign(species).let { design ->
            design.restMatrices()[design.indexOf(CritterRole.Head)].point(Point3(0f, 0f, 0f)).y
        }
        assertTrue(neck(Species.Deer) > neck(Species.Wolf) && neck(Species.Wolf) > neck(Species.Fox))
    }

    @Test
    fun speciesKeepDistinctCoats() {
        fun luma(c: Rgba) = 0.2126f * c.r + 0.7152f * c.g + 0.0722f * c.b
        val coats =
            listOf(WorldPalette.RABBIT_COAT, WorldPalette.FOX_COAT, WorldPalette.WOLF_COAT, WorldPalette.DEER_COAT)
        for (i in coats.indices) {
            for (j in i + 1..<coats.size) {
                val a = coats[i]
                val b = coats[j]
                val apart = abs(luma(a) - luma(b)) + abs((a.r - a.b) - (b.r - b.b))
                assertTrue(apart > 0.2f, "coats $i and $j read alike")
            }
        }
        // Cream rabbits are the lightest, charcoal wolves the coolest.
        assertTrue(coats.all { luma(it) <= luma(WorldPalette.RABBIT_COAT) })
        assertTrue(coats.all { it.b - it.r <= WorldPalette.WOLF_COAT.b - WorldPalette.WOLF_COAT.r })
    }

    @Test
    fun everyActionPosesEveryPartFinitely() {
        for (species in Species.entries) {
            val design = critterDesign(species)
            for (action in CreatureAction.entries) {
                for (gait in Gait.entries) {
                    val pose = design.pose(look(action, gait))
                    assertEquals(design.nodes.size, pose.size)
                    for (t in pose) {
                        val values = listOf(t.tx, t.ty, t.tz, t.rx, t.ry, t.rz, t.rw, t.sx, t.sy, t.sz)
                        assertTrue(values.all { it.isFinite() }, "$species $action $gait")
                        assertEquals(1f, t.rx * t.rx + t.ry * t.ry + t.rz * t.rz + t.rw * t.rw, 1e-4f)
                    }
                }
            }
        }
    }

    @Test
    fun eyesBlinkAndCloseInSleep() {
        val design = critterDesign(Species.Fox)
        val eye = design.indexOf(CritterRole.EyeLeft)
        val openings = (0..<400).map { step -> design.pose(look(CreatureAction.Idle, clock = step * 0.02f))[eye].sy }
        assertTrue(openings.max() == 1f && openings.min() < 0.3f, "eyes open and close within 8 s")
        assertTrue(design.pose(look(CreatureAction.Sleeping))[eye].sy < 0.2f)
    }

    @Test
    fun restingAnimalsLieOnTheGroundAndRunnersLeaveIt() {
        for (species in Species.entries) {
            val design = critterDesign(species)
            val body = design.indexOf(CritterRole.Body)
            val standing = design.pose(look(CreatureAction.Idle, clock = 0f, still = true))[body].ty
            val lying = design.pose(look(CreatureAction.Sleeping, still = true))[body].ty
            assertTrue(lying < standing - 0.05f, "$species lies down")
            val lowest = (0..<20).minOf { step ->
                lowestPoint(design, design.pose(look(CreatureAction.Sleeping, clock = step * 0.3f)))
            }
            assertTrue(lowest > -0.12f, "$species sleeps on the ground, not in it ($lowest)")
            val heights = (0..<16).map { step ->
                design.pose(look(CreatureAction.Fleeing, Gait.Run, phase = step / 16f))[body].ty
            }
            assertTrue(heights.max() - heights.min() > 0.03f, "$species bounds as it runs")
        }
    }

    @Test
    fun reducedMotionHoldsAStillPose() {
        for (species in Species.entries) {
            val design = critterDesign(species)
            val first = design.pose(look(CreatureAction.Walking, Gait.Walk, clock = 0.4f, phase = 0.1f, still = true))
            val later = design.pose(look(CreatureAction.Walking, Gait.Walk, clock = 3.9f, phase = 0.7f, still = true))
            assertEquals(first, later, "$species holds still")
        }
    }

    @Test
    fun onlyGrownStagsCarryAntlersAndOnlyFawnsTheirSpots() {
        val design = critterDesign(Species.Deer)
        val antlers = design.indexOf(CritterRole.Antlers)
        val spots = design.indexOf(CritterRole.Spots)
        assertEquals(1f, design.pose(look(CreatureAction.Idle, male = true))[antlers].sx)
        assertEquals(0f, design.pose(look(CreatureAction.Idle, male = false))[antlers].sx)
        assertEquals(0f, design.pose(look(CreatureAction.Idle, male = true, juvenile = true))[antlers].sx)
        assertEquals(0f, design.pose(look(CreatureAction.Idle))[spots].sx)
        assertTrue(design.pose(look(CreatureAction.Idle, juvenile = true))[spots].sx > 0f)
    }

    private fun lowestPoint(design: CritterDesign, pose: List<NodeTransform>): Float {
        var lowest = Float.MAX_VALUE
        for ((index, matrix) in design.matrices(Mat4(), pose).withIndex()) {
            val p = design.nodes[index].mesh.positions
            for (i in p.indices step 3) {
                if (matrix.m[0] == 0f && matrix.m[5] == 0f) continue
                lowest = min(lowest, matrix.point(Point3(p[i], p[i + 1], p[i + 2])).y)
            }
        }
        return max(lowest, -1f)
    }
}
