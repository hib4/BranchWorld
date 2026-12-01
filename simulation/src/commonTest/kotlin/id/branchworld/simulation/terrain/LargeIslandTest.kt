package id.branchworld.simulation.terrain

import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.ISLAND_SEEDS
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** World generator 3: the same landscapes as version 2, twice as wide and long. */
class LargeIslandTest {
    @Test
    fun largeIslandsDrainToTheCoastWithFourTimesTheLand() {
        val seeds = ISLAND_SEEDS + (-6L..6L).toList()
        val digests = mutableSetOf<ULong>()
        for (seed in seeds) {
            val key = TerrainKey(seed, LARGE_WATERSHED_WORLDGEN_VERSION)
            val terrain = IslandGenerator.generate(key)
            val grid = terrain.grid
            assertEquals(TerrainGrid.LARGE, grid)
            assertTrue(digests.add(terrain.digest), "seed=$seed")
            assertEquals(terrain.digest, IslandGenerator.generate(key).digest)
            val watershed = assertNotNull(terrain.watershed, "seed=$seed")
            val classic = IslandGenerator.generate(TerrainKey(seed, WATERSHED_WORLDGEN_VERSION))
            assertEquals(classic.watershed?.landscape, watershed.landscape, "seed=$seed keeps its landscape")

            val reachable = TerrainNavigation(terrain).reachableCells()
            val classicReachable = TerrainNavigation(classic).reachableCells()
            assertTrue(
                reachable.size >= classicReachable.size * 3,
                "seed=$seed: ${reachable.size} vs ${classicReachable.size}",
            )
            // More drinking banks, spread along the water of four times the land.
            assertTrue(watershed.drinkingBanks.size in 3..6, "seed=$seed banks=${watershed.drinkingBanks.size}")
            for ((x, z) in watershed.drinkingBanks) assertTrue(reachable.any { it.x == x && it.z == z })
            for (i in grid.min..grid.maxCorner) {
                assertTrue(terrain.cornerElevation(grid.min, i) < 0 && terrain.cornerElevation(grid.maxCorner, i) < 0)
                assertTrue(terrain.cornerElevation(i, grid.min) < 0 && terrain.cornerElevation(i, grid.maxCorner) < 0)
            }
            for (z in grid.min..grid.max) {
                for (x in grid.min..grid.max) {
                    val tile = watershed.waterAt(x, z) ?: continue
                    assertEquals(1, abs(x - tile.downstreamX) + abs(z - tile.downstreamZ))
                    val target = watershed.waterAt(tile.downstreamX, tile.downstreamZ)
                    if (target == null) {
                        assertTrue(
                            assertNotNull(terrain.cellAt(tile.downstreamX, tile.downstreamZ)).elevationTwice <= 0,
                        )
                    } else {
                        assertTrue(target.surfaceTwice <= tile.surfaceTwice)
                    }
                }
            }
            if (seed in ISLAND_SEEDS) {
                val biomes = (grid.min..grid.max).flatMap { z ->
                    (grid.min..grid.max).map { x -> terrain.cellAt(x, z)!!.biome }
                }
                println(
                    "LARGE_ISLAND seed=$seed landscape=${watershed.landscape} reachable=${reachable.size} " +
                        "(classic ${classicReachable.size}) props=${terrain.propCount} " +
                        Biome.entries.joinToString(" ") { b -> "$b=${biomes.count { it == b }}" } +
                        " digest=0x${terrain.digest.toString(16)}",
                )
            }
        }
    }
}
