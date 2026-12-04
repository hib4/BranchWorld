package id.branchworld.renderer.lighting

import id.branchworld.renderer.geometry.HorizonBend
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.renderer.geometry.SEA_LEVEL
import id.branchworld.renderer.geometry.WorldPalette
import id.branchworld.renderer.geometry.length
import id.branchworld.renderer.geometry.times
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow

/**
 * The air over the island and its sea: the sky behind them and the haze over distant land and water. Both read one
 * [horizonColor], so the sea melts into the sky at the curved horizon with no seam. The sky runs from [horizon] at the
 * sea's true horizon ([HorizonBend.horizonDip]) up to [zenith]. Far land and sea veil by one rule, so an island on the
 * horizon stands in its own sea ([seaMist]). Kool (`SkyDome`, `HorizonBend.kool.kt`) and Metal
 * (`skySurface`, `aerial` in `WorldShaders.metal`) evaluate the same formulas as [sky] and [aerial].
 */
internal data class Atmosphere(
    val zenith: Rgba,
    val horizon: Rgba,
    /** Light scattered around the sun's direction; alpha is its strength. */
    val glow: Rgba,
    /** Unit vector toward the sun. */
    val toSun: Point3,
    /** Over this length of air a view takes about two thirds of the haze. */
    val thickness: Float,
) {
    /** The colour of the air along [dir] at the horizon: the haze plus light scattered toward the sun. */
    fun horizonColor(dir: Point3): Rgba {
        val glowAmount = sunScatter(dir dot toSun) * glow.a
        return Rgba(
            horizon.r + glow.r * glowAmount,
            horizon.g + glow.g * glowAmount,
            horizon.b + glow.b * glowAmount,
        )
    }

    /** The sky seen from [eye] along the unit [dir], above the sea's horizon in that direction. */
    fun sky(eye: Point3, dir: Point3): Rgba {
        val aboveHorizon = asin(dir.y.coerceIn(-1f, 1f)) + HorizonBend.horizonDip(eye, dir.x, dir.z)
        return horizonColor(dir).mix(Rgba(zenith.r, zenith.g, zenith.b), skyLift(aboveHorizon))
    }

    /**
     * [color] of a drawn [point] seen from [eye], veiled by the air between them. Every surface, land, plants, rocks,
     * rivers and sea alike, takes the same air, so a far island and the sea round it veil together.
     */
    fun aerial(color: Rgba, eye: Point3, point: Point3): Rgba {
        val toPoint = point - eye
        val distance = toPoint.length()
        if (distance <= 0f) return color
        return color.mix(horizonColor(toPoint * (1f / distance)), hazeAt(eye, point))
    }

    /** How much of the air's colour a drawn [point] seen from [eye] takes, from 0 (clear) to 1. */
    fun hazeAt(eye: Point3, point: Point3): Float {
        if (!AIR_HAZE) return 0f
        val toPoint = point - eye
        val distance = toPoint.length()
        if (distance <= 0f) return 0f
        val air = airAmount(distance, toPoint * (1f / distance), HorizonBend.surfaceNormal(point), thickness)
        return 1f - (1f - air) * (1f - seaMist(eye, point))
    }
}

/**
 * The thin mist lying on the sea near its horizon over a drawn [point] seen from [eye] (E-G9). It is read at the
 * point's foot, the sea directly under it, so the open sea melts into the sky at its horizon, land at the waterline
 * takes exactly the mist of the water beside it, and the mist thins with height so far islands rise out of it.
 */
internal fun seaMist(eye: Point3, point: Point3): Float {
    val flat = HorizonBend.unbend(point)
    val foot = HorizonBend.bend(Point3(flat.x, SEA_LEVEL, flat.z))
    val toFoot = foot - eye
    val distance = toFoot.length()
    if (distance <= 0f) return 0f
    val dir = toFoot * (1f / distance)
    // A foot hidden behind the curve of the sea lies past the horizon: it takes the horizon's full mist.
    val hidden = ((eye - foot) dot HorizonBend.surfaceNormal(foot)) <= 0f
    val belowHorizon = if (hidden) 0f else -asin(dir.y.coerceIn(-1f, 1f)) - HorizonBend.horizonDip(eye, dir.x, dir.z)
    return horizonMelt(distance, belowHorizon) * exp(-max(flat.y - SEA_LEVEL, 0f) / AIR_MIST_HEIGHT)
}

