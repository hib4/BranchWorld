package id.branchworld.renderer.geometry

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A point on the unit sphere: [u] around the vertical axis, [v] from the bottom pole (0) to the top (1). */
internal fun spherePoint(u: Float, v: Float): Point3 {
    val around = u * 2f * PI.toFloat()
    val up = v * PI.toFloat()
    val ring = sin(up)
    return Point3(cos(around) * ring, -cos(up), sin(around) * ring)
}

private class BlobWave(val x: Float, val y: Float, val z: Float, val phase: Float)

/** Three slow waves over the sphere, different for every [seed]: the lumps of a hand-shaped blob. */
private fun blobWaves(seed: Int): List<BlobWave> = List(3) { index ->
    fun pick(salt: Int) = ((seed * 7919 + index * 104729 + salt * 31337).toUInt() % 1000u).toFloat() / 1000f
    BlobWave(pick(1) * 6f - 3f, pick(2) * 6f - 3f, pick(3) * 6f - 3f, pick(4) * 6.283f)
}

/**
 * Builds small coloured shapes into plain [SurfaceMesh] arrays: triangles, cylinders and low-poly spheres. Used by
 * renderer backends without a mesh builder of their own (iOS) for markers, plants and burrows.
 */
internal class ShapeBuilder {
    private val positions = ArrayList<Float>()
    private val normals = ArrayList<Float>()
    private val colors = ArrayList<Float>()
    private val indices = ArrayList<Int>()
    private var count = 0
    var color = Rgba(1f, 1f, 1f)

    /** Moves every vertex added while it is set: positions by the whole matrix, normals by its rotation. */
    var transform: Mat4? = null

    /** When set, colours each vertex from its local position and normal instead of [color] (gradients, baked shade). */
    var paint: ((position: Point3, normal: Point3) -> Rgba)? = null

    fun vertex(p: Point3, n: Point3): Int {
        val shade = paint?.invoke(p, n) ?: color
        val at = transform?.point(p) ?: p
        val facing = transform?.direction(n) ?: n
        positions += at.x
        positions += at.y
        positions += at.z
        normals += facing.x
        normals += facing.y
        normals += facing.z
        colors += shade.r
        colors += shade.g
        colors += shade.b
        colors += shade.a
        return count++
    }

    /** Runs [block] with [matrix] applied on top of the current transform, then restores it. */
    inline fun placed(matrix: Mat4, block: ShapeBuilder.() -> Unit) {
        val previous = transform
        transform = previous?.let { it * matrix } ?: matrix
        block()
        transform = previous
    }

    /**
     * A smooth closed surface from [point], which maps (u around, v from bottom to top), both 0..1, to a position.
     * Normals come from the surface's own derivatives, so any rounded form (ellipsoids, blobs, teardrops) shades smoothly.
     */
    fun smoothSurface(rings: Int, segments: Int, point: (u: Float, v: Float) -> Point3) {
        val rows = List(rings + 1) { i ->
            val v = i.toFloat() / rings
            IntArray(segments + 1) { j ->
                val u = j.toFloat() / segments
                val p = point(u, v)
                val dv = v.coerceIn(POLE_NUDGE, 1f - POLE_NUDGE)
                val alongU = point(u + DERIVATIVE_STEP, dv) - point(u - DERIVATIVE_STEP, dv)
                val alongV = point(u, dv + DERIVATIVE_STEP) - point(u, dv - DERIVATIVE_STEP)
                vertex(p, (alongV cross alongU).norm())
            }
        }
        for (i in 0..<rings) {
            for (j in 0..<segments) {
                val a = rows[i][j]
                val b = rows[i][j + 1]
                val c = rows[i + 1][j]
                val d = rows[i + 1][j + 1]
                if (i > 0) triangle(a, c, b)
                if (i < rings - 1) triangle(b, c, d)
            }
        }
    }

    /** A smooth ellipsoid with radii [rx], [ry], [rz] round [center]. */
    fun ellipsoid(center: Point3, rx: Float, ry: Float, rz: Float, rings: Int = 8, segments: Int = 12) =
        smoothSurface(rings, segments) { u, v ->
            center +
                spherePoint(u, v).let { Point3(it.x * rx, it.y * ry, it.z * rz) }
        }

    /** A smooth sphere. */
    fun sphere(center: Point3, radius: Float, rings: Int = 8, segments: Int = 12) =
        ellipsoid(center, radius, radius, radius, rings, segments)

