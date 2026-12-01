package id.branchworld.renderer.geometry

import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.projection.CreatureThought
import id.branchworld.simulation.projection.ThoughtKind
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The small signs that float over an animal so the player can read what it is doing from survey height. */
internal enum class SignKind { Alarm, Hunt, Heart, Sleep, Howl }

/** Which sign, if any, an animal's current thought shows. Everyday grazing, walking and resting show none. */
internal fun signFor(thought: CreatureThought?): SignKind? = when (thought?.kind) {
    ThoughtKind.Alarmed, ThoughtKind.Fleeing, ThoughtKind.FleeingFire -> SignKind.Alarm
    ThoughtKind.Chasing, ThoughtKind.Stalking -> SignKind.Hunt
    ThoughtKind.Courting -> SignKind.Heart
    ThoughtKind.Sleeping -> SignKind.Sleep
    ThoughtKind.Howling -> SignKind.Howl
    else -> null
}

/** One sign to draw: where its foot stands, how much to grow it, and its turn (radians about +y) toward the camera. */
internal class PlacedSign(
    val kind: SignKind,
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val yaw: Float,
)

/**
 * The signs to draw this frame, the same on every renderer: animals whose thought shows one, drawn where [at] says
 * they stand, nearest the camera at [eye] first, at most [MAX_SIGNS] and none beyond [MAX_SIGN_DISTANCE]. Signs keep their
 * size up close and grow with distance so they still read from survey height; they bob unless motion is reduced.
 */
internal fun placeSigns(
    creatures: List<CreaturePose>,
    at: (Long) -> Point3?,
    eye: Point3,
    seconds: Float,
    reducedMotion: Boolean,
): List<PlacedSign> {
    class Found(val pose: CreaturePose, val kind: SignKind, val p: Point3, val distance: Float)
    return creatures.mapNotNull { pose ->
        val kind = signFor(pose.thought) ?: return@mapNotNull null
        val p = at(pose.id) ?: return@mapNotNull null
        val dx = p.x - eye.x
        val dy = p.y - eye.y
        val dz = p.z - eye.z
        Found(pose, kind, p, sqrt(dx * dx + dy * dy + dz * dz)).takeIf { it.distance < MAX_SIGN_DISTANCE }
    }.sortedWith(compareBy<Found> { it.distance }.thenBy { it.pose.id }).take(MAX_SIGNS).map { found ->
        val p = found.p
        val bob = if (reducedMotion) 0f else sin(seconds * 3f + (found.pose.id % 7).toFloat()) * 0.012f
        PlacedSign(
            found.kind,
            p.x,
            p.y + found.pose.species.signHeight(found.pose.juvenile) + bob,
            p.z,
            (found.distance / SIGN_READABLE_AT).coerceIn(2f, 8f),
            atan2(eye.x - p.x, eye.z - p.z),
        )
    }
}

internal const val MAX_SIGNS = 24

/** Beyond this the animals are specks and their signs would only be noise. */
private const val MAX_SIGN_DISTANCE = 30f

/** Signs are drawn at least twice their modelled size, and grow with camera distance beyond twice this. */
private const val SIGN_READABLE_AT = 2.5f

/**
 * How high over the ground a sign floats above each kind, in scene units: just over the head of the living-world
 * model, which `CreatureMotion` draws at 1.35 × the species scale and stands about 2.3 of those units tall.
 */
internal fun Species.signHeight(juvenile: Boolean): Float = when (this) {
    Species.Rabbit -> 0.182f
    Species.Fox -> 0.196f
    Species.Wolf -> 0.255f
    Species.Deer -> 0.290f
} * 1.35f * 2.4f * if (juvenile) 0.73f else 1f

/**
 * A sign as a flat shape in the XY plane facing +Z, its foot at the origin and about 0.12 units tall; renderers turn
 * it to face the camera. Alarm: a gold "!". Hunt: a madder chevron pointing down at the hunter. Heart: a rose heart.
 * Sleep: two pale "z". Howl: two cream arcs, like sound rising.
 */
