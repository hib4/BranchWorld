package id.branchworld.renderer.scene

import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.math.Vec4f
import de.fabmax.kool.math.deg
import de.fabmax.kool.pipeline.ClearColorFill
import de.fabmax.kool.scene.Light
import de.fabmax.kool.scene.Node
import de.fabmax.kool.scene.PerspectiveCamera
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.addColorMesh
import de.fabmax.kool.util.Color
import id.branchworld.game.platform.DevLog
import id.branchworld.renderer.camera.PreviewCamera
import id.branchworld.renderer.camera.VIEW_FOV_Y_DEGREES
import id.branchworld.renderer.camera.clipRangeFor
import id.branchworld.renderer.lighting.CoastalLight
import id.branchworld.renderer.lighting.atmosphere
import id.branchworld.renderer.lighting.clay
import id.branchworld.renderer.lighting.coastalLight
import id.branchworld.simulation.terrain.TerrainMap

/**
 * The fixed island: terrain, sea, rivers and reeds, fine grass and the rain veil, with the materials that light and
 * weather adjust every frame. [compact] scenes (phones and the browser) draw fewer reeds and raindrops.
 */
internal class IslandScene(terrain: TerrainMap, private val compact: Boolean) {
    val water = CoastalWater()
    val inland = terrain.watershed?.let { InlandWater() }

    /** Every clay material in the scene; details make theirs here so light and wind reach them all. */
    val clay = ClayShaders()

    /** Grass blades and reeds, bending in the wind. */
    val wind = clay.make(sway = ClayShader.Sway.Blade, twoSided = true)
    private val ground = clay.make()

    var light = coastalLight(null, false)
        private set
    val fineGrass: Node
    val rain: Node

    val scene = Scene("Island ${terrain.key.seed}").apply {
        mainRenderPass.clearColor = ClearColorFill(Color(0.18f, 0.41f, 0.47f))
        camera.setClipRange(0.1f, clipRangeFor(PreviewCamera().distance).far)
        (camera as? PerspectiveCamera)?.fovY = VIEW_FOV_Y_DEGREES.deg
        lighting.singleDirectionalLight { setup(Vec3f(-0.55f, -1.4f, -0.9f)) }
        lighting.addDirectionalLight { setup(Vec3f(0.6f, -0.72f, 1f)) }
        onRelease { DevLog.info { "BranchWorldRenderer sceneReleased" } }
    }

    /** The sky, drawn first so everything else lies in front of it. */
    val sky = SkyDome(scene)

    init {
        show(light)
        scene.addIsland(terrain, water, ground)
        if (inland != null) {
            scene.addInlandWater(terrain, inland)
            scene.addReedBanks(terrain, wind, compact = compact)
        }
        fineGrass = scene.addLandscapeDetails(terrain, wind, clay)
        rain = scene.addRain()
    }

    /** Lights the island for [next]: sun and fill, water and meadow tint, the sky and the air over land and sea. */
    fun show(next: CoastalLight) {
        light = next
        (scene.lighting.lights[0] as Light.Directional).setup(
            next.direction.kool(),
        ).setColor(next.lightColor.kool(), next.strength)
        scene.lighting.lights[1].setColor(next.fillColor.kool(), next.fill)
        val air = next.atmosphere
        water.apply {
            this.air.show(air)
            atmosphere = Vec4f(next.sun, next.twilight, if (next.rain) 1f else 0f, 0f)
        }
        inland?.apply {
            this.air.show(air)
            atmosphere = Vec4f(next.sun, next.twilight, if (next.rain) 1f else 0f, 0f)
        }
        sky.shader.show(air)
        clay.show(next.clay, air)
        scene.mainRenderPass.clearColor = ClearColorFill(next.haze.kool())
    }

    /** Places the camera at [eye] looking at [target] [distance] units away, with the sky and clip planes to match. */
    fun look(eye: Vec3f, target: Vec3f, distance: Float) {
        val range = clipRangeFor(distance)
        scene.camera.setClipRange(range.near, range.far)
        scene.camera.lookAt.set(target)
        scene.camera.position.set(eye)
        sky.follow(eye, range.sky)
    }

    private fun Scene.addRain() = addColorMesh("Light rain") {
        isVisible = false
        generate {
            color = Color(0.71f, 0.83f, 0.95f, 0.22f)
            repeat(if (compact) 136 else 196) { index ->
                // Repeat the same field vertically so moving it by one layer loops cleanly.
                val x = ((index * 83) % 521) / 43f - 6f
                val z = ((index * 197) % 491) / 41f - 6f
                val height = ((index * 13) % 37) / 37f * 1.7f
                for (layer in 0..3) {
                    val y = height + layer * 1.7f
                    val a = vertex(Vec3f(x, y, z), Vec3f.Z_AXIS)
                    val b = vertex(Vec3f(x + 0.014f, y, z), Vec3f.Z_AXIS)
                    val c = vertex(Vec3f(x + 0.047f, y + 0.19f, z + 0.018f), Vec3f.Z_AXIS)
                    addTriIndices(a, b, c)
                }
            }
        }
        shader = translucentSurface()
    }
}