    /**
     * A soft, lumpy ellipsoid: its radius swells and dips by up to [bump] with a few slow waves picked by [seed], like
     * a pebble or a bush shaped by hand.
     */
    fun blob(
        center: Point3,
        rx: Float,
        ry: Float,
        rz: Float,
        seed: Int,
        bump: Float = 0.12f,
        rings: Int = 7,
        segments: Int = 11,
    ) {
        val waves = blobWaves(seed)
        smoothSurface(rings, segments) { u, v ->
            val d = spherePoint(u, v)
            var swell = 0f
            for (w in waves) swell += sin(d.x * w.x + d.y * w.y + d.z * w.z + w.phase)
            val r = 1f + bump * swell / waves.size
            center + Point3(d.x * rx * r, d.y * ry * r, d.z * rz * r)
        }
    }

    /**
     * A turned form: [profile] lists (radius, height) from bottom to top round the vertical axis through [base]. Ends
     * with radius 0 close the form; others are left open.
     */
    fun lathe(base: Point3, profile: List<Pair<Float, Float>>, segments: Int = 12) {
        val rows = profile.indices.map { i ->
            val (r, y) = profile[i]
            val (r0, y0) = profile[(i - 1).coerceAtLeast(0)]
            val (r1, y1) = profile[(i + 1).coerceAtMost(profile.size - 1)]
            val dr = r1 - r0
            val dy = y1 - y0
            val length = sqrt(dr * dr + dy * dy).coerceAtLeast(1e-6f)
            val nr = dy / length
            val ny = -dr / length
            IntArray(segments + 1) { j ->
                val angle = (j * 2.0 * PI / segments).toFloat()
                val c = cos(angle)
                val s = sin(angle)
                vertex(Point3(base.x + c * r, base.y + y, base.z + s * r), Point3(c * nr, ny, s * nr).norm())
            }
        }
        for (i in 0..<rows.size - 1) {
            for (j in 0..<segments) {
                val a = rows[i][j]
                val b = rows[i][j + 1]
                val c = rows[i + 1][j]
                val d = rows[i + 1][j + 1]
                if (profile[i].first > 0f) triangle(a, c, b)
                if (profile[i + 1].first > 0f) triangle(b, c, d)
            }
        }
    }

    fun triangle(a: Int, b: Int, c: Int) {
        indices += a
        indices += b
        indices += c
    }

    /** Both windings, for thin shapes seen from either side. */
    fun doubleSided(a: Int, b: Int, c: Int) {
        triangle(a, b, c)
        triangle(a, c, b)
    }

    /** A capped frustum standing on [origin]'s centre line, [origin] being its middle. */
    fun cylinder(bottomRadius: Float, topRadius: Float, height: Float, origin: Point3, steps: Int) {
        val bottom = origin.y - height / 2
        val top = origin.y + height / 2
        val slope = (bottomRadius - topRadius) / height
        val ring = List(steps + 1) { i ->
            val angle = (i * 2.0 * PI / steps).toFloat()
            val c = cos(angle)
            val s = sin(angle)
            val normal = Point3(c, slope, s).norm()
            vertex(Point3(origin.x + c * bottomRadius, bottom, origin.z + s * bottomRadius), normal) to
                vertex(Point3(origin.x + c * topRadius, top, origin.z + s * topRadius), normal)
        }
        for (i in 0..<steps) {
            val (b0, t0) = ring[i]
            val (b1, t1) = ring[i + 1]
            triangle(b0, t0, b1)
            triangle(b1, t0, t1)
        }
        for ((y, radius, up) in listOf(Triple(top, topRadius, 1f), Triple(bottom, bottomRadius, -1f))) {
            if (radius <= 0f) continue
            val normal = Point3(0f, up, 0f)
            val centre = vertex(Point3(origin.x, y, origin.z), normal)
            val rim = List(steps) { i ->
                val angle = (i * 2.0 * PI / steps).toFloat()
                vertex(Point3(origin.x + cos(angle) * radius, y, origin.z + sin(angle) * radius), normal)
            }
            for (i in 0..<steps) {
                if (up > 0f) {
                    triangle(centre, rim[(i + 1) % steps], rim[i])
                } else {
                    triangle(centre, rim[i], rim[(i + 1) % steps])
                }
            }
        }
    }

    /** An icosphere subdivided [steps] times, flat shaded. */
    fun icoSphere(radius: Float, center: Point3, steps: Int) {
        var faces = icosahedron()
        repeat(steps) {
            faces = faces.flatMap { (a, b, c) ->
                val ab = (a + b).norm()
                val bc = (b + c).norm()
                val ca = (c + a).norm()
                listOf(Triple(a, ab, ca), Triple(b, bc, ab), Triple(c, ca, bc), Triple(ab, bc, ca))
            }
        }
        for ((a, b, c) in faces) {
            val normal = ((b - a) cross (c - a)).norm()
            triangle(
                vertex(center + a * radius, normal),
                vertex(center + b * radius, normal),
                vertex(center + c * radius, normal),
            )
        }
    }

