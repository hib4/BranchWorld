package id.branchworld.renderer.geometry

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The far sea curving down to a horizon. The island and the water near it lie flat, like a diorama on its table; past
 * [HORIZON_FLAT_CORE] units from the island's centre the open sea rolls gently over the rim of a sphere of radius
 * [HORIZON_RADIUS], so the horizon is a soft curve instead of the edge of a map. The simulation and every mesh stay
 * flat; each backend's vertex stage applies [bend] (Kool `HorizonBend.kool.kt`, Metal `horizonPoint` in
 * `WorldShaders.metal`). It depends on the point alone, so no backend needs a uniform for it.
 *
 * A flat point at horizontal distance `d` from the centre, in direction `v`, at height `y`, lies `e = d − F` past the
 * flat core; it is drawn at angle `θ = e / R` round the rim:
 *
 * ```
 * xz = v · (F + (R + y) · sin θ)
 * y  = y · cos θ − 2R · sin²(θ / 2)
 * ```
 *
 * The rim starts level with the core, so the two meet without a crease.
 */
internal object HorizonBend {
    /** Where the flat scene point [p] is drawn. */
    fun bend(p: Point3): Point3 {
        val d = hypot(p.x, p.z)
        val past = d - HORIZON_FLAT_CORE
        if (past <= 0f) return p
        val theta = past / HORIZON_RADIUS
        val reach = (HORIZON_FLAT_CORE + (HORIZON_RADIUS + p.y) * sin(theta)) / d
        val half = sin(theta / 2f)
        return Point3(p.x * reach, p.y * cos(theta) - 2f * HORIZON_RADIUS * half * half, p.z * reach)
    }

    /** The flat scene point drawn at [q]: the inverse of [bend]. */
    fun unbend(q: Point3): Point3 {
        val d = hypot(q.x, q.z)
        val across = d - HORIZON_FLAT_CORE
        if (across <= 0f) return q
        val up = q.y + HORIZON_RADIUS
        val height = hypot(across, up) - HORIZON_RADIUS
        val flat = HORIZON_FLAT_CORE + atan2(across, up) * HORIZON_RADIUS
        return Point3(q.x / d * flat, height, q.z / d * flat)
    }

    /** The unit normal [n] of a surface at the flat point [p], turned as [bend] turns the ground there. */
    fun bendNormal(p: Point3, n: Point3): Point3 {
        val d = hypot(p.x, p.z)
        val past = d - HORIZON_FLAT_CORE
        if (past <= 0f) return n
        val theta = past / HORIZON_RADIUS
        val s = sin(theta)
        val c = cos(theta)
        val ux = p.x / d
        val uz = p.z / d
        val along = n.x * ux + n.z * uz
        val turned = along * c + n.y * s
        return Point3(n.x - ux * along + ux * turned, n.y * c - along * s, n.z - uz * along + uz * turned)
    }

    /** The centre of the sphere whose rim the sea follows in the horizontal direction ([wx], [wz]) from the island. */
    fun rimCenter(wx: Float, wz: Float): Point3 {
        val length = hypot(wx, wz)
        if (length < FLAT_EPSILON) return Point3(0f, -HORIZON_RADIUS, 0f)
        return Point3(wx / length * HORIZON_FLAT_CORE, -HORIZON_RADIUS, wz / length * HORIZON_FLAT_CORE)
    }

    /** The ground's outward unit normal under the drawn point [q]: straight up over the core, tilting on the rim. */
    fun surfaceNormal(q: Point3): Point3 {
        if (hypot(q.x, q.z) <= HORIZON_FLAT_CORE) return Point3(0f, 1f, 0f)
        return (q - rimCenter(q.x, q.z)).norm()
    }

    /**
     * How far below the eye's horizontal the sea horizon lies, in radians, seen from [eye] looking along the horizontal
     * direction ([wx], [wz]): the tangent from the eye to the rim in that direction.
     */
    fun horizonDip(eye: Point3, wx: Float, wz: Float): Float {
        val length = hypot(wx, wz)
        if (length < FLAT_EPSILON) return 0f
        val ahead = HORIZON_FLAT_CORE - (eye.x * wx + eye.z * wz) / length
        val drop = HORIZON_RADIUS + eye.y
        val toCenter = hypot(ahead, drop)
        return (atan2(drop, ahead) - asin((HORIZON_RADIUS / toCenter).coerceIn(-1f, 1f))).coerceAtLeast(0f)
    }
}

internal fun Point3.length(): Float = sqrt(this dot this)

/** A unit sphere, for backends that draw the sky as a ball around the eye. */
internal fun skySphere(rings: Int = 16, segments: Int = 32): SurfaceMesh {
    val builder = MeshArrays((rings + 1) * (segments + 1))
    val white = Rgba(1f, 1f, 1f)
    val ids = Array(rings + 1) { ring ->
        val polar = PI.toFloat() * ring / rings
        IntArray(segments + 1) { segment ->
            val around = 2f * PI.toFloat() * segment / segments
            val point = Point3(sin(polar) * cos(around), cos(polar), sin(polar) * sin(around))
            builder.vertex(point, point * -1f, white)
        }
    }
    for (ring in 0..<rings) {
        for (segment in 0..<segments) {
            builder.triangle(ids[ring][segment], ids[ring + 1][segment], ids[ring + 1][segment + 1])
            builder.triangle(ids[ring][segment], ids[ring + 1][segment + 1], ids[ring][segment + 1])
        }
    }
    return builder.build()
}

/** The far sea curves round a sphere of this radius: a soft horizon, not a small planet (E-G5). */
internal const val HORIZON_RADIUS = 150f

/**
 * Within this many units of the island's centre everything lies flat: the large island (about 10 units to its edge),
 * its sea shelf and a margin. The rim's curve begins beyond it.
 */
internal const val HORIZON_FLAT_CORE = 13f

private const val FLAT_EPSILON = 1e-5f
