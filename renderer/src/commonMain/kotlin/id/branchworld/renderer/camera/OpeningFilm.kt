package id.branchworld.renderer.camera

import id.branchworld.renderer.geometry.CELL_SIZE
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.renderer.lighting.CoastalLight
import id.branchworld.simulation.projection.OpeningShot
import id.branchworld.simulation.terrain.LandmarkKind
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.atan2
import kotlin.math.sqrt

// The opening film's camera and light: where each shot travels and how the dawn warms into the title's day. Plain
// Kotlin shared by every backend, so Kool and RealityKit film the same island the same way. Presentation only.

/** The light the title rests in, which the film ends on: the same clear day the title has always shown. */
internal val TITLE_DAY = CoastalLight(sun = 0.96f, twilight = 0f, rain = false)

/**
 * Where the camera is [progress] (0–1) through [shot] for a view of [aspect] over [terrain]. [framed] is how the
 * creature the film found would be framed, when it found one; the life shot ends on it.
 */
internal fun openingPose(
    shot: OpeningShot.Shot,
    progress: Float,
    aspect: Float,
    terrain: TerrainMap?,
    framed: PreviewCamera? = null,
): PreviewCamera {
    val home = heroCamera(aspect, opening = true, terrain = terrain)
    val t = progress.coerceIn(0f, 1f)
    return when (shot) {
        OpeningShot.Shot.Sea -> seaPose(home, t)
        OpeningShot.Shot.Life -> lifePose(home, t, terrain, framed)
        OpeningShot.Shot.Branches -> branchesPose(home, t)
        OpeningShot.Shot.Home -> home
    }
}

/** How long a shot takes to ease out of wherever the camera was when it began, in seconds. */
internal fun openingBlendSeconds(shot: OpeningShot): Float = when (shot.shot) {
    // The film opens on the sea under a dissolve: the first shot is already there.
    OpeningShot.Shot.Sea -> 0f

    // A long, sweeping turn from the sunward sea to the river.
    OpeningShot.Shot.Life -> 3.0f

    OpeningShot.Shot.Branches -> 2.2f

    // The last shot spends nearly all its time settling, so it lands exactly on the title's view.
    OpeningShot.Shot.Home -> shot.seconds * 0.9f
}

/**
 * The camera [blend] of the way from [from] into a shot's [path]. A shot that climbs takes its height first, so the
 * camera lifts clear of the trees beside a creature before it pulls back from it, instead of backing through them.
 */
internal fun openingBlend(from: PreviewCamera, path: PreviewCamera, blend: Float): PreviewCamera {
    val travelled = from.toward(path, blend)
    if (path.pitch <= from.pitch) return travelled
    val rise = 1f - (1f - blend) * (1f - blend) * (1f - blend)
    return travelled.copy(pitch = from.pitch + (path.pitch - from.pitch) * rise)
}

/** The light [progress] through [shot]: from a lilac dawn over the sea to the title's clear day. */
internal fun shotLight(shot: OpeningShot.Shot, progress: Float): CoastalLight {
    val t = progress.coerceIn(0f, 1f)
    val (from, to) = when (shot) {
        OpeningShot.Shot.Sea -> DAWN to EARLY_MORNING
        OpeningShot.Shot.Life -> EARLY_MORNING to MORNING
        OpeningShot.Shot.Branches -> MORNING to TITLE_DAY
        OpeningShot.Shot.Home -> TITLE_DAY to TITLE_DAY
    }
    return from.blend(to, t)
}

/** Mixes the sun and twilight of two clear-sky lights. */
internal fun CoastalLight.blend(to: CoastalLight, fraction: Float) = CoastalLight(
    sun = sun + (to.sun - sun) * fraction,
    twilight = twilight + (to.twilight - twilight) * fraction,
    rain = false,
)

