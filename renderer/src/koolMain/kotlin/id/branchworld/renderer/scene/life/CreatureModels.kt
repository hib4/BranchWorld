package id.branchworld.renderer.scene.life

import de.fabmax.kool.math.MutableMat4f
import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.scene.InstanceLayouts
import de.fabmax.kool.scene.Mesh
import de.fabmax.kool.scene.MeshInstanceList
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.addColorMesh
import id.branchworld.renderer.creature.CritterDesign
import id.branchworld.renderer.creature.critterDesign
import id.branchworld.renderer.creature.matrices
import id.branchworld.renderer.creature.pose
import id.branchworld.renderer.geometry.Mat4
import id.branchworld.renderer.geometry.pitchQuaternion
import id.branchworld.renderer.geometry.quaternionProduct
import id.branchworld.renderer.geometry.yawQuaternion
import id.branchworld.renderer.motion.CreatureMotion
import id.branchworld.renderer.motion.CreaturePacing
import id.branchworld.renderer.motion.villageGround
import id.branchworld.renderer.motion.villageScale
import id.branchworld.renderer.scene.ClayShader
import id.branchworld.renderer.scene.ClayShaders
import id.branchworld.renderer.scene.addSurface
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The animals, drawn from the shared rounded rigs ([critterDesign]): one instanced clay mesh per body part of each
 * species, so a whole island of animals costs a few dozen draws. The shared motion and pose decide every part.
 */
internal class CreatureModels(scene: Scene, private val terrain: TerrainMap, clay: ClayShaders) {
    private val active = mutableMapOf<Long, Body>()
    private val unused = mutableMapOf<Species, MutableList<Body>>()
    private val pacing = CreaturePacing()
    private val clock = TimeSource.Monotonic.markNow()
    private var lastFrame: TimeMark? = null
    private val shader = clay.make(instances = ClayShader.Instances.Matrix)
    private val species = Species.entries.associateWith { kind ->
        val design = critterDesign(kind)
        SpeciesParts(
            design,
            design.nodes.mapIndexed { index, node ->
                scene.addColorMesh("$kind part $index", instances = MeshInstanceList(InstanceLayouts.ModelMat)) {
                    generate { addSurface(node.mesh) }
                    shader = this@CreatureModels.shader
                    isFrustumChecked = false
                }
            },
        )
    }
    private val scratch = MutableMat4f()

    /** Every part is built in shared code, so the animals are ready at once. */
    val ready get() = true

    /** Where a creature is drawn right now, for rings and markers that follow it. */
    fun shownAt(id: Long): Vec3f? = active[id]?.motion?.shown()?.let { Vec3f(it.x, it.y, it.z) }

    fun show(world: WorldRenderProjection, reducedMotion: Boolean = false) {
        val now = TimeSource.Monotonic.markNow()
        val dt = (lastFrame?.elapsedNow()?.inWholeMicroseconds ?: 0L).coerceIn(0L, 100_000L) / 1_000_000f
        lastFrame = now
        val continuous = pacing.frame(world, reducedMotion, clock.elapsedNow().inWholeNanoseconds, dt)
        if (continuous != null) retarget(world, continuous, reducedMotion)
        val rate = pacing.rate
        for (body in active.values) body.motion.animate(dt, rate, reducedMotion)
        draw()
    }

    private fun retarget(world: WorldRenderProjection, continuous: Boolean, reducedMotion: Boolean) {
        val village = villageGround(world)
        val arrivals = world.life?.arrivals.orEmpty()
        val speciesById = world.creatures.associate { it.id to it.species }
        val iterator = active.iterator()
        while (iterator.hasNext()) {
            val (id, body) = iterator.next()
            if (speciesById[id] == body.species) continue
            unused.getOrPut(body.species, ::mutableListOf).add(body)
            iterator.remove()
        }
        for (pose in world.creatures) {
            val previous = active[pose.id]
            val body = active.getOrPut(pose.id) {
                unused[pose.species]?.removeLastOrNull() ?: Body(pose.species, CreatureMotion(pose.species, terrain))
            }
            body.motion.retarget(
                world.tick,
                pose,
                continuous && previous != null,
                reducedMotion,
                villageScale(pose, village),
                dropIn = previous == null && pose.id in arrivals && !reducedMotion,
            )
        }
    }

    /** Poses every animal in shared code and hands each part's matrices to its instanced mesh. */
    private fun draw() {
        val bySpecies = active.values.groupBy { it.species }
        for ((kind, parts) in species) {
            val bodies = bySpecies[kind].orEmpty()
            val posed = bodies.map { body ->
                val m = body.motion
                val q = quaternionProduct(yawQuaternion(m.yaw), pitchQuaternion(m.lean))
                val root = Mat4.trs(m.x, m.y, m.z, q[0], q[1], q[2], q[3], m.scale, m.scale, m.scale)
                parts.design.matrices(root, parts.design.pose(m.look()))
            }
            parts.meshes.forEachIndexed { index, mesh ->
                mesh.addInstances<InstanceLayouts.ModelMat>(posed.size, clear = true) { buffer ->
                    for (matrices in posed) {
                        scratch.set(matrices[index].m)
                        buffer.put { set(it.modelMat, scratch) }
                    }
                }
            }
        }
    }

    private class SpeciesParts(val design: CritterDesign, val meshes: List<Mesh<*>>)

    private class Body(val species: Species, val motion: CreatureMotion)
}
