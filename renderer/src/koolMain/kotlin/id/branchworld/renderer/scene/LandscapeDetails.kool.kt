package id.branchworld.renderer.scene

import de.fabmax.kool.scene.Mesh
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.addColorMesh
import id.branchworld.renderer.geometry.canopyShade
import id.branchworld.renderer.geometry.meadowBlades
import id.branchworld.renderer.geometry.meadowFlowers
import id.branchworld.renderer.geometry.mushrooms
import id.branchworld.renderer.geometry.weatheredStones
import id.branchworld.simulation.terrain.TerrainMap

/** Small decorative forms use only the recorded geography and never affect creature paths. */
internal fun Scene.addLandscapeDetails(terrain: TerrainMap, wind: ClayShader, clay: ClayShaders): Mesh<*> {
    addColorMesh("Stones, flowers and toadstools") {
        generate {
            addSurface(terrain.weatheredStones())
            addSurface(terrain.meadowFlowers())
            addSurface(terrain.mushrooms())
        }
        shader = clay.make()
    }
    addColorMesh("Canopy shade") {
        generate { addSurface(terrain.canopyShade()) }
        shader = translucentSurface()
    }
    return addColorMesh("Wind in the meadow") {
        generate { addSurface(terrain.meadowBlades()) }
        shader = wind
    }
}
