package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The smooth primitives the world is built from, and the trees, stones and toadstools made with them. */
class RoundedShapesTest {
    private fun SurfaceMesh.checkOutward(center: Point3, label: String) {
        for (v in 0..<vertexCount) {
            val n = Point3(normals[v * 3], normals[v * 3 + 1], normals[v * 3 + 2])
            assertEquals(1f, sqrt(n dot n), 1e-3f, "$label normal is unit length")
            val p = Point3(positions[v * 3], positions[v * 3 + 1], positions[v * 3 + 2])
            assertTrue((n dot (p - center)) > -1e-3f, "$label normal faces out at $p")
        }
        assertEquals(0, indices.size % 3)
        // Every triangle winds outward, as back faces are culled.
        for (i in indices.indices step 3) {
            val a = point(indices[i])
            val facing = ((point(indices[i + 1]) - a) cross (point(indices[i + 2]) - a))
            val middle = (a + point(indices[i + 1]) + point(indices[i + 2])) * (1f / 3f)
            assertTrue((facing dot (middle - center)) >= -1e-7f, "$label triangle $i winds outward")
        }
    }

    private fun SurfaceMesh.point(i: Int) = Point3(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2])

    @Test
    fun smoothFormsShadeOutwardAndWindOutward() {
        val center = Point3(0.2f, 0.4f, -0.1f)
        ShapeBuilder().apply { ellipsoid(center, 0.3f, 0.2f, 0.25f) }.build().checkOutward(center, "ellipsoid")
        ShapeBuilder().apply {
            blob(center, 0.3f, 0.2f, 0.25f, seed = 7, bump = 0.1f)
        }.build().checkOutward(center, "blob")
        val lathe = ShapeBuilder().apply {
            lathe(Point3(0f, 0f, 0f), listOf(0f to 0f, 0.2f to 0.05f, 0.25f to 0.3f, 0.1f to 0.5f, 0f to 0.55f))
        }.build()
        lathe.checkOutward(Point3(0f, 0.27f, 0f), "lathe")
    }

    @Test
    fun treesStandOnTheDrawnGroundAndAreTheSameEveryTime() {
        val terrain = IslandGenerator.generate(TerrainKey(104729L))
        val trees = terrain.pinePlacements()
        assertTrue(trees.isNotEmpty())
        assertEquals(trees, terrain.pinePlacements())
        for (tree in trees) assertEquals(terrain.heightAt(tree.x, tree.z), tree.y, 1e-5f)
        // Woods and meadows each show both kinds of tree, but conifers fill the woods.
        val forms = trees.groupingBy { it.variant.form }.eachCount()
        assertTrue(forms.size >= 4, "tree forms $forms")
        for (variant in TREE_VARIANTS) {
            val mesh = variant.mesh
            assertTrue(mesh.indices.size / 3 <= 800, "${variant.form} has ${mesh.indices.size / 3} triangles")
            val heights = mesh.positions.filterIndexed { i, _ -> i % 3 == 1 }
            assertTrue(heights.max() in 0.85f..1.08f && heights.min() > -0.08f, "${variant.form} is a unit tall")
            // Crowns sway, trunks stand: vertex alpha climbs with height.
            val alpha = mesh.colors.filterIndexed { i, _ -> i % 4 == 3 }
            assertTrue(alpha.min() == 0f && alpha.max() > 0.9f)
        }
    }

    @Test
    fun stonesFlowersAndToadstoolsAreWellFormed() {
        val terrain = IslandGenerator.generate(TerrainKey(104729L))
        for ((label, mesh) in listOf(
            "stones" to terrain.weatheredStones(),
            "flowers" to terrain.meadowFlowers(),
            "toadstools" to terrain.mushrooms(),
        )) {
            assertTrue(mesh.indices.isNotEmpty(), label)
            assertTrue(mesh.indices.all { it in 0..<mesh.vertexCount }, label)
            assertTrue(mesh.colors.all { it in 0f..1.2f }, label)
        }
    }
}
