package id.branchworld.renderer.scene

import de.fabmax.kool.math.Vec4f
import de.fabmax.kool.modules.ksl.KslShader
import de.fabmax.kool.modules.ksl.blocks.CameraData
import de.fabmax.kool.modules.ksl.lang.*
import id.branchworld.renderer.geometry.HORIZON_FLAT_CORE
import id.branchworld.renderer.geometry.HORIZON_RADIUS
import id.branchworld.renderer.lighting.AIR_CLEAR
import id.branchworld.renderer.lighting.AIR_GRAZE_REACH
import id.branchworld.renderer.lighting.AIR_HAZE
import id.branchworld.renderer.lighting.AIR_HORIZON_BAND
import id.branchworld.renderer.lighting.AIR_MIN_FACING
import id.branchworld.renderer.lighting.AIR_MIST_HEIGHT
import id.branchworld.renderer.lighting.AIR_SHELL
import id.branchworld.renderer.lighting.Atmosphere
import id.branchworld.renderer.lighting.SUN_CORE
import id.branchworld.renderer.lighting.SUN_HALO

/*
 * The curved far sea on Kool: the vertex stage rolls the open sea beyond the flat island over the horizon (the Kool
 * twin of `HorizonBend`), and the fragment stage veils far surfaces with the air (the twin of `Atmosphere.aerial`).
 * The bend depends on the vertex alone, so every shader bends the same way without a uniform of its own.
 */

/** A flat vertex bent over the horizon: its drawn [position] and its turned [normal] (null when none was asked for). */
internal class BentVertex(val position: KslExprFloat3, val normal: KslExprFloat3?)

/**
 * Bends the flat scene point [flat] (and its unit [normal], if given) as [id.branchworld.renderer.geometry.HorizonBend]
 * does. Within the flat core the angle is zero and the reach is one, so the island is left exactly where it is.
 */
internal fun KslScopeBuilder.bendToHorizon(flat: KslExprFloat3, normal: KslExprFloat3? = null): BentVertex {
    val d = float1Var(max(length(flat.xz), 0.00001f.const))
    val theta = float1Var(max(d - HORIZON_FLAT_CORE.const, 0f.const) / HORIZON_RADIUS.const)
    val s = float1Var(sin(theta))
    val c = float1Var(cos(theta))
    val half = float1Var(sin(theta * 0.5f.const))
    val reach = float1Var((min(d, HORIZON_FLAT_CORE.const) + (HORIZON_RADIUS.const + flat.y) * s) / d)
    val position = float3Var(
        float3Value(
            flat.x * reach,
            flat.y * c - (2f * HORIZON_RADIUS).const * half * half,
            flat.z * reach,
        ),
    )
    val turned = normal?.let { n ->
        val way = float2Var(flat.xz / d)
        val along = float1Var(dot(n.xz, way))
        val shift = float1Var(along * c + n.y * s - along)
        float3Var(float3Value(n.x + way.x * shift, n.y * c - along * s, n.z + way.y * shift))
    }
    return BentVertex(position, turned)
}

/** The ground's outward unit normal under the drawn point [world] ([HorizonBend.surfaceNormal]). */
internal fun KslScopeBuilder.horizonUp(world: KslExprFloat3): KslExprFloat3 {
    val d = float1Var(max(length(world.xz), 0.00001f.const))
    val rim = float3Value(
        world.x / d * HORIZON_FLAT_CORE.const,
        (-HORIZON_RADIUS).const,
        world.z / d * HORIZON_FLAT_CORE.const,
    )
    val onRim = step(HORIZON_FLAT_CORE.const, d)
    return float3Var(normalize(mix(float3Value(0f, 1f, 0f), normalize(world - rim), onRim)))
}

/** How far below the eye's horizontal the sea horizon lies looking along [dir] ([HorizonBend.horizonDip]). */
internal fun KslScopeBuilder.horizonDip(eye: KslExprFloat3, dir: KslExprFloat3): KslExprFloat1 {
    val way = float2Var(normalize(dir.xz + float2Value(0.00001f, 0f)))
    val ahead = float1Var(HORIZON_FLAT_CORE.const - dot(eye.xz, way))
    val drop = float1Var(HORIZON_RADIUS.const + eye.y)
    val toCenter = float1Var(sqrt(ahead * ahead + drop * drop))
    val tangent = asin(clamp(HORIZON_RADIUS.const / toCenter, -1f.const, 1f.const))
    return float1Var(max(atan2(drop, ahead) - tangent, 0f.const))
}

