package id.branchworld.renderer.camera

import id.branchworld.renderer.geometry.CELL_SIZE
import id.branchworld.renderer.geometry.OPEN_SEA_RADIUS
import id.branchworld.renderer.geometry.cellPosition
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.terrain.IslandLandscape
import id.branchworld.simulation.terrain.LandmarkKind
import id.branchworld.simulation.terrain.PropKind
import id.branchworld.simulation.terrain.TerrainGrid
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

internal data class PreviewCamera(
    val yaw: Float = 0.62f,
    val pitch: Float = 0.70f,
    val distance: Float = 8.05f,
    val targetX: Float = 0f,
    val targetZ: Float = 0f,
    val targetY: Float = 0.31f,
    /** How far from the island's centre the view may pan: about its half-width. */
    val bound: Float = 5f,
    /** The farthest the view may pull back. */
    val farthest: Float = 18f,
) {
    fun toward(target: PreviewCamera, fraction: Float): PreviewCamera {
        fun mix(start: Float, end: Float) = start + (end - start) * fraction
        val turn = (((target.yaw - yaw + TAU / 2f) % TAU + TAU) % TAU) - TAU / 2f
        return PreviewCamera(
            yaw = yaw + turn * fraction,
            pitch = mix(pitch, target.pitch),
            distance = mix(distance, target.distance),
            targetX = mix(targetX, target.targetX),
            targetZ = mix(targetZ, target.targetZ),
            targetY = mix(targetY, target.targetY),
            bound = target.bound,
            farthest = target.farthest,
        )
    }

    fun orbit(dx: Float, dy: Float): PreviewCamera = copy(
        yaw = (yaw - dx * ORBIT_YAW) % TAU,
        pitch = (pitch + dy * ORBIT_PITCH).coerceIn(0.17f, 1.35f),
    )

    fun pan(dx: Float, dy: Float): PreviewCamera {
        val right = dx * distance
        val forward = dy * distance
        return copy(
            targetX = (targetX - right * cos(yaw) - forward * sin(yaw)).coerceIn(-bound, bound),
            targetZ = (targetZ + right * sin(yaw) - forward * cos(yaw)).coerceIn(-bound, bound),
        )
    }

    fun zoom(factor: Float): PreviewCamera = if (factor.isFinite() && factor > 0f) {
        copy(distance = (distance / factor).coerceIn(NEAREST_VIEW, farthest))
    } else {
        this
    }
}

/** Pan and zoom limits for [terrain]: a larger island may be panned across and seen whole from farther back. */
internal fun TerrainMap?.viewLimits(): Pair<Float, Float> =
    if (this != null && grid == TerrainGrid.LARGE) 10f to 32f else 5f to 18f

internal fun heroCamera(aspect: Float, opening: Boolean, terrain: TerrainMap? = null): PreviewCamera {
    val watershed = terrain?.watershed
    val (bound, farthest) = terrain.viewLimits()
    // A larger island is framed from a little farther back, so it still fills and runs past the frame.
    val reach = if (bound > 6f) LARGE_ISLAND_REACH else 1f
    val camera = if (watershed == null) {
        PreviewCamera(bound = bound, farthest = farthest)
    } else {
        val basin = watershed.landmarks.first { it.kind == LandmarkKind.Basin }
        val yaw = when (watershed.landscape) {
            IslandLandscape.Valley -> 0.39f
            IslandLandscape.Tarn -> 0.80f
            IslandLandscape.Marsh -> 0.54f
        }
        PreviewCamera(
            yaw = yaw,
            pitch = 0.80f,
            distance = 8.8f * reach,
            targetX = basin.x * CELL_SIZE * 0.49f,
            targetZ = basin.z * CELL_SIZE * 0.26f,
            targetY = 0.28f,
            bound = bound,
            farthest = farthest,
        )
    }
    val narrow = aspect < 0.83f
    val distance = camera.distance + if (narrow) ((0.83f - aspect) * 8f).coerceAtMost(3f) * reach else 0f
    if (!opening) return camera.copy(distance = distance)
    return if (aspect > 1.3f) {
        // Leave a little water under the tray while keeping the shore inside the opening frame, and look a little
        // lower so the sea's curved horizon and the sky show along the top.
        camera.copy(
            pitch = OPENING_PITCH,
            distance = distance + reach * if (aspect >= 2.0f) {
                3.4f
            } else if (aspect >= 1.9f) {
                2.3f
            } else {
                1.8f
            },
            targetX = camera.targetX - 0.9f * cos(camera.yaw),
            targetZ = camera.targetZ + 0.9f * sin(camera.yaw),
        )
    } else {
        val reveal = ((0.90f - aspect) * 9f).coerceIn(0.6f, 4.2f) * reach
        camera.copy(
            distance = distance + reveal,
            targetX = camera.targetX + 0.60f * sin(camera.yaw),
            targetZ = camera.targetZ + 0.60f * cos(camera.yaw),
        )
    }
}

