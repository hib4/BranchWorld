package id.branchworld.renderer.scene

import de.fabmax.kool.math.Vec4f
import de.fabmax.kool.modules.ksl.KslShader
import de.fabmax.kool.modules.ksl.blocks.cameraData
import de.fabmax.kool.modules.ksl.lang.*
import de.fabmax.kool.pipeline.CullMethod
import de.fabmax.kool.scene.VertexLayouts
import de.fabmax.kool.scene.vertexAttrib

/** Packs shore depth into the vertex alpha. The water itself is an opaque surface. */
internal class CoastalWater : KslShader("Coastal water") {
    var time by uniform1f("uCoastTime")
    var atmosphere by uniform4f("uCoastAtmosphere", Vec4f(0.96f, 0f, 0f, 0f))
    val air = AirBinding(this)

    init {
        program.apply {
            // Retain named intermediate values. Kool 0.19 can duplicate declarations
            // when its expression pass hoists shared fragment expressions.
            optimizeExpressions = false
            val camera = cameraData()
            val world = interStageFloat3("coastPosition")
            val ground = interStageFloat4("coastGround")
            val weather = uniformFloat4("uCoastAtmosphere")
            val clock = uniformFloat1("uCoastTime")
            val sky = AirUniforms(this)
            val drawn = interStageFloat3("coastDrawn")
            vertexStage {
                main {
                    val position = vertexAttrib(VertexLayouts.Position.position)
                    val bent = bendToHorizon(position)
                    world.input set position
                    drawn.input set bent.position
                    ground.input set vertexAttrib(VertexLayouts.Color.color)
                    outPosition set camera.viewProjMat * float4Value(bent.position, 1f.const)
                }
            }
            fragmentStage {
                main {
                    val p = world.output
                    val shore = ground.output.a
                    val overcast = weather.z
                    val light = weather.x
                    val dusk = weather.y
                    val distance = float1Var(distance(camera.position, drawn.output), "coastDistance")
                    val line = float1Var(
                        sin(
                            p.z * 18f.const + p.x * 8.3f.const + clock * 1.55f.const +
                                sin(p.x * 5.7f.const - p.z * 2.1f.const + clock * 0.41f.const) * 1.29f.const,
                        ),
                        "wave",
                    )
                    val crossWave =
                        float1Var(sin(p.x * 12.1f.const - p.z * 8.7f.const - clock * 0.89f.const), "crossWave")
                    val detail = float1Var(1f.const - smoothStep(7f.const, 20f.const, distance), "waveDetail")
                    val swell = sin(p.x * 2.6f.const + p.z * 3.4f.const + clock * 0.89f.const)
                    val brush = swell * 0.011f.const + (line + crossWave) * 0.008f.const * detail
                    val lowLight = ground.output.rgb * float3Value(0.52f, 0.60f, 0.78f)
                    val water = float3Var(mix(lowLight, ground.output.rgb, light), "baseWater")
                    val color = float3Var(mix(water, water * float3Value(0.78f, 0.87f, 0.96f), overcast))
                    val ripple = float1Var(
                        smoothStep(0.53f.const, 0.96f.const, line) *
                            smoothStep(-0.16f.const, 0.88f.const, crossWave),
                        "ripple",
                    )
                    // A crisp white rim of foam where the water meets the shore, its lace edge rolling in and out.
                    val rim =
                        smoothStep(0.8f.const, 0.85f.const, shore) *
                            (1f.const - smoothStep(0.97f.const, 1f.const, shore))
                    val wash = sin(shore * 38f.const - clock * 1.72f.const + swell * 0.89f.const)
                    val lace = float1Var(smoothStep(-0.1f.const, 0.3f.const, wash) * 0.4f.const + 0.55f.const, "lace")
                    val nearShore =
                        float1Var(0.35f.const + 0.65f.const * smoothStep(0.3f.const, 0.8f.const, shore), "nearShore")
                    color += float3Value(0.85f, 0.97f, 1f) * (brush + ripple * 0.03f.const * detail) * nearShore
                    // Sparkles where wave crests cross, brighter in sunshine.
                    val sparkle = smoothStep(0.86f.const, 0.97f.const, line) *
                        smoothStep(0.3f.const, 0.95f.const, crossWave) * detail
                    color += float3Value(1f, 1f, 1f) * sparkle * 0.2f.const * light * nearShore
                    color set mix(color, float3Value(0.97f, 0.99f, 1f), rim * lace * (0.6f.const + 0.4f.const * light))
                    // Grazing views catch a soft reflection of the sky at the horizon.
                    val eye = float3Var(normalize(drawn.output - camera.position), "coastEye")
                    val up = horizonUp(drawn.output)
                    val facing = float1Var(dot(eye, up), "coastFacing")
                    val graze = float1Var(1f.const - abs(facing), "graze")
                    val sheen = graze * graze * graze * 0.3f.const
                    val mirrored = float3Var(eye - up * (facing * 2f.const), "coastMirror")
                    color set mix(color, horizonColor(mirrored, sky) * (0.75f.const + 0.25f.const * light), sheen)
                    val sunPath = smoothStep(0.51f.const, 0.91f.const, dot(eye, float3Value(-0.64f, -0.24f, -0.71f)))
                    val duskReflection =
                        (0.030f.const + ripple * 0.086f.const) * dusk * sunPath * detail * (1f.const - overcast)
                    color += float3Value(0.97f, 0.50f, 0.28f) * duskReflection
                    val rainGrid = float2Var(p.xz * 4.7f.const, "rainGrid")
                    val tile = float2Var(floor(rainGrid), "rainTile")
                    val phase = float1Var(
                        fract(sin(dot(tile, float2Value(43.12f, 75.54f))) * 4376.19f.const + clock * 1.62f.const),
                        "ringPhase",
                    )
                    val drift = sin(dot(tile, float2Value(27.89f, 18.44f))) * 0.13f.const
                    val ring = abs(
                        length(fract(rainGrid) - float2Value(0.5f.const + drift, 0.5f.const - drift)) -
                            phase * 0.39f.const,
                    )
                    val splash = (1f.const - smoothStep(0.009f.const, 0.032f.const, ring)) * (1f.const - phase)
                    color += float3Value(0.55f, 0.74f, 0.78f) * (splash * overcast * detail * 0.13f.const)
                    colorOutput(aerial(color, drawn.output, camera, sky, sea = true), 1f.const)
                }
            }
        }
    }
}
