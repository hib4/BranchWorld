package id.branchworld.renderer.geometry

import id.branchworld.simulation.ecology.Species
import kotlin.test.Test
import kotlin.test.assertTrue

class GhostFigureTest {
    private class Shape(val parts: Int, val height: Float, val length: Float, val floor: Float)

    private fun shape(species: Species): Shape {
        val out = MeshArrays(256)
        ghostFigure(out, species, Point3(0f, 0f, 0f), 1f, Rgba(1f, 1f, 1f))
        val mesh = out.build()
        val ys = mesh.positions.filterIndexed { i, _ -> i % 3 == 1 }
        val xs = mesh.positions.filterIndexed { i, _ -> i % 3 == 0 }
        // Every ellipsoid adds the same number of vertices, so the count says how many parts the figure has.
        return Shape(mesh.positions.size / 3 / 112, ys.max(), xs.max() - xs.min(), ys.min())
    }

    @Test
    fun eachKindHasItsOwnSilhouette() {
        val rabbit = shape(Species.Rabbit)
        val deer = shape(Species.Deer)
        val wolf = shape(Species.Wolf)
        val fox = shape(Species.Fox)
        // Rabbits stand on their bodies; the others on four legs.
        assertTrue(
            rabbit.parts == 4 && deer.parts == 7 && wolf.parts == 8 && fox.parts == 9,
            "parts ${listOf(rabbit, deer, wolf, fox).map {
                it.parts
            }}",
        )
        // The deer stands tallest for its size; wolf and fox are long and low with a tail behind.
        assertTrue(deer.height > wolf.height && deer.height > fox.height, "deer is tallest")
        assertTrue(wolf.length > wolf.height && fox.length > fox.height, "wolf and fox are long and low")
        assertTrue(rabbit.height > rabbit.length, "rabbit's ears stand up")
        for (shape in listOf(rabbit, deer, wolf, fox)) assertTrue(shape.floor >= -0.01f, "figures stand on the ground")
    }
}