/** The air's uniforms in a program; [AirBinding] sets them from an [Atmosphere]. */
internal class AirUniforms(program: KslProgram) {
    val horizon = program.uniformFloat4("uAirHorizon")
    val glow = program.uniformFloat4("uAirGlow")

    /** Direction toward the sun, and the air's thickness in w. */
    val sun = program.uniformFloat4("uAirSun")
}

/** Sets a shader's [AirUniforms]. */
internal class AirBinding(shader: KslShader) {
    private val horizon = shader.uniform4f("uAirHorizon")
    private val glow = shader.uniform4f("uAirGlow")
    private val sun = shader.uniform4f("uAirSun")

    fun show(air: Atmosphere) {
        horizon.set(Vec4f(air.horizon.r, air.horizon.g, air.horizon.b, 1f))
        glow.set(Vec4f(air.glow.r, air.glow.g, air.glow.b, air.glow.a))
        sun.set(Vec4f(air.toSun.x, air.toSun.y, air.toSun.z, air.thickness))
    }
}

/** The air's colour along the unit [dir] at the horizon ([Atmosphere.horizonColor]). */
internal fun KslScopeBuilder.horizonColor(dir: KslExprFloat3, air: AirUniforms): KslExprFloat3 {
    val toward = float1Var(max(dot(dir, air.sun.xyz), 0f.const))
    val scatter = pow(toward, SUN_HALO.const) * 0.6f.const + pow(toward, SUN_CORE.const) * 0.4f.const
    return air.horizon.rgb + air.glow.rgb * (scatter * air.glow.a)
}

/**
 * [color] of the drawn point [world] veiled by the air between it and the eye ([Atmosphere.aerial]): the air along the
 * view, then the sea's horizon mist read at the point's foot and thinned by its height ([seaMist]). Land, plants and
 * water all take it alike.
 */
internal fun KslScopeBuilder.aerial(
    color: KslExprFloat3,
    world: KslExprFloat3,
    camera: CameraData,
    air: AirUniforms,
): KslExprFloat3 {
    if (!AIR_HAZE) return color
    val toPoint = float3Var(world - camera.position)
    val distance = float1Var(max(length(toPoint), 0.0001f.const))
    val dir = float3Var(toPoint / distance)
    val facing = float1Var(clamp(-dot(dir, horizonUp(world)), AIR_MIN_FACING.const, 1f.const))
    val path = min(distance, AIR_SHELL.const / facing)
    val haze = float1Var(1f.const - exp(-max(path - AIR_CLEAR.const, 0f.const) / air.sun.w))
    val mist = seaMist(world, camera.position)
    return mix(color, horizonColor(dir, air), 1f.const - (1f.const - haze) * (1f.const - mist))
}

/** The sea's horizon mist over the drawn point [world] seen from [eye] ([id.branchworld.renderer.lighting.seaMist]). */
private fun KslScopeBuilder.seaMist(world: KslExprFloat3, eye: KslExprFloat3): KslExprFloat1 {
    // Unbend: the point's height above the sea and its flat distance from the centre (HorizonBend.unbend).
    val d = float1Var(max(length(world.xz), 0.00001f.const))
    val across = float1Var(max(d - HORIZON_FLAT_CORE.const, 0f.const))
    val up = float1Var(world.y + HORIZON_RADIUS.const)
    val altitude = float1Var(sqrt(across * across + up * up) - HORIZON_RADIUS.const)
    val flatReach = float1Var(min(d, HORIZON_FLAT_CORE.const) + atan2(across, up) * HORIZON_RADIUS.const)
    val way = float2Var(world.xz / d)
    val flatFoot = float3Var(float3Value(way.x * flatReach, 0f.const, way.y * flatReach))
    val foot = float3Var(bendToHorizon(flatFoot).position)
    val toFoot = float3Var(foot - eye)
    val distance = float1Var(max(length(toFoot), 0.0001f.const))
    val dir = float3Var(toFoot / distance)
    // A foot hidden behind the curve of the sea lies past the horizon and takes its full mist.
    val hidden = step(dot(eye - foot, horizonUp(foot)), 0f.const)
    val below = float1Var((-asin(clamp(dir.y, (-1f).const, 1f.const)) - horizonDip(eye, dir)) * (1f.const - hidden))
    val melt = (1f.const - smoothStep(0f.const, AIR_HORIZON_BAND.const, abs(below))) *
        smoothStep(AIR_CLEAR.const, (AIR_CLEAR + AIR_GRAZE_REACH).const, distance)
    return float1Var(melt * exp(-max(altitude, 0f.const) / AIR_MIST_HEIGHT.const))
}
