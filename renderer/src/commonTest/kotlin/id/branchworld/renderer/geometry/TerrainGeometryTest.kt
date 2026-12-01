package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The engine-free island geometry every renderer backend draws, checked on every target including iOS. */
class TerrainGeometryTest {
    @Test
    fun chunksHaveUpwardTrianglesAndShareExactCornerHeights() {
        for (key in listOf(104729L, 271828L, 424242L).flatMap { listOf(TerrainKey(it), TerrainKey(it, 3)) }) {
            val terrain = IslandGenerator.generate(key)
            val grid = terrain.grid
            val corners = mutableMapOf<Pair<Float, Float>, Float>()
            var mixedShoreFacets = 0
            var count = 0
            for (z in grid.min..grid.max step CHUNK_SIZE) {
                for (x in grid.min..grid.max step CHUNK_SIZE) {
                    for (face in terrain.facets(x, z)) {
                        val normal = face.normal()
                        assertTrue(normal.y > 0f && normal.x.isFinite() && normal.z.isFinite())
                        val vertices = listOf(face.a, face.b, face.c)
                        if (face.biome == Biome.Beach && vertices.any { it.y < SEA_LEVEL } &&
                            vertices.any { it.y > SEA_LEVEL }
                        ) {
                            mixedShoreFacets++
                        }
                        for (vertex in vertices) assertSharedCorner(terrain, corners, vertex)
                        count++
                    }
                }
            }
            assertTrue(mixedShoreFacets > 0)
            assertTrue(count > 1000)
            for (index in 0..<terrain.propCount) {
                val prop = terrain.prop(index)
                val cell = assertNotNull(terrain.cellAt(prop.x, prop.z))
                val expectedY =
                    (terrain.cornerElevation(prop.x, prop.z) + terrain.cornerElevation(prop.x + 1, prop.z + 1)) / 64f
                assertEquals(expectedY, cellPosition(prop.x, prop.z, cell.elevationTwice).y)
                assertTrue(expectedY > SEA_LEVEL)
            }
        }
    }

    @Test
    fun chunkArraysAreWellFormedAndSitOnTheDrawnGround() {
        val terrain = IslandGenerator.generate(TerrainKey(104729L))
        val chunks = terrain.terrainChunks()
        assertTrue(chunks.isNotEmpty())
        for (chunk in chunks) {
            val mesh = chunk.mesh
            assertEquals(mesh.vertexCount * 3, mesh.normals.size)
            assertEquals(mesh.vertexCount * 4, mesh.colors.size)
            assertEquals(0, mesh.indices.size % 3)
            assertEquals(terrain.facets(chunk.chunkX, chunk.chunkZ).size * 3, mesh.indices.size)
            assertTrue(mesh.indices.all { it in 0..<mesh.vertexCount })
            assertTrue(mesh.colors.all { it in 0f..1.2f })
            for (v in 0..<mesh.vertexCount) {
                val x = mesh.positions[v * 3]
                val z = mesh.positions[v * 3 + 2]
                assertTrue(mesh.normals[v * 3 + 1] > 0f)
                // Corners lie exactly on the cell grid, so the drawn height there is the corner's own height.
                assertTrue(abs(terrain.heightAt(x, z) - mesh.positions[v * 3 + 1]) < 1e-5f)
            }
        }
    }

    @Test
    fun pickingReadsTheSameTrianglesTheMeshDraws() {
        for (key in listOf(TerrainKey(271828L, 3), TerrainKey(104729L))) {
            val terrain = IslandGenerator.generate(key)
            for (z in terrain.grid.min..terrain.grid.max step CHUNK_SIZE) {
                for (x in terrain.grid.min..terrain.grid.max step
                    CHUNK_SIZE) {
                    for (face in terrain.facets(x, z)) {
                        val centroid = (face.a + face.b + face.c) * (1f / 3f)
                        assertTrue(abs(terrain.heightAt(centroid.x, centroid.z) - centroid.y) < 1e-4f)
                    }
                }
            }
        }
    }

    @Test
    fun easedBanksNeverLiftABedOutOfItsWater() {
        val terrain = IslandGenerator.generate(TerrainKey(271828L, 3))
        val watershed = assertNotNull(terrain.watershed)
        var wet = 0
        for (z in terrain.grid.min..terrain.grid.max) {
            for (x in terrain.grid.min..terrain.grid.max) {
                val water = watershed.waterAt(x, z) ?: continue
                for ((cx, cz) in listOf(x to z, x + 1 to z, x to z + 1, x + 1 to z + 1)) {
                    val raw = terrain.cornerElevation(cx, cz).toFloat()
                    if (raw < water.surfaceTwice / 2f) {
                        assertTrue(
                            terrain.displayRelief.corner(cx, cz) <= maxOf(raw, water.surfaceTwice / 2f - 1f) + 1e-4f,
                        )
                        wet++
                    }
                }
            }
        }
        assertTrue(wet > 100)
    }