/** The nearest the view may come. */
internal const val NEAREST_VIEW = 3f

/** Radians the camera turns for a drag across the whole view: sideways, then up and down. */
internal const val ORBIT_YAW = 4f
internal const val ORBIT_PITCH = 3f

/** The title's pitch on wide screens: low enough to show the curved horizon and the sky above the island. */
private const val OPENING_PITCH = 0.64f

/** The camera's near and far planes, and how far out the sky is drawn between them. */
internal data class ClipRange(val near: Float, val far: Float) {
    val sky: Float get() = far * 0.92f
}

/**
 * Clip planes for a camera [distance] units from its target: far enough to reach the open sea's horizon, and a near
 * plane that keeps depth precise at every zoom. Every backend uses these.
 */
internal fun clipRangeFor(distance: Float) =
    ClipRange(near = maxOf(0.1f, distance * 0.01f), far = distance + OPEN_SEA_RADIUS + CLIP_MARGIN)

/** Room past the open sea's edge, so its far rim never touches the far plane. */
private const val CLIP_MARGIN = 20f

/** How much farther back a large island is framed than a classic one. */
private const val LARGE_ISLAND_REACH = 1.3f

/** Pick an initial viewing angle when a creature is framed. Regular orbit takes over afterward. */
internal fun creatureViewYaw(terrain: TerrainMap, animal: CreaturePose, camera: PreviewCamera): Float {
    val ground = animal.ground
    val point = cellPosition(ground.x, ground.z, ground.elevationTwice)
    val eyeLine = point.y + 0.19f
    val incline = tan(camera.pitch)
    val face = when (animal.heading) {
        CreatureHeading.PositiveZ -> 0f
        CreatureHeading.PositiveX -> TAU / 4f
        CreatureHeading.NegativeZ -> TAU / 2f
        CreatureHeading.NegativeX -> -TAU / 4f
        CreatureHeading.PositiveXPositiveZ -> TAU / 8f
        CreatureHeading.NegativeXPositiveZ -> -TAU / 8f
        CreatureHeading.PositiveXNegativeZ -> TAU * 3f / 8f
        CreatureHeading.NegativeXNegativeZ -> -TAU * 3f / 8f
    }
    fun penalty(offset: Float): Float {
        val yaw = camera.yaw + offset
        val dx = sin(yaw)
        val dz = cos(yaw)
        var weight = abs(offset) * 0.29f + (1f - cos(yaw - face - 0.37f)) * 0.13f
        for (index in 0..<terrain.propCount) {
            val prop = terrain.prop(index)
            if (prop.kind != PropKind.Pine) continue
            val x = (prop.x + 0.5f) * CELL_SIZE
            val z = (prop.z + 0.5f) * CELL_SIZE
            val along = (x - point.x) * dx + (z - point.z) * dz
            if (along !in 0.07f..2.75f) continue
            val cross = abs((x - point.x) * dz - (z - point.z) * dx)
            val scale = prop.scalePercent / 100f
            val height = eyeLine + along * incline - terrain.heightAt(x, z)
            val crown = (if (animal.intent == null) 0.25f else 0.34f) * scale
            if (height in 0f..(1.03f * scale) && cross < crown) {
                weight += 1.5f + (1f - cross / crown)
            }
        }
        for (step in 1..6) {
            val along = step * 0.26f
            val groundHeight = terrain.heightAt(point.x + dx * along, point.z + dz * along)
            if (groundHeight > eyeLine + along * incline) weight += 1.8f
        }
        return weight
    }
    return camera.yaw + creatureViewOffsets.minBy(::penalty)
}

private val creatureViewOffsets = floatArrayOf(0f, -0.55f, 0.55f, -1.10f, 1.10f, -1.75f, 1.75f, -2.4f, 2.4f)

private const val TAU = 6.2831855f