/** The atmosphere for the shown weather and time of day. */
internal val CoastalLight.atmosphere: Atmosphere get() {
    val day = sun.coerceIn(0f, 1f)
    val clearZenith = WorldPalette.SKY_ZENITH_NIGHT.mix(WorldPalette.SKY_ZENITH, day)
        .mix(WorldPalette.SKY_ZENITH_DUSK, twilight * 0.7f)
    val zenith = when {
        storm -> haze.mix(WorldPalette.SKY_ZENITH_RAIN, 0.35f) * 0.86f
        rain || dryStorm -> WorldPalette.SKY_ZENITH_RAIN.mix(haze, 0.3f)
        else -> clearZenith
    }
    val glowStrength = when {
        rain || storm -> 0.06f
        else -> (0.16f + 0.62f * twilight) * (0.35f + 0.65f * day)
    }
    return Atmosphere(
        zenith = zenith,
        horizon = haze,
        glow = lightColor.copy(a = glowStrength),
        toSun = (direction * -1f).norm(),
        thickness = when {
            storm -> AIR_THICKNESS_STORM
            rain -> AIR_THICKNESS_RAIN
            else -> AIR_THICKNESS
        },
    )
}

/** How much haze a point [distance] away along [dir] takes, where [normal] is the ground's outward normal there. */
internal fun airAmount(distance: Float, dir: Point3, normal: Point3, thickness: Float): Float {
    val facing = (-(dir dot normal)).coerceIn(AIR_MIN_FACING, 1f)
    val path = minOf(distance, AIR_SHELL / facing)
    return 1f - exp(-max(path - AIR_CLEAR, 0f) / thickness)
}

/**
 * How far the open sea seen [belowHorizon] radians under its horizon, [distance] away, has melted into the sky: fully
 * at the horizon, so the sea meets the sky in a soft line, and not at all [AIR_HORIZON_BAND] below it (E-G8).
 */
internal fun horizonMelt(distance: Float, belowHorizon: Float): Float =
    (1f - smoothStep(0f, AIR_HORIZON_BAND, abs(belowHorizon))) *
        smoothStep(AIR_CLEAR, AIR_CLEAR + AIR_GRAZE_REACH, distance)

/** Light scattered toward the eye by air between it and the sun, for the cosine between the view and the sun. */
internal fun sunScatter(cosine: Float): Float {
    val toward = max(cosine, 0f)
    return 0.6f * toward.pow(SUN_HALO) + 0.4f * toward.pow(SUN_CORE)
}

/** How far up the sky has turned from the horizon colour to the zenith, [angle] radians above the horizon. */
internal fun skyLift(angle: Float): Float {
    val t = (angle / SKY_SPAN).coerceIn(0f, 1f)
    return t * (2f - t)
}

internal fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Whether far land and sea take any haze at all (on by default, the E-G8 air). Off, every surface keeps its own
 * colours and the sky still shows; Metal mirrors it as `AirHaze`.
 */
internal const val AIR_HAZE = true

/**
 * Air thinner than this many units in front of the eye stays clear: the whole island and its nearest islets keep
 * their own colours from every camera (E-G8).
 */
internal const val AIR_CLEAR = 18f

/** How tall the hazy layer of air is: a view looking down through it gathers about this much path. */
internal const val AIR_SHELL = 12f

/** Radians below the sea's horizon over which the sea melts into the sky's colour (about 30 pixels, E-G8). */
internal const val AIR_HORIZON_BAND = 0.035f

/**
 * The sea's horizon mist thins to about a third this many units above the water: an islet's shore melts with the sea
 * round it while its hills and pines keep their colours (E-G9).
 */
internal const val AIR_MIST_HEIGHT = 0.35f

/** Facing is never taken below this, so a view along the surface gathers a long but finite path. */
internal const val AIR_MIN_FACING = 0.005f

/**
 * Beyond [AIR_CLEAR], over this many units a view along the horizon takes its full share of air, so the sea at the
 * curved horizon reaches the sky's colour there even when the horizon is close (experiments E-G2, E-G7, E-G8).
 */
internal const val AIR_GRAZE_REACH = 16f

/** Clear air is thin, so far islands stay green (E-G8); rain and storm thicken it so the weather reads. */
internal const val AIR_THICKNESS = 110f
internal const val AIR_THICKNESS_RAIN = 30f
internal const val AIR_THICKNESS_STORM = 22f

/** Radians above the horizon over which the sky turns from the haze to the zenith. */
internal const val SKY_SPAN = 1.15f

/** Exponents of the broad halo and bright core of light around the sun. */
internal const val SUN_HALO = 6f
internal const val SUN_CORE = 48f
