package id.branchworld.renderer.scene.life

import de.fabmax.kool.math.AngleF
import de.fabmax.kool.math.MutableMat4f
import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.modules.ksl.KslUnlitShader
import de.fabmax.kool.scene.InstanceLayouts
import de.fabmax.kool.scene.MeshInstanceList
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.addColorMesh
import id.branchworld.renderer.geometry.PlacedSign
import id.branchworld.renderer.geometry.SignKind
import id.branchworld.renderer.geometry.thoughtSign
import id.branchworld.renderer.scene.addSurface

/**
 * Small signs over animals doing something worth noticing (see `placeSigns`): one instanced, unlit mesh per kind of
 * sign, so they read in any light. Presentation only.
 */
internal class ThoughtSignMeshes(scene: Scene) {
    private val meshes = SignKind.entries.associateWith { kind ->
        scene.addColorMesh("$kind sign", instances = MeshInstanceList(InstanceLayouts.ModelMat)) {
            generate { addSurface(thoughtSign(kind)) }
            shader = KslUnlitShader {
                vertices { instancedModelMatrix() }
                color { vertexColor() }
            }
            isFrustumChecked = false
            isVisible = false
        }
    }
    private val transform = MutableMat4f()

    fun show(signs: List<PlacedSign>) {
        for ((kind, mesh) in meshes) {
            val mine = signs.filter { it.kind == kind }
            mesh.isVisible = mine.isNotEmpty()
            if (mine.isEmpty()) continue
            mesh.addInstances<InstanceLayouts.ModelMat>(mine.size, clear = true) { buffer ->
                for (sign in mine) {
                    transform.setIdentity().translate(
                        sign.x,
                        sign.y,
                        sign.z,
                    ).rotate(AngleF(sign.yaw), Vec3f.Y_AXIS).scale(sign.scale)
                    buffer.put { set(it.modelMat, transform) }
                }
            }
        }
    }
}
