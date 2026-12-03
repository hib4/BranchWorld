package id.branchworld.renderer.scene

import de.fabmax.kool.math.Vec2f
import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.math.Vec4f
import de.fabmax.kool.modules.ksl.KslShader
import de.fabmax.kool.modules.ksl.blocks.cameraData
import de.fabmax.kool.modules.ksl.blocks.modelMatrix
import de.fabmax.kool.modules.ksl.lang.*
import de.fabmax.kool.pipeline.BlendMode
import de.fabmax.kool.pipeline.CullMethod
import de.fabmax.kool.scene.InstanceLayouts
import de.fabmax.kool.scene.VertexLayouts
import de.fabmax.kool.scene.vertexAttrib
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.lighting.Atmosphere
import id.branchworld.renderer.lighting.CLAY_RIM_POWER
import id.branchworld.renderer.lighting.CLAY_SHOULDER
import id.branchworld.renderer.lighting.CLAY_WRAP
import id.branchworld.renderer.lighting.ClayLight

/**
 * The matte clay material every solid thing in the world uses on Kool: vertex colours under the shared [ClayLight]
 * (see its formula), written straight to the display like the water shaders. [instances] reads per-instance model
 * matrices (and colours), [sway] bends crowns or blades in the wind by the vertex alpha, and [haze] veils far land with
 * the air ([Atmosphere.aerial]). The open sea's far rim curves down to the horizon ([bendToHorizon]).
 */
internal class ClayShader(
    instances: Instances = Instances.None,
    sway: Sway = Sway.None,
    haze: Boolean = true,
    translucent: Boolean = false,
    twoSided: Boolean = false,
) : KslShader("Clay") {
    enum class Instances { None, Matrix, MatrixColor }

    /** What the vertex alpha does: nothing, a tree crown's sway, or a grass blade's bend. */
    enum class Sway { None, Crown, Blade }

    private var toSun by uniform3f("uClayToSun")
    private var sun by uniform3f("uClaySun")
    private var toFill by uniform3f("uClayToFill")
    private var fill by uniform3f("uClayFill")
    private var sky by uniform3f("uClaySky")
    private var ground by uniform3f("uClayGround")
    private var rim by uniform4f("uClayRim")
    private val air = if (haze) AirBinding(this) else null

    /** Time and amplitude of the wind for [Sway]. */
    var wind by uniform2f("uClayWind", Vec2f.ZERO)

    init {
        if (twoSided) pipelineConfig = pipelineConfig.copy(cullMethod = CullMethod.NO_CULLING)
        if (translucent) pipelineConfig = pipelineConfig.copy(blendMode = BlendMode.BLEND_PREMULTIPLIED_ALPHA)
        program.apply {
            val camera = cameraData()
            val model = modelMatrix()
            val world = interStageFloat3("clayWorld")
            val normal = interStageFloat3("clayNormal")
            val paint = interStageFloat4("clayPaint")
            val breeze = uniformFloat2("uClayWind")
            val sunward = uniformFloat3("uClayToSun")
            val sunlight = uniformFloat3("uClaySun")
            val fillward = uniformFloat3("uClayToFill")
            val filllight = uniformFloat3("uClayFill")
            val skylight = uniformFloat3("uClaySky")
            val bounce = uniformFloat3("uClayGround")
            val rimlight = uniformFloat4("uClayRim")
            val air = if (haze) AirUniforms(this) else null
            vertexStage {
                main {
                    val local = vertexAttrib(VertexLayouts.Position.position)
                    val raw = vertexAttrib(VertexLayouts.Color.color)
                    val matrix = if (instances == Instances.None) {
                        mat4Var(model.matrix)
                    } else {
                        mat4Var(model.matrix * instanceAttribMat4(InstanceLayouts.ModelMat.modelMat.name))
                    }
                    val color = if (instances == Instances.MatrixColor) {
                        val tint = instanceAttribFloat4(InstanceLayouts.Color.color.name)
                        float4Var(float4Value(raw.rgb * tint.rgb, raw.a * tint.a))
                    } else {
                        float4Var(raw)
                    }
                    val placed = float3Var((matrix * float4Value(local, 1f.const)).xyz)
                    val position = when (sway) {
                        Sway.None -> placed

                        Sway.Crown -> {
                            val phase = placed.x * 0.92f.const + placed.z * 0.75f.const + breeze.x * 1.53f.const
                            val shift = float1Var(sin(phase) * color.a * breeze.y)
                            float3Var(placed + float3Value(shift, 0f.const, shift * 0.38f.const))
                        }

                        Sway.Blade -> {
                            val phase = placed.x * 2.96f.const + placed.z * 3.81f.const + breeze.x * 1.5f.const
                            val bend = float1Var(sin(phase) * color.a * breeze.y)
                            float3Var(placed + float3Value(bend, 0f.const, bend * 0.54f.const))
                        }
                    }
                    val flatNormal =
                        normalize((matrix * float4Value(vertexAttrib(VertexLayouts.Normal.normal), 0f.const)).xyz)
                    val bent = bendToHorizon(position, flatNormal)
                    world.input set bent.position
                    normal.input set checkNotNull(bent.normal)
                    paint.input set if (sway == Sway.None) color else float4Value(color.rgb, 1f.const)
                    outPosition set camera.viewProjMat * float4Value(bent.position, 1f.const)
                }
            }
            fragmentStage {
                main {
                    val n = float3Var(normalize(normal.output))
                    val up = n.y * 0.5f.const + 0.5f.const
                    val wrap = clamp(
                        (dot(n, sunward) + CLAY_WRAP.const) / (1f + CLAY_WRAP).const,
                        0f.const,
                        1f.const,
                    )
                    val lit = float3Var(
                        mix(bounce, skylight, up) + sunlight * wrap + filllight * max(dot(n, fillward), 0f.const),
                    )
                    val toEye = normalize(camera.position - world.output)
                    val edge = float1Var(1f.const - clamp(dot(n, toEye), 0f.const, 1f.const))
                    val rimAmount = pow(edge, CLAY_RIM_POWER.const) * rimlight.a
                    val base = paint.output.rgb
                    val surface = float3Var(base * lit + rimlight.rgb * rimAmount * (base * 0.5f.const + 0.5f.const))
                    val shaded = if (air != null) float3Var(aerial(surface, world.output, camera, air)) else surface
                    // The soft shoulder: values above CLAY_SHOULDER ease toward 1 (ClayLight.shoulder).
                    val room = 1f - CLAY_SHOULDER
                    val knee = float3Var(
                        max(shaded - float3Value(CLAY_SHOULDER, CLAY_SHOULDER, CLAY_SHOULDER), float3Value(0f, 0f, 0f)),
                    )
                    val eased = shaded - knee + (float3Value(1f, 1f, 1f) - exp(knee * (-1f / room).const)) * room.const
                    if (translucent) {
                        colorOutput(eased * paint.output.a, paint.output.a)
                    } else {
                        colorOutput(eased, 1f.const)
                    }
                }
            }
        }
    }

    /** Lights this material for [light], under the [atmosphere]. */
    fun show(light: ClayLight, atmosphere: Atmosphere) {
        toSun = light.sunDirection.toward()
        toFill = light.fillDirection.toward()
        sun = Vec3f(light.sun.r, light.sun.g, light.sun.b)
        fill = Vec3f(light.fill.r, light.fill.g, light.fill.b)
        sky = Vec3f(light.sky.r, light.sky.g, light.sky.b)
        ground = Vec3f(light.ground.r, light.ground.g, light.ground.b)
        rim = Vec4f(light.rim.r, light.rim.g, light.rim.b, light.rim.a)
        air?.show(atmosphere)
    }
}

