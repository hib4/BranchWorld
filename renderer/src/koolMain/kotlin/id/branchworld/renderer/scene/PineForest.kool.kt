package id.branchworld.renderer.scene

import de.fabmax.kool.math.MutableMat4f
import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.math.deg
import de.fabmax.kool.scene.InstanceLayouts
import de.fabmax.kool.scene.Mesh
import de.fabmax.kool.scene.MeshInstanceList
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.addColorMesh
import id.branchworld.renderer.geometry.TREE_VARIANTS
import id.branchworld.renderer.geometry.YOUNG_PINE
import id.branchworld.renderer.geometry.archipelago
import id.branchworld.renderer.geometry.pinePlacements
import id.branchworld.simulation.ecology.fire.Succession
import id.branchworld.simulation.projection.SettlementPose
import id.branchworld.simulation.terrain.TerrainMap

/**
 * The island's trees: each shared rounded tree variant one instanced clay mesh, placed on the terrain's pine props and
 * swaying in the wind. Trees on settlement plots are hidden while the plots are in use (cosmetic); trees the fire took
 * or the axe felled come down and return young, following the authoritative stand record (rules v11).
 */
internal class PineForest(scene: Scene, terrain: TerrainMap, clay: ClayShaders) {
    private val shader = clay.make(instances = ClayShader.Instances.Matrix, sway = ClayShader.Sway.Crown)

    // The island's own trees, then the archipelago's, which no fire or settlement ever reaches.
    private val placements = terrain.pinePlacements() + terrain.archipelago().pines

    /** Each variant's mesh with its trees and their cells, so settlements can clear the trees on their plots. */
    private val stands: List<Pair<Mesh<*>, List<PineInstance>>> = TREE_VARIANTS.mapNotNull { variant ->
        val trees = placements.filter { it.variant == variant }.map { tree ->
            PineInstance(
                tree.prop,
                tree.cell,
                MutableMat4f().translate(tree.x, tree.y, tree.z).rotate(tree.yawDegrees.deg, Vec3f.Y_AXIS)
                    .scale(tree.scale),
            )
        }
        if (trees.isEmpty()) return@mapNotNull null
        val mesh = scene.addColorMesh("Trees ${variant.form}", instances = MeshInstanceList(InstanceLayouts.ModelMat)) {
            generate { addSurface(variant.mesh) }
            shader = this@PineForest.shader
            isFrustumChecked = false
        }
        mesh to trees
    }
    private var shownStands: Map<Int, Succession>? = null
    private var clearedCells: Set<Long>? = null

    init {
        show(emptyList(), emptyMap())
    }

    fun show(sites: List<SettlementPose>, burned: Map<Int, Succession>) {
        val cells = buildSet {
            for (site in sites) {
                val village = site.village ?: continue
                for (ground in village.structures.map { it.ground } + village.center) {
                    for (dz in -1..1) for (dx in -1..1) add(cellKey(ground.x + dx, ground.z + dz))
                }
            }
        }
        if (cells == clearedCells && burned == shownStands) return
        clearedCells = cells
        shownStands = burned
        for ((mesh, stand) in stands) {
            val kept = stand.filter {
                it.cell !in cells &&
                    burned[it.prop].let { stage ->
                        stage == null || stage == Succession.Scrub ||
                            stage == Succession.Grove
                    }
            }
            mesh.addInstances<InstanceLayouts.ModelMat>(kept.size, clear = true) { buffer ->
                for (tree in kept) {
                    val young = burned[tree.prop] == Succession.Scrub
                    val matrix = if (young) MutableMat4f(tree.matrix).scale(YOUNG_PINE) else tree.matrix
                    buffer.put { set(it.modelMat, matrix) }
                }
            }
        }
    }
}

private class PineInstance(val prop: Int, val cell: Long, val matrix: MutableMat4f)

private fun cellKey(x: Int, z: Int): Long = (x.toLong() shl 32) or (z.toLong() and 0xffffffffL)
