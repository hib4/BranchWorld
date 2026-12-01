package id.branchworld.renderer.scene.life

import de.fabmax.kool.math.MutableMat4f
import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.scene.InstanceLayouts
import de.fabmax.kool.scene.Mesh
import de.fabmax.kool.scene.MeshInstanceList
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.addColorMesh
import de.fabmax.kool.util.Color
import id.branchworld.renderer.geometry.drawnAsSapling
import id.branchworld.renderer.geometry.forageTuft
import id.branchworld.renderer.geometry.forageTufts
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.renderer.geometry.sapling
import id.branchworld.renderer.geometry.showsTufts
import id.branchworld.renderer.geometry.wornGround
import id.branchworld.renderer.scene.ClayShader
import id.branchworld.renderer.scene.ClayShaders
import id.branchworld.renderer.scene.addSurface
import id.branchworld.renderer.scene.cellPosition
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.projection.ForagePose
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.cos
import kotlin.math.sin

internal class ForageMeshes(
    scene: Scene,
    private val terrain: TerrainMap,
    springs: List<GroundPoint>,
    wildlife: Boolean,
    private val shaping: Boolean,
    clay: ClayShaders,
) {
    private val instanced = clay.make(instances = ClayShader.Instances.Matrix)
    private val meshes = ForageKind.entries.associateWith { kind ->
        scene.addColorMesh("$kind forage", instances = MeshInstanceList(InstanceLayouts.ModelMat)) {
            generate { addSurface(forageTuft(kind, wildlife)) }
            shader = instanced
        }
    }
    private val saplings = scene.addColorMesh(
        "Planted saplings",
        instances = MeshInstanceList(InstanceLayouts.ModelMat),
    ) {
        generate { addSurface(sapling()) }
        shader = instanced
    }
    private val worn = scene.addColorMesh("Worn ground", instances = MeshInstanceList(InstanceLayouts.ModelMat)) {
        generate { addSurface(wornGround()) }
        shader = instanced
    }
    private var previous: List<ForagePose>? = null
    private var previousTick: Long? = null
    private var previousBranch: Int? = null
    private var sprouting = emptySet<Int>()
    private var plantedAt = 0f
    private val previousGroups = mutableMapOf<Mesh<*>, List<ForagePose>>()

    init {
        if (terrain.watershed == null) {
            scene.addColorMesh("Freshwater springs") {
                generate {
                    for (spring in springs) {
                        val point = cellPosition(spring.x, spring.z, spring.elevationTwice)
                        val count = 11
                        fun edge(index: Int, size: Float): Vec3f {
                            val angle = index * 0.57119864f
                            val radius = size * (0.84f + ((spring.x * 83 + index * 7) and 7) / 24f)
                            val x = point.x + cos(angle) * radius * 1.2f
                            val z = point.z + sin(angle) * radius * 0.86f
                            return Vec3f(x, terrain.heightAt(x, z) + 0.017f, z)
                        }
                        color = Color(0.13f, 0.37f, 0.35f)
                        val pool = vertex(Vec3f(point.x, point.y + 0.020f, point.z), Vec3f.Y_AXIS)
                        color = Color(0.29f, 0.56f, 0.48f)
                        val wet = List(count) { vertex(edge(it, 0.108f), Vec3f.Y_AXIS) }
                        color = Color(0.35f, 0.38f, 0.26f)
                        val stones = List(count) { vertex(edge(it, 0.157f), Vec3f.Y_AXIS) }
                        repeat(count) { i ->
                            val next = (i + 1) % count
                            addTriIndices(pool, wet[next], wet[i])
                            addTriIndices(wet[i], wet[next], stones[next])
                            addTriIndices(wet[i], stones[next], stones[i])
                        }
                    }
                }
                shader = clay.make(haze = false)
            }
        }
    }

    fun show(world: WorldRenderProjection, seconds: Float, reducedMotion: Boolean) {
        val patches = world.forage
        val update = patches != previous
        val movedHistory = previousBranch != world.branchId || world.tick < (previousTick ?: 0L)
        if (movedHistory || reducedMotion) sprouting = emptySet()
        if (update) {
            val prior = previous
            val animated = shaping && !reducedMotion && !movedHistory && world.interpolateCreatures
            if (animated && prior != null) {
                val found = patches.filter { patch -> patch.planted && prior.none { it.id == patch.id } }
                if (found.isNotEmpty()) {
                    sprouting = found.mapTo(mutableSetOf(), ForagePose::id)
                    plantedAt = seconds
                }
            }
            worn.show(patches.filter { it.worn && !it.planted })
        }
        if (update || sprouting.isNotEmpty() || previousGrowth < 1f) {
            val progress = if (sprouting.isEmpty()) 1f else ((seconds - plantedAt) / 0.35f).coerceIn(0f, 1f)
            // Sown grass rises with the same sprouting as a planted tree, so both are redrawn while anything grows.
            for ((kind, mesh) in meshes) {
                mesh.show(
                    patches.filter { it.kind == kind && it.showsTufts },
                    progress,
                )
            }
            saplings.show(patches.filter { it.drawnAsSapling }, progress)
            previousGrowth = progress
            if (progress == 1f) sprouting = emptySet()
        }
        previous = patches
        previousTick = world.tick
        previousBranch = world.branchId
    }

    private var previousGrowth = 1f

    private fun Mesh<*>.show(visible: List<ForagePose>, growth: Float = 1f) {
        // Unchanged patches are redrawn only while one of them is still rising from the ground.
        val settled = (growth == 1f && previousGrowth == 1f) || visible.none { it.id in sprouting }
        if (previousGroups.put(this, visible) == visible && settled) {
            return
        }
        isVisible = visible.isNotEmpty()
        if (visible.isEmpty()) return
        val transform = MutableMat4f()
        val tufted = this != worn && this != saplings
        val count = if (tufted) visible.sumOf { forageTufts(it).size } else visible.size
        addInstances<InstanceLayouts.ModelMat>(count, clear = true) { buffer ->
            for (patch in visible) {
                val location = patch.ground
                val point = cellPosition(location.x, location.z, location.elevationTwice)
                val rise = if (patch.id in sprouting) 1f - 0.70f * (1f - growth) * (1f - growth) else 1f
                if (tufted) {
                    // A patch shows as many tufts as its biomass allows (see forageTufts), on the drawn ground.
                    for (tuft in forageTufts(patch)) {
                        val x = point.x + tuft.dx
                        val z = point.z + tuft.dz
                        transform.setIdentity().translate(
                            Vec3f(x, terrain.heightAt(x, z), z),
                        ).scale(Vec3f(1f, tuft.height * rise, 1f))
                        buffer.put { set(it.modelMat, transform) }
                    }
                    continue
                }
                val height = when {
                    this == worn -> 1f
                    !patch.planted -> patch.biomassTier / 4f
                    shaping -> 0.22f + patch.biomassTier * 0.25f
                    else -> 0.6f + patch.biomassTier * 0.13f
                }
                // Plants stand on the drawn ground, which the display relief may ease a little from the cell's height.
                val ground = Vec3f(point.x, terrain.heightAt(point.x, point.z), point.z)
                transform.setIdentity().translate(ground).scale(Vec3f(1f, height * rise, 1f))
                buffer.put { set(it.modelMat, transform) }
            }
        }
    }
}