private fun Point3.toward() = (this * -1f).norm().let { Vec3f(it.x, it.y, it.z) }

/**
 * Every clay material in one island scene, so a change of light or wind reaches them all. Details ask it for their
 * materials instead of building lit shaders of their own.
 */
internal class ClayShaders {
    private val all = mutableListOf<ClayShader>()
    private var light: Pair<ClayLight, Atmosphere>? = null
    private var crownWind = Vec2f.ZERO
    private var bladeWind = Vec2f.ZERO
    private val crowns = mutableListOf<ClayShader>()
    private val blades = mutableListOf<ClayShader>()

    fun make(
        instances: ClayShader.Instances = ClayShader.Instances.None,
        sway: ClayShader.Sway = ClayShader.Sway.None,
        haze: Boolean = true,
        translucent: Boolean = false,
        twoSided: Boolean = false,
    ): ClayShader = ClayShader(instances, sway, haze, translucent, twoSided).also { shader ->
        all += shader
        light?.let { (clay, air) -> shader.show(clay, air) }
        when (sway) {
            ClayShader.Sway.Crown -> crowns += shader.also { it.wind = crownWind }
            ClayShader.Sway.Blade -> blades += shader.also { it.wind = bladeWind }
            ClayShader.Sway.None -> Unit
        }
    }

    fun show(next: ClayLight, atmosphere: Atmosphere) {
        light = next to atmosphere
        for (shader in all) shader.show(next, atmosphere)
    }

    /** The wind at [time]: [crown] amplitude for tree crowns, [blade] for grass and reeds. */
    fun wind(time: Float, crown: Float, blade: Float) {
        crownWind = Vec2f(time, crown)
        bladeWind = Vec2f(time, blade)
        for (shader in crowns) shader.wind = crownWind
        for (shader in blades) shader.wind = bladeWind
    }
}