    @Test
    fun seaIsOneFlatGridFromShallowsToOpenWater() {
        val sea = IslandGenerator.generate(TerrainKey(271828L)).seaSurface()
        assertTrue(sea.indices.all { it in 0..<sea.vertexCount })
        for (v in 0..<sea.vertexCount) {
            assertEquals(SEA_LEVEL, sea.positions[v * 3 + 1])
            assertTrue(sea.colors[v * 4 + 3] in 0f..1f)
        }
        // The far corners are open water: fully transparent shallows weight.
        assertEquals(0f, sea.colors[3])
    }

    @Test
    fun theArchipelagoIsTheSameEveryTimeAndStaysOffTheIsland() {
        for (key in listOf(104729L, 271828L, 424242L).flatMap { listOf(TerrainKey(it, 2), TerrainKey(it, 3)) }) {
            val terrain = IslandGenerator.generate(key)
            val edge = terrain.grid.size / 2 * CELL_SIZE
            val islands = archipelagoFor(key, terrain.grid.size)
            val again = archipelagoFor(key, terrain.grid.size)
            assertTrue(islands.islets.size >= 6, "$key has ${islands.islets.size} islets")
            assertEquals(islands.islets.map { it.x to it.z }, again.islets.map { it.x to it.z })
            for (islet in islands.islets) {
                // Not even an islet's sea floor reaches the island's own grid, where creatures live.
                assertTrue(
                    maxOf(abs(islet.x), abs(islet.z)) - islet.reach > edge,
                    "$key islet at ${islet.x},${islet.z}",
                )
                assertTrue(islet.height(islet.x, islet.z) > 0f)
            }
            assertTrue(islands.land.size == islands.islets.size)
            assertTrue(
                islands.land.all { mesh ->
                    (0..<mesh.vertexCount).all {
                        abs(mesh.positions[it * 3]) > edge ||
                            abs(mesh.positions[it * 3 + 2]) > edge
                    }
                },
            )
            assertTrue(islands.pines.isNotEmpty() && islands.pines.all { it.prop < 0 })
        }
    }

    @Test
    fun theSeaIsFlatAndShallowRoundEveryIslet() {
        val terrain = IslandGenerator.generate(TerrainKey(271828L, 3))
        val islands = archipelagoFor(terrain.key, terrain.grid.size)
        val sea = terrain.seaSurface(islands)
        assertTrue((0..<sea.vertexCount).all { sea.positions[it * 3 + 1] == SEA_LEVEL })
        assertTrue(sea.indices.all { it in 0..<sea.vertexCount })
        for (islet in islands.islets) {
            // Some sea vertex near each islet carries its turquoise shallows.
            val shallow = (0..<sea.vertexCount).any { index ->
                val dx = sea.positions[index * 3] - islet.x
                val dz = sea.positions[index * 3 + 2] - islet.z
                dx * dx + dz * dz < islet.reach * islet.reach && sea.colors[index * 4 + 3] > 0.5f
            }
            assertTrue(shallow, "no shallows round the islet at ${islet.x},${islet.z}")
        }
        // The open sea beyond is deep.
        val far = (0..<sea.vertexCount).filter { abs(sea.positions[it * 3]) >= 48f }
        assertTrue(far.isNotEmpty() && far.all { sea.colors[it * 4 + 3] == 0f })
    }

    /** Every chunk draws a corner at the same height, the display relief's, within its eased reach of the rules. */
    private fun assertSharedCorner(
        terrain: TerrainMap,
        corners: MutableMap<Pair<Float, Float>, Float>,
        vertex: Point3,
    ) {
        val existing = corners.put(vertex.x to vertex.z, vertex.y)
        if (existing != null) assertEquals(existing, vertex.y)
        val cornerX = (vertex.x / CELL_SIZE).roundToInt()
        val cornerZ = (vertex.z / CELL_SIZE).roundToInt()
        assertEquals(terrain.displayRelief.corner(cornerX, cornerZ) / 32f, vertex.y)
        val rules = terrain.cornerElevation(cornerX, cornerZ).toFloat()
        assertTrue(abs(terrain.displayRelief.corner(cornerX, cornerZ) - rules) <= DisplayRelief.MAX_BANK_EASE + 1e-4f)
    }
}
