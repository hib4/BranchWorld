package id.branchworld.renderer.scene

import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.math.Vec4f
import de.fabmax.kool.modules.ksl.KslShader
import de.fabmax.kool.modules.ksl.blocks.cameraData
import de.fabmax.kool.modules.ksl.blocks.modelMatrix
import de.fabmax.kool.modules.ksl.lang.*
import de.fabmax.kool.pipeline.CullMethod
import de.fabmax.kool.pipeline.PipelineConfig
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.scene.VertexLayouts
import de.fabmax.kool.scene.addColorMesh
import de.fabmax.kool.scene.vertexAttrib
import id.branchworld.renderer.lighting.Atmosphere
import id.branchworld.renderer.lighting.SKY_SPAN

/**
 * The sky over the island: a sphere that travels with the eye, just inside the far plane, painted by
 * [Atmosphere.sky]. Its brightest band hugs the sea's true curved horizon in every direction, so the far sea melts
 * into it with no seam.
 */
internal class SkyDome(scene: Scene) {
    val shader = SkyShader()
    private val dome = scene.addColorMesh("Sky") {
        isFrustumChecked = false
        generate {
            icoSphere {
                steps = 3
                radius = 1f
            }
        }
        shader = this@SkyDome.shader
    }

    /** Centres the sky on the [eye], [radius] units out. */
    fun follow(eye: Vec3f, radius: Float) {
        dome.transform.setIdentity().translate(eye).scale(radius)
    }
}

internal class SkyShader :
    KslShader(
        KslProgram("Sky"),
        PipelineConfig(cullMethod = CullMethod.NO_CULLING, isWriteDepth = false),
    ) {
    private var zenith by uniform4f("uSkyZenith")
    private val air = AirBinding(this)

    fun show(atmosphere: Atmosphere) {
        zenith = Vec4f(atmosphere.zenith.r, atmosphere.zenith.g, atmosphere.zenith.b, 1f)
        air.show(atmosphere)
    }

    init {
        program.apply {
            optimizeExpressions = false
            val camera = cameraData()
            val model = modelMatrix()
            val world = interStageFloat3("skyPoint")
            val sky = AirUniforms(this)
            val top = uniformFloat4("uSkyZenith")
            vertexStage {
                main {
                    val placed = model.matrix * float4Value(vertexAttrib(VertexLayouts.Position.position), 1f.const)
                    world.input set placed.xyz
                    outPosition set camera.viewProjMat * placed
                }
            }
            fragmentStage {
                main {
                    val dir = float3Var(normalize(world.output - camera.position), "skyDir")
                    val above = float1Var(
                        asin(clamp(dir.y, -1f.const, 1f.const)) + horizonDip(camera.position, dir),
                        "skyAbove",
                    )
                    val t = float1Var(clamp(above / SKY_SPAN.const, 0f.const, 1f.const), "skyT")
                    colorOutput(mix(horizonColor(dir, sky), top.rgb, t * (2f.const - t)), 1f.const)
                }
            }
        }
    }
}