    /** An upright wall round a circle, visible from both sides. */
    fun band(radius: Float, bottom: Float, top: Float, segments: Int = 28) {
        val points = List(segments) { index ->
            val angle = (index * 2.0 * PI / segments).toFloat()
            val normal = Point3(cos(angle), 0f, sin(angle))
            vertex(Point3(cos(angle) * radius, bottom, sin(angle) * radius), normal) to
                vertex(Point3(cos(angle) * radius, top, sin(angle) * radius), normal)
        }
        for (index in points.indices) {
            val (low, high) = points[index]
            val (nextLow, nextHigh) = points[(index + 1) % segments]
            doubleSided(low, nextLow, high)
            doubleSided(nextLow, nextHigh, high)
        }
    }

    /** A flat annulus at height [y], visible from both sides. */
    fun ring(outer: Float, inner: Float, y: Float, segments: Int = 28) {
        val up = Point3(0f, 1f, 0f)
        val points = List(segments) { index ->
            val angle = (index * 2.0 * PI / segments).toFloat()
            vertex(Point3(cos(angle) * outer, y, sin(angle) * outer), up) to
                vertex(Point3(cos(angle) * inner, y, sin(angle) * inner), up)
        }
        for (index in points.indices) {
            val (o, i) = points[index]
            val (no, ni) = points[(index + 1) % segments]
            doubleSided(o, no, i)
            doubleSided(no, ni, i)
        }
    }

    /**
     * A rounded rod from [from] to [to], [startRadius] at one end and [endRadius] at the other, with domed ends: legs,
     * stems, branches and antler tines.
     */
    fun tube(from: Point3, to: Point3, startRadius: Float, endRadius: Float, segments: Int = 8) {
        val axis = to - from
        val length = sqrt(axis dot axis)
        if (length < 1e-6f) return
        val up = axis * (1f / length)
        val side = (if (kotlin.math.abs(up.y) > 0.95f) Point3(1f, 0f, 0f) else Point3(0f, 1f, 0f)).cross(up).norm()
        val front = side cross up
        val basis = Mat4(
            floatArrayOf(
                side.x, side.y, side.z, 0f,
                up.x, up.y, up.z, 0f,
                front.x, front.y, front.z, 0f,
                from.x, from.y, from.z, 1f,
            ),
        )
        val a = startRadius
        val b = endRadius
        placed(basis) {
            lathe(
                Point3(0f, 0f, 0f),
                listOf(
                    0f to -a,
                    a * 0.71f to -a * 0.71f,
                    a to 0f,
                    b to length,
                    b * 0.71f to length + b * 0.71f,
                    0f to length + b,
                ),
                segments,
            )
        }
    }

    val isEmpty get() = indices.isEmpty()

    fun build() =
        SurfaceMesh(positions.toFloatArray(), normals.toFloatArray(), colors.toFloatArray(), indices.toIntArray())

    private companion object {
        const val DERIVATIVE_STEP = 0.002f
        const val POLE_NUDGE = 0.004f

        fun icosahedron(): List<Triple<Point3, Point3, Point3>> {
            val t = ((1.0 + sqrt(5.0)) / 2.0).toFloat()
            val v = listOf(
                Point3(-1f, t, 0f), Point3(1f, t, 0f), Point3(-1f, -t, 0f), Point3(1f, -t, 0f),
                Point3(0f, -1f, t), Point3(0f, 1f, t), Point3(0f, -1f, -t), Point3(0f, 1f, -t),
                Point3(t, 0f, -1f), Point3(t, 0f, 1f), Point3(-t, 0f, -1f), Point3(-t, 0f, 1f),
            ).map { it.norm() }
            val f = listOf(
                0 to 11 to 5, 0 to 5 to 1, 0 to 1 to 7, 0 to 7 to 10, 0 to 10 to 11, 1 to 5 to 9, 5 to 11 to 4,
                11 to 10 to 2,
                10 to 7 to 6, 7 to 1 to 8, 3 to 9 to 4, 3 to 4 to 2, 3 to 2 to 6, 3 to 6 to 8, 3 to 8 to 9, 4 to 9 to 5,
                2 to 4 to 11, 6 to 2 to 10, 8 to 6 to 7, 9 to 8 to 1,
            )
            return f.map { (ab, c) -> Triple(v[ab.first], v[ab.second], v[c]) }
        }
    }
}
