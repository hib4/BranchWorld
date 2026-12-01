package id.branchworld.renderer.lighting

import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba

/**
 * The matte "clay" light every solid thing in the world is shaded with, on every backend: a soft sun that wraps past the
 * terminator so shadow sides stay coloured, a sky-to-ground ambient, a cool fill, and a faint warm rim on silhouettes.
 * Colours are display colours with each light's strength already applied, so a palette colour under a clear midday
 * sun reads as itself. Kool (`ClayShader`) and Metal (`clay()` in `WorldShaders.metal`) evaluate the same formula:
 *
 * ```
 * light = mix(ground, sky, n.y / 2 + 1/2) + sun · wrap(n · toSun) + fill · max(n · toFill, 0)
 * color = base · light + rim · (1 − n · toEye)^RIM_POWER · (1/2 + base / 2)
 * color = shoulder(mix(color, haze, smoothstep(9, 26, distance) · haze.a))
 * ```
 */
internal data class ClayLight(
    val sun: Rgba,
    val sunDirection: Point3,
    val fill: Rgba,
    val fillDirection: Point3,
    val sky: Rgba,
    val ground: Rgba,
    /** Rim colour; alpha is its strength. */
    val rim: Rgba,
    /** Land haze toward the sky's colour; alpha is how much of it the far land takes. */
    val haze: Rgba,
) {
    /** The colour a [base] surface with unit [normal] takes, seen from [toEye], before haze: the shared formula. */
    fun shade(base: Rgba, normal: Point3, toEye: Point3): Rgba {
        val n = normal.norm()
        val up = n.y * 0.5f + 0.5f
        val toSun = (sunDirection * -1f).norm()
        val toFill = (fillDirection * -1f).norm()
        val wrap = (((n dot toSun) + CLAY_WRAP) / (1f + CLAY_WRAP)).coerceIn(0f, 1f)
        val fillAmount = (n dot toFill).coerceAtLeast(0f)
        val facing = (n dot toEye.norm()).coerceIn(0f, 1f)
        val rimAmount = rimFalloff(1f - facing) * rim.a
        fun channel(b: Float, g: Float, s: Float, sn: Float, f: Float, r: Float): Float {
            val light = g + (s - g) * up + sn * wrap + f * fillAmount
            return shoulder(b * light + r * rimAmount * (0.5f + b * 0.5f))
        }
        return Rgba(
            channel(base.r, ground.r, sky.r, sun.r, fill.r, rim.r),
            channel(base.g, ground.g, sky.g, sun.g, fill.g, rim.g),
            channel(base.b, ground.b, sky.b, sun.b, fill.b, rim.b),
            base.a,
        )
    }
}

/** How far the sun's light wraps past the terminator: 0 is plain Lambert, larger keeps shadow sides softer. */
internal const val CLAY_WRAP = 0.6f

/** How tightly the rim hugs a silhouette. */
internal const val CLAY_RIM_POWER = 3f

/** Above this a channel rolls off softly toward 1 instead of clipping, so sunlit pastels never burn out. */
internal const val CLAY_SHOULDER = 0.8f

private fun rimFalloff(edge: Float) = edge * edge * edge

/** Keeps values under [CLAY_SHOULDER] exact and eases brighter ones toward 1. */
internal fun shoulder(value: Float): Float {
    val knee = (value - CLAY_SHOULDER).coerceAtLeast(0f)
    val room = 1f - CLAY_SHOULDER
    return value - knee + room * (1f - kotlin.math.exp(-knee / room))
}

/** The clay light for the shown weather and time of day. */
internal val CoastalLight.clay: ClayLight get() {
    val day = sun.coerceIn(0f, 1f)
    val clearSky = CLAY_NIGHT_SKY.mix(CLAY_DAY_SKY, day).mix(CLAY_DUSK_SKY, twilight * 0.7f)
    val sky = when {
        storm -> CLAY_STORM_SKY.mix(clearSky, 0.25f)
        rain -> CLAY_RAIN_SKY.mix(clearSky, 0.3f)
        else -> clearSky
    }
    val ground = CLAY_NIGHT_GROUND.mix(CLAY_DAY_GROUND, day).mix(CLAY_DUSK_GROUND, twilight * 0.6f)
    val sunScale = strength * CLAY_SUN_SCALE
    val fillScale = fill * CLAY_FILL_SCALE
    val rimStrength = (0.10f + 0.12f * day + 0.18f * twilight) * if (rain) 0.5f else 1f
    val hazeAmount = if (rain || storm) 0.62f else 0.42f
    return ClayLight(
        sun = Rgba(lightColor.r * sunScale, lightColor.g * sunScale, lightColor.b * sunScale),
        sunDirection = direction,
        fill = Rgba(fillColor.r * fillScale, fillColor.g * fillScale, fillColor.b * fillScale),
        fillDirection = FILL_DIRECTION,
        sky = sky,
        ground = ground,
        rim = lightColor.mix(Rgba(1f, 0.9f, 0.78f), 0.5f).copy(a = rimStrength),
        haze = haze.copy(a = hazeAmount),
    )
}

/** The cool fill's direction, from the side opposite the sun. */
internal val FILL_DIRECTION = Point3(0.6f, -0.72f, 1f)

private const val CLAY_SUN_SCALE = 0.74f
private const val CLAY_FILL_SCALE = 0.2f
private val CLAY_DAY_SKY = Rgba(0.42f, 0.47f, 0.54f)
private val CLAY_DUSK_SKY = Rgba(0.50f, 0.44f, 0.56f)
private val CLAY_NIGHT_SKY = Rgba(0.22f, 0.27f, 0.42f)
private val CLAY_RAIN_SKY = Rgba(0.50f, 0.55f, 0.60f)
private val CLAY_STORM_SKY = Rgba(0.36f, 0.40f, 0.48f)
private val CLAY_DAY_GROUND = Rgba(0.40f, 0.36f, 0.30f)
private val CLAY_DUSK_GROUND = Rgba(0.44f, 0.34f, 0.32f)
private val CLAY_NIGHT_GROUND = Rgba(0.16f, 0.17f, 0.24f)
