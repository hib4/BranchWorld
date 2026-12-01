package id.branchworld.renderer.stage

import id.branchworld.renderer.WorldStage
import id.branchworld.renderer.geometry.SurfaceMesh

/** Hands out stage ids for meshes, materials, textures and entities. Ids are never reused within a scene. */
internal class StageIds {
    private var next = 1
    fun take() = next++
    fun reset() {
        next = 1
    }
}

/** Uploads shared mesh arrays (and optional uvs) to the stage as [mesh]. */
internal fun WorldStage.define(mesh: Int, surface: SurfaceMesh, texCoords: FloatArray = FloatArray(0)) = defineMesh(
    mesh,
    surface.positions.data(),
    surface.normals.data(),
    surface.colors.data(),
    texCoords.data(),
    surface.indices.data(),
)
