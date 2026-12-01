package id.branchworld.renderer.scene.life

import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.scene.Node
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.addColorMesh
import de.fabmax.kool.util.releaseDelayed
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.renderer.geometry.SurfaceMesh
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.renderer.geometry.placementPeg
import id.branchworld.renderer.geometry.selectionRing
import id.branchworld.renderer.geometry.warrensAndDens
import id.branchworld.renderer.scene.ClayShaders
import id.branchworld.renderer.scene.addSurface
import id.branchworld.renderer.scene.cellPosition
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.projection.LifePose
import id.branchworld.simulation.projection.PlaceTool
import id.branchworld.simulation.projection.PlacementPreview
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.sin

/**
 * Rules v12 presentation: where the player's tool would act, the creature they picked out, and the warrens and dens
 * the animals made. Everything here is cosmetic and drawn from the read-only projection.
 */
internal class LifeDetails(private val scene: Scene, private val terrain: TerrainMap, private val clay: ClayShaders) {
    private val plain = clay.make(haze = false)
    private val valid = scene.addShape(
        "Placement ghost",
        placementPeg(Rgba(0.33f, 0.66f, 0.27f), Rgba(0.98f, 0.95f, 0.84f)),
    )
    private val invalid = scene.addShape(
        "Placement refused",
        placementPeg(Rgba(0.82f, 0.29f, 0.2f), Rgba(0.99f, 0.88f, 0.82f)),
    )
    private val selection = scene.addShape("Picked creature", selectionRing())
    private var homes: Node? = null
    private var shownHomes: Pair<List<GroundPoint>, List<GroundPoint>>? = null

    fun show(placement: PlacementPreview?, selected: Vec3f?, life: LifePose?, seconds: Float, reducedMotion: Boolean) {
        val bob = if (reducedMotion) 0f else sin(seconds * 4.2f) * 0.012f
        valid.isVisible = placement?.valid == true
        invalid.isVisible = placement != null && !placement.valid
        if (placement != null) {
            val p = cellPosition(placement.ground.x, placement.ground.z, placement.ground.elevationTwice)
            val y = terrain.heightAt(p.x, p.z).coerceAtLeast(0f)
            val marker = if (placement.valid) valid else invalid
            // Plants mark a smaller patch than animals.
            val size = if (placement.tool == PlaceTool.Tree || placement.tool == PlaceTool.Meadow) 0.8f else 1f
            marker.transform.setIdentity().translate(p.x, y - 0.01f + bob, p.z).scale(size)
        }
        selection.isVisible = selected != null
        if (selected != null) {
            selection.transform.setIdentity().translate(selected.x, selected.y - 0.01f, selected.z)
                .rotate(de.fabmax.kool.math.AngleF((seconds * 0.6f) % 6.2831855f), Vec3f.Y_AXIS)
        }
        val warrens = life?.warrens.orEmpty()
        val dens = life?.packs?.map { it.den }.orEmpty()
        if (shownHomes != warrens to dens) {
            homes?.let {
                scene.removeNode(it)
                it.releaseDelayed(2)
            }
            homes = if (warrens.isEmpty() && dens.isEmpty()) {
                null
            } else {
                scene.addColorMesh("Warrens and dens") {
                    generate { addSurface(warrensAndDens(terrain, warrens, dens)) }
                    shader = clay.make()
                }
            }
            shownHomes = warrens to dens
        }
    }

    /** One shared shape the interface moves about: the placement peg or the ring under a picked creature. */
    private fun Scene.addShape(name: String, mesh: SurfaceMesh): Node = addColorMesh(name) {
        generate { addSurface(mesh) }
        shader = plain
        isFrustumChecked = false
        isVisible = false
    }
}
