package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.concurrent.Volatile

/**
 * The ground as it is drawn: the simulation's whole-step corner heights eased by at most [MaxEase] of a step, so gentle
 * slopes read as slopes instead of one-step terraces. Presentation only: the rules keep their integer heights.
 *
 * Coast corners keep their exact height. Banks beside rivers and lakes may only sink toward the water, rounding the
 * shore, and beds stay at least a step under the surface, so water lies where the rules put it. The mesh, the water's
 * bed, [heightAt] and picking all read this one relief.
 */
internal class DisplayRelief(private val terrain: TerrainMap) {
    private val grid = terrain.grid
    private val across = grid.size + 1
    private val heights = FloatArray(across * across)

    init {
        val watershed = terrain.watershed
        fun raw(x: Int, z: Int) =
            terrain.cornerElevation(x.coerceIn(grid.min, grid.maxCorner), z.coerceIn(grid.min, grid.maxCorner))
        // Two passes of a small blur: enough to round shorelines and terraces without moving hills.
        val blurred = FloatArray(across * across) { raw(grid.min + it % across, grid.min + it / across).toFloat() }
        repeat(2) {
            val from = blurred.copyOf()
            fun at(x: Int, z: Int) =
                from[index(x.coerceIn(grid.min, grid.maxCorner), z.coerceIn(grid.min, grid.maxCorner))]
            for (z in grid.min..grid.maxCorner) {
                for (x in grid.min..grid.maxCorner) {
                    var sum = at(x, z) * 4f
                    sum += (at(x - 1, z) + at(x + 1, z) + at(x, z - 1) + at(x, z + 1)) * 2f
                    sum += at(x - 1, z - 1) + at(x + 1, z - 1) + at(x - 1, z + 1) + at(x + 1, z + 1)
                    blurred[index(x, z)] = sum / 16f
                }
            }
        }
        for (z in grid.min..grid.maxCorner) {
            for (x in grid.min..grid.maxCorner) {
                val own = raw(x, z).toFloat()
                var coast = own <= 1f
                var surface = Float.NEGATIVE_INFINITY
                var lowest = Float.POSITIVE_INFINITY
                for (dz in -1..0) {
                    for (dx in -1..0) {
                        val cell = terrain.cellAt(x + dx, z + dz)
                        if (cell == null || cell.biome == Biome.Water || cell.biome == Biome.Beach) coast = true
                        watershed?.waterAt(x + dx, z + dz)?.let {
                            surface = maxOf(surface, it.surfaceTwice / 2f)
                            lowest = minOf(lowest, it.surfaceTwice / 2f)
                        }
                    }
                }
                val ease = blurred[index(x, z)] - own
                heights[index(x, z)] = when {
                    coast -> own

                    surface == Float.NEGATIVE_INFINITY -> own + ease.coerceIn(-MAX_EASE, MAX_EASE)

                    // Banks above the water may slump toward it, rounding the shore; beds stay a step under the surface.
                    own >= surface -> own + ease.coerceIn(-MAX_BANK_EASE, 0f)

                    else -> own + ease.coerceIn(-MAX_EASE, minOf(MAX_EASE, lowest - 1f - own).coerceAtLeast(0f))
                }
            }
        }
    }

    private fun index(x: Int, z: Int) = (z - grid.min) * across + x - grid.min

    /**
     * Whether cell ([x], [z]) is split along its a–d diagonal (from its first corner to the opposite one) rather than
     * b–c: whichever diagonal joins the closer heights, so a slope across the cell reads as one face, not a sawtooth.
     */
    fun splitsFromA(x: Int, z: Int): Boolean {
        val ad = kotlin.math.abs(corner(x, z) - corner(x + 1, z + 1))
        val bc = kotlin.math.abs(corner(x + 1, z) - corner(x, z + 1))
        return ad <= bc
    }

    /** The drawn height of a corner, in elevation steps. */
    fun corner(x: Int, z: Int): Float =
        heights[index(x.coerceIn(grid.min, grid.maxCorner), z.coerceIn(grid.min, grid.maxCorner))]

    companion object {
        /** No corner moves more than this many elevation steps from the rules' own height. */
        const val MAX_EASE = 0.8f

        /** A bank beside water may sink this many steps, so shores follow a rounded contour instead of the cells. */
        const val MAX_BANK_EASE = 2.2f

        @Volatile
        private var recent: List<DisplayRelief> = emptyList()

        /** One relief per island, kept for the few islands a session shows at a time. */
        fun of(terrain: TerrainMap): DisplayRelief {
            recent.firstOrNull { it.terrain === terrain }?.let { return it }
            val made = DisplayRelief(terrain)
            recent = (listOf(made) + recent).take(4)
            return made
        }
    }
}

internal val TerrainMap.displayRelief: DisplayRelief get() = DisplayRelief.of(this)