internal fun thoughtSign(kind: SignKind): SurfaceMesh = ShapeBuilder().apply {
    val face = Point3(0f, 0f, 1f)
    // The colour sits a hair in front of its dark rim so the two never flicker.
    var depth = 0f
    fun quad(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        val a = vertex(Point3(x0, y0, depth), face)
        val b = vertex(Point3(x1, y1, depth), face)
        val c = vertex(Point3(x2, y2, depth), face)
        val d = vertex(Point3(x3, y3, depth), face)
        doubleSided(a, b, c)
        doubleSided(a, c, d)
    }
    fun rect(left: Float, bottom: Float, right: Float, top: Float) =
        quad(left, bottom, right, bottom, right, top, left, top)
    fun disc(cx: Float, cy: Float, radius: Float) {
        val centre = vertex(Point3(cx, cy, depth), face)
        val rim = List(14) { i ->
            val angle = i * 2 * PI.toFloat() / 14
            vertex(Point3(cx + cos(angle) * radius, cy + sin(angle) * radius, depth), face)
        }
        for (i in rim.indices) doubleSided(centre, rim[i], rim[(i + 1) % rim.size])
    }
    fun arc(radius: Float, width: Float, cy: Float) {
        val steps = 9
        val points = List(steps + 1) { i ->
            val angle = (0.22f + 0.56f * i / steps) * PI.toFloat()
            Pair(
                vertex(Point3(cos(angle) * radius, cy + sin(angle) * radius, depth), face),
                vertex(Point3(cos(angle) * (radius - width), cy + sin(angle) * (radius - width), depth), face),
            )
        }
        for (i in 0..<steps) {
            val (o0, i0) = points[i]
            val (o1, i1) = points[i + 1]
            doubleSided(o0, o1, i0)
            doubleSided(o1, i1, i0)
        }
    }
    // Each sign is drawn twice: a dark rim, then its colour just inside, so it reads over pale grass and bright water.
    when (kind) {
        SignKind.Alarm -> {
            color = SIGN_EDGE
            depth = 0f
            rect(-0.024f, 0.030f, 0.024f, 0.126f)
            disc(0f, 0.012f, 0.020f)
            color = Rgba(0.98f, 0.78f, 0.22f)
            depth = 0.003f
            rect(-0.015f, 0.038f, 0.015f, 0.118f)
            disc(0f, 0.012f, 0.012f)
        }

        SignKind.Hunt -> {
            color = SIGN_EDGE
            depth = 0f
            quad(-0.070f, 0.110f, -0.040f, 0.120f, 0f, 0.040f, 0f, 0.005f)
            quad(0f, 0.005f, 0f, 0.040f, 0.040f, 0.120f, 0.070f, 0.110f)
            color = Rgba(0.86f, 0.30f, 0.20f)
            depth = 0.003f
            quad(-0.058f, 0.104f, -0.042f, 0.110f, 0f, 0.032f, 0f, 0.016f)
            quad(0f, 0.016f, 0f, 0.032f, 0.042f, 0.110f, 0.058f, 0.104f)
        }

        SignKind.Heart -> {
            color = SIGN_EDGE
            depth = 0f
            disc(-0.028f, 0.086f, 0.034f)
            disc(0.028f, 0.086f, 0.034f)
            quad(-0.060f, 0.078f, 0f, 0f, 0.060f, 0.078f, 0f, 0.090f)
            color = Rgba(0.94f, 0.44f, 0.54f)
            depth = 0.003f
            disc(-0.026f, 0.086f, 0.026f)
            disc(0.026f, 0.086f, 0.026f)
            quad(-0.050f, 0.078f, 0f, 0.014f, 0.050f, 0.078f, 0f, 0.088f)
        }

        SignKind.Sleep -> {
            for ((size, dx, dy) in listOf(Triple(1f, -0.022f, 0f), Triple(0.68f, 0.034f, 0.070f))) {
                fun z(inset: Float) {
                    val w = 0.050f * size
                    val h = 0.050f * size
                    val t = 0.012f * size - inset
                    rect(dx - w / 2 + inset, dy + h - t, dx + w / 2 - inset, dy + h - inset)
                    rect(dx - w / 2 + inset, dy + inset, dx + w / 2 - inset, dy + t)
                    quad(
                        dx + w / 2 - t - inset,
                        dy + h - t,
                        dx + w / 2 - inset,
                        dy + h - t,
                        dx - w / 2 + t + inset,
                        dy + t,
                        dx - w / 2 + inset,
                        dy + t,
                    )
                }
                color = SIGN_EDGE
                depth = 0f
                z(0f)
                color = Rgba(0.84f, 0.90f, 1f)
                depth = 0.003f
                z(0.004f)
            }
        }

        SignKind.Howl -> {
            color = SIGN_EDGE
            depth = 0f
            arc(0.060f, 0.022f, 0f)
            arc(0.100f, 0.022f, 0f)
            color = Rgba(0.98f, 0.94f, 0.80f)
            depth = 0.003f
            arc(0.056f, 0.014f, 0f)
            arc(0.096f, 0.014f, 0f)
        }
    }
}.build()

private val SIGN_EDGE = Rgba(0.22f, 0.15f, 0.10f)