/** An ease that starts and ends at rest. */
internal fun smoothstep(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Far out at sea, low over the water and looking toward the low dawn sun, so the island stands against the warm glow
 * of the horizon; drifting in, and turning a little away from the sun as the light comes up.
 */
private fun seaPose(home: PreviewCamera, t: Float): PreviewCamera {
    val ease = smoothstep(t * 0.85f + 0.15f) // already moving as the dissolve lifts
    val sunward = dawnSunYaw()
    val start = home.copy(
        yaw = sunward + 0.18f,
        pitch = 0.12f,
        distance = home.distance * 3.0f,
        targetY = 1.0f,
    )
    val end = home.copy(
        yaw = sunward + 0.42f,
        pitch = 0.22f,
        distance = home.distance * 1.7f,
        targetY = 0.6f,
    )
    return start.toward(end, ease)
}

/** The yaw that faces the camera into the dawn sun, so its glow lies behind what the camera looks at. */
private fun dawnSunYaw(): Float {
    val toSun = DAWN.direction * -1f
    return atan2(toSun.x, toSun.z) + TURN / 2
}

/**
 * Down the river from its headwaters toward the basin, looking downstream, then onto the creature the film found.
 * Without a watershed or a creature, it drifts over the island's middle instead.
 */
private fun lifePose(home: PreviewCamera, t: Float, terrain: TerrainMap?, framed: PreviewCamera?): PreviewCamera {
    val landmarks = terrain?.watershed?.landmarks.orEmpty()
    val head = landmarks.firstOrNull { it.kind == LandmarkKind.Headwaters }
    val basin = landmarks.firstOrNull { it.kind == LandmarkKind.Basin }
    val river = if (terrain != null && head != null && basin != null) {
        val fromX = (head.x + 0.5f) * CELL_SIZE
        val fromZ = (head.z + 0.5f) * CELL_SIZE
        val toX = (basin.x + 0.5f) * CELL_SIZE
        val toZ = (basin.z + 0.5f) * CELL_SIZE
        val glide = smoothstep(t / LIFE_GLIDE)
        val x = fromX + (toX - fromX) * glide
        val z = fromZ + (toZ - fromZ) * glide
        val length = sqrt((toX - fromX) * (toX - fromX) + (toZ - fromZ) * (toZ - fromZ))
        // The eye sits upstream of the target, so the view runs down the valley with the water.
        val yaw = if (length > 0.01f) atan2(fromX - toX, fromZ - toZ) else home.yaw
        home.copy(
            yaw = yaw + 0.35f,
            pitch = 0.52f - 0.10f * glide,
            distance = 6.2f - 1.4f * glide,
            targetX = x.coerceIn(-home.bound, home.bound),
            targetZ = z.coerceIn(-home.bound, home.bound),
            targetY = terrain.heightAt(x, z) + 0.15f,
        )
    } else {
        home.copy(yaw = home.yaw + 0.3f * t, pitch = 0.5f, distance = home.distance * 0.6f)
    }
    if (framed == null) return river
    // A wider frame than the inspector's, so the creature is seen in its place with the land beyond it; never so low
    // that the camera, rising afterwards, passes through the pines around it.
    val creature = framed.copy(distance = framed.distance * 1.4f, pitch = framed.pitch.coerceIn(0.52f, 0.78f))
    return river.toward(creature, smoothstep((t - LIFE_GLIDE * 0.8f) / (1f - LIFE_GLIDE * 0.8f)))
}

/** Rising off the land to see the whole island, turning slowly round it. */
private fun branchesPose(home: PreviewCamera, t: Float): PreviewCamera {
    val ease = smoothstep(t)
    return home.copy(
        yaw = home.yaw + 0.95f - 0.55f * ease,
        pitch = 0.98f + 0.10f * ease,
        distance = home.distance * (1.15f + 0.08f * ease),
    )
}

/** The share of the life shot spent travelling down the river before it turns to the creature. */
private const val LIFE_GLIDE = 0.55f

private val DAWN = CoastalLight(sun = 0.62f, twilight = 1f, rain = false)
private val EARLY_MORNING = CoastalLight(sun = 0.76f, twilight = 0.62f, rain = false)
private val MORNING = CoastalLight(sun = 0.88f, twilight = 0.18f, rain = false)

private const val TURN = 6.2831855f
