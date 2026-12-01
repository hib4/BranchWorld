package id.branchworld.renderer.creature

import id.branchworld.renderer.geometry.Mat4
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.renderer.geometry.ShapeBuilder
import id.branchworld.renderer.geometry.SurfaceMesh
import id.branchworld.renderer.geometry.WorldPalette
import id.branchworld.renderer.geometry.occluded
import id.branchworld.renderer.geometry.turnQuaternion
import id.branchworld.simulation.ecology.Species

/** What a body part does when the animal moves, so one animation drives every species. */
internal enum class CritterRole {
    Body,
    Spots,
    Head,
    Antlers,
    EarLeft,
    EarRight,
    EyeLeft,
    EyeRight,
    Tail,
    LegFrontLeft,
    LegFrontRight,
    LegBackLeft,
    LegBackRight,
}

/**
 * One rigid body part: its [mesh] in its own space, hung at [pivot] in its [parent]'s space (-1 for the animal's root,
 * which stands on the ground and faces +Z), and turned at rest by [rest] (pitch, yaw, roll in degrees).
 */
internal class CritterNode(
    val role: CritterRole,
    val parent: Int,
    val pivot: Point3,
    val mesh: SurfaceMesh,
    val rest: Point3 = Point3(0f, 0f, 0f),
)

/**
 * A species drawn as a small rigid rig of rounded parts in the old model space (about 1.25 wide and 1.6 to 2 tall, so
 * the shared body scales keep their meaning). Parents come before their children. [lie] is how far the body sinks
 * to rest its belly on the ground.
 */
internal class CritterDesign(val species: Species, val nodes: List<CritterNode>, val lie: Float) {
    private val byRole = nodes.withIndex().associate { (index, node) -> node.role to index }

    fun indexOf(role: CritterRole): Int = byRole[role] ?: -1

    val triangles get() = nodes.sumOf { it.mesh.indices.size / 3 }

    /** The tallest point at rest, in model units. */
    val height: Float get() = restBounds().second.y

    /** The lowest and highest corner of the rest pose, in model units. */
    fun restBounds(): Pair<Point3, Point3> {
        var low = Point3(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
        var high = Point3(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        val matrices = restMatrices()
        for ((index, node) in nodes.withIndex()) {
            val p = node.mesh.positions
            for (i in p.indices step 3) {
                val at = matrices[index].point(Point3(p[i], p[i + 1], p[i + 2]))
                low = Point3(minOf(low.x, at.x), minOf(low.y, at.y), minOf(low.z, at.z))
                high = Point3(maxOf(high.x, at.x), maxOf(high.y, at.y), maxOf(high.z, at.z))
            }
        }
        return low to high
    }

    /** Each part's model-space matrix in the rest pose. */
    fun restMatrices(): List<Mat4> {
        val out = ArrayList<Mat4>(nodes.size)
        for (node in nodes) {
            val q = turnQuaternion(node.rest.x, node.rest.y, node.rest.z)
            val local = Mat4.trs(node.pivot.x, node.pivot.y, node.pivot.z, q[0], q[1], q[2], q[3], 1f, 1f, 1f)
            out += if (node.parent < 0) local else out[node.parent] * local
        }
        return out
    }
}

/** The design every animal of [species] is drawn with, built once. */
internal fun critterDesign(species: Species): CritterDesign = DESIGNS.getOrPut(species) {
    when (species) {
        Species.Rabbit -> rabbit()
        Species.Fox -> fox()
        Species.Wolf -> wolf()
        Species.Deer -> deer()
    }
}

private val DESIGNS = mutableMapOf<Species, CritterDesign>()

/** Builds one part: [paint] colours by position (model-space height for shade) and normal. */
private class Rig(private val height: Float) {
    val nodes = mutableListOf<CritterNode>()

    fun part(
        role: CritterRole,
        parent: CritterRole?,
        pivot: Point3,
        rest: Point3 = Point3(0f, 0f, 0f),
        shade: Float = 0.24f,
        draw: Part.() -> Unit,
    ) {
        val parentIndex = parent?.let { p -> nodes.indexOfFirst { it.role == p } } ?: -1
        val base = worldY(parentIndex) + pivot.y
        val shape = ShapeBuilder()
        Part(shape, base, height, shade).draw()
        nodes += CritterNode(role, parentIndex, pivot, shape.build(), rest)
    }

    private fun worldY(index: Int): Float = if (index < 0) 0f else nodes[index].pivot.y + worldY(nodes[index].parent)
}

/** Drawing helpers for one part: each shape is painted a flat colour or by a function, with soft baked shade. */
private class Part(
    val shape: ShapeBuilder,
    private val base: Float,
    private val height: Float,
    private val shade: Float,
) {
    fun painted(color: (Point3, Point3) -> Rgba, block: ShapeBuilder.() -> Unit) {
        shape.paint = { p, n -> color(p, n).occluded((base + p.y) / height, n.y, shade) }
        shape.block()
        shape.paint = null
    }

    fun color(color: Rgba, block: ShapeBuilder.() -> Unit) = painted({ _, _ -> color }, block)

    /** A dark glossy eye with a white catch-light, centred on the part's pivot. */
    fun eye(radius: Float, tall: Float = 1.25f) {
        shape.paint = null
        shape.color = WorldPalette.EYE
        shape.ellipsoid(Point3(0f, 0f, 0f), radius, radius * tall, radius * 0.55f, rings = 5, segments = 8)
        shape.color = WorldPalette.EYE_SHINE
        shape.sphere(Point3(radius * 0.32f, radius * 0.42f, radius * 0.42f), radius * 0.32f, rings = 3, segments = 5)
    }

    fun turned(pitch: Float, yaw: Float, roll: Float, at: Point3, block: ShapeBuilder.() -> Unit) {
        val q = turnQuaternion(pitch, yaw, roll)
        shape.placed(Mat4.trs(at.x, at.y, at.z, q[0], q[1], q[2], q[3], 1f, 1f, 1f), block)
    }
}

private fun p(x: Float, y: Float, z: Float) = Point3(x, y, z)

private fun rabbit(): CritterDesign {
    val rig = Rig(height = 2.05f)
    val coat = WorldPalette.RABBIT_COAT
    val cream = WorldPalette.RABBIT_CREAM
    rig.part(CritterRole.Body, null, p(0f, 0.62f, -0.06f)) {
        painted({ q, n -> if (n.z > 0.35f && q.y < 0.1f) cream else coat }) {
            ellipsoid(p(0f, 0f, 0f), 0.52f, 0.5f, 0.58f, rings = 8, segments = 12)
        }
    }
    rig.part(CritterRole.Head, CritterRole.Body, p(0f, 0.26f, 0.34f)) {
        color(coat) { sphere(p(0f, 0.3f, 0.12f), 0.44f, rings = 9, segments = 12) }
        color(cream) {
            ellipsoid(p(0.17f, 0.14f, 0.42f), 0.15f, 0.12f, 0.1f, rings = 5, segments = 8)
            ellipsoid(p(-0.17f, 0.14f, 0.42f), 0.15f, 0.12f, 0.1f, rings = 5, segments = 8)
        }
        color(WorldPalette.RABBIT_NOSE) {
            ellipsoid(p(0f, 0.23f, 0.55f), 0.06f, 0.045f, 0.04f, rings = 4, segments = 6)
        }
        color(WorldPalette.BLUSH) {
            ellipsoid(p(0.28f, 0.2f, 0.4f), 0.08f, 0.05f, 0.03f, rings = 4, segments = 6)
            ellipsoid(p(-0.28f, 0.2f, 0.4f), 0.08f, 0.05f, 0.03f, rings = 4, segments = 6)
        }
    }
    for ((role, side) in listOf(CritterRole.EarLeft to 1f, CritterRole.EarRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.15f, 0.64f, 0.02f), rest = p(-6f, 0f, -side * 10f)) {
            color(coat) { ellipsoid(p(0f, 0.27f, 0f), 0.12f, 0.31f, 0.065f, rings = 7, segments = 10) }
            color(WorldPalette.RABBIT_EAR) {
                ellipsoid(p(0f, 0.27f, 0.035f), 0.07f, 0.23f, 0.04f, rings = 5, segments = 8)
            }
        }
    }
    for ((role, side) in listOf(CritterRole.EyeLeft to 1f, CritterRole.EyeRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.18f, 0.36f, 0.5f), rest = p(0f, side * 18f, 0f)) { eye(0.075f) }
    }
    rig.part(CritterRole.Tail, CritterRole.Body, p(0f, -0.04f, -0.56f)) {
        color(cream) { sphere(p(0f, 0.02f, -0.06f), 0.17f, rings = 6, segments = 9) }
    }
    legs(rig, front = p(0.22f, -0.32f, 0.3f), back = p(0.28f, -0.32f, -0.22f)) { front ->
        color(if (front) coat else cream) {
            if (front) {
                ellipsoid(p(0f, -0.15f, 0.05f), 0.11f, 0.16f, 0.13f, rings = 6, segments = 8)
            } else {
                ellipsoid(p(0f, -0.18f, 0.1f), 0.15f, 0.12f, 0.26f, rings = 6, segments = 9)
            }
        }
    }
    return CritterDesign(Species.Rabbit, rig.nodes, lie = 0.1f)
}

private fun fox(): CritterDesign {
    val rig = Rig(height = 1.7f)
    val coat = WorldPalette.FOX_COAT
    val white = WorldPalette.FOX_WHITE
    rig.part(CritterRole.Body, null, p(0f, 0.68f, -0.06f)) {
        painted({ q, n -> if ((n.z > 0.3f && q.y < 0.14f) || n.y < -0.55f) white else coat }) {
            ellipsoid(p(0f, 0f, 0f), 0.4f, 0.4f, 0.58f, rings = 8, segments = 12)
        }
    }
    rig.part(CritterRole.Head, CritterRole.Body, p(0f, 0.2f, 0.42f)) {
        color(coat) { sphere(p(0f, 0.26f, 0.1f), 0.41f, rings = 9, segments = 12) }
        color(white) {
            ellipsoid(p(0f, 0.12f, 0.44f), 0.2f, 0.15f, 0.24f, rings = 6, segments = 10)
            ellipsoid(p(0.25f, 0.1f, 0.2f), 0.16f, 0.14f, 0.14f, rings = 5, segments = 8)
            ellipsoid(p(-0.25f, 0.1f, 0.2f), 0.16f, 0.14f, 0.14f, rings = 5, segments = 8)
        }
        color(WorldPalette.NOSE) { sphere(p(0f, 0.17f, 0.67f), 0.06f, rings = 4, segments = 6) }
    }
    for ((role, side) in listOf(CritterRole.EarLeft to 1f, CritterRole.EarRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.22f, 0.56f, 0.06f), rest = p(-4f, 0f, -side * 16f)) {
            pointedEar(0.17f, 0.42f, coat, WorldPalette.FOX_SOCK, tip = 0.62f)
        }
    }
    for ((role, side) in listOf(CritterRole.EyeLeft to 1f, CritterRole.EyeRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.17f, 0.33f, 0.46f), rest = p(0f, side * 20f, 0f)) { eye(0.07f) }
    }
    rig.part(CritterRole.Tail, CritterRole.Body, p(0f, 0.06f, -0.54f), rest = p(-8f, 0f, 0f)) {
        painted({ q, _ -> if (q.z < -0.72f) white else coat }) {
            ellipsoid(p(0f, 0f, -0.42f), 0.24f, 0.25f, 0.5f, rings = 8, segments = 12)
        }
    }
    legs(rig, front = p(0.2f, -0.26f, 0.26f), back = p(0.22f, -0.26f, -0.32f)) {
        painted({ q, _ -> if (q.y < -0.2f) WorldPalette.FOX_SOCK else coat }) {
            tube(p(0f, 0f, 0f), p(0f, -0.34f, 0f), 0.11f, 0.095f, segments = 8)
        }
    }
    return CritterDesign(Species.Fox, rig.nodes, lie = 0.22f)
}

private fun wolf(): CritterDesign {
    val rig = Rig(height = 1.6f)
    val coat = WorldPalette.WOLF_COAT
    val pale = WorldPalette.WOLF_PALE
    rig.part(CritterRole.Body, null, p(0f, 0.7f, -0.08f)) {
        painted({ q, n -> if (n.y < -0.35f) pale else coat }) {
            ellipsoid(p(0f, 0f, 0f), 0.47f, 0.43f, 0.62f, rings = 8, segments = 12)
        }
        // A thick ruff round the shoulders, pale beneath.
        painted({ q, _ -> if (q.y < -0.06f) pale else coat }) {
            ellipsoid(p(0f, 0.08f, 0.34f), 0.47f, 0.42f, 0.3f, rings = 8, segments = 14)
        }
    }
    rig.part(CritterRole.Head, CritterRole.Body, p(0f, 0.24f, 0.48f)) {
        color(coat) { sphere(p(0f, 0.18f, 0.08f), 0.39f, rings = 9, segments = 12) }
        color(pale) {
            ellipsoid(p(0f, 0.03f, 0.42f), 0.2f, 0.16f, 0.25f, rings = 6, segments = 10)
            ellipsoid(p(0.22f, 0.04f, 0.18f), 0.15f, 0.13f, 0.13f, rings = 5, segments = 8)
            ellipsoid(p(-0.22f, 0.04f, 0.18f), 0.15f, 0.13f, 0.13f, rings = 5, segments = 8)
        }
        color(WorldPalette.NOSE) { sphere(p(0f, 0.1f, 0.66f), 0.065f, rings = 4, segments = 6) }
    }
    for ((role, side) in listOf(CritterRole.EarLeft to 1f, CritterRole.EarRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.21f, 0.47f, 0f), rest = p(-6f, 0f, -side * 12f)) {
            pointedEar(0.15f, 0.3f, coat, WorldPalette.WOLF_DARK, tip = 0.7f)
        }
    }
    for ((role, side) in listOf(CritterRole.EyeLeft to 1f, CritterRole.EyeRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.16f, 0.25f, 0.41f), rest = p(0f, side * 20f, 0f)) {
            eye(0.065f, tall = 1.1f)
        }
    }
    rig.part(CritterRole.Tail, CritterRole.Body, p(0f, 0.08f, -0.6f), rest = p(-30f, 0f, 0f)) {
        painted({ q, _ -> if (q.z < -0.58f) WorldPalette.WOLF_DARK else coat }) {
            ellipsoid(p(0f, 0f, -0.34f), 0.18f, 0.2f, 0.42f, rings = 8, segments = 11)
        }
    }
    legs(rig, front = p(0.24f, -0.26f, 0.32f), back = p(0.26f, -0.26f, -0.4f)) {
        painted({ q, _ -> if (q.y < -0.3f) pale else coat }) {
            tube(p(0f, 0f, 0f), p(0f, -0.32f, 0f), 0.135f, 0.125f, segments = 8)
        }
    }
    return CritterDesign(Species.Wolf, rig.nodes, lie = 0.22f)
}

private fun deer(): CritterDesign {
    val rig = Rig(height = 2.05f)
    val coat = WorldPalette.DEER_COAT
    val cream = WorldPalette.DEER_CREAM
    rig.part(CritterRole.Body, null, p(0f, 0.98f, -0.06f)) {
        painted({ _, n -> if (n.y < -0.4f) cream else coat }) {
            ellipsoid(p(0f, 0f, 0f), 0.42f, 0.39f, 0.6f, rings = 8, segments = 12)
        }
        color(coat) { tube(p(0f, 0.12f, 0.36f), p(0f, 0.38f, 0.52f), 0.2f, 0.17f, segments = 8) }
    }
    rig.part(CritterRole.Spots, CritterRole.Body, p(0f, 0f, 0f)) {
        color(cream) {
            for ((x, z) in listOf(0.2f to 0.2f, -0.18f to 0.05f, 0.16f to -0.2f, -0.12f to -0.36f)) {
                val y =
                    0.39f *
                        kotlin.math.sqrt((1f - (x / 0.42f) * (x / 0.42f) - (z / 0.6f) * (z / 0.6f)).coerceAtLeast(0f))
                ellipsoid(p(x, y - 0.005f, z), 0.06f, 0.025f, 0.06f, rings = 3, segments = 5)
            }
        }
    }
    rig.part(CritterRole.Head, CritterRole.Body, p(0f, 0.4f, 0.56f)) {
        color(coat) { sphere(p(0f, 0.16f, 0.06f), 0.34f, rings = 9, segments = 12) }
        color(cream) { ellipsoid(p(0f, 0.04f, 0.33f), 0.17f, 0.14f, 0.18f, rings = 6, segments = 10) }
        color(WorldPalette.NOSE) { sphere(p(0f, 0.09f, 0.5f), 0.055f, rings = 4, segments = 6) }
    }
    rig.part(CritterRole.Antlers, CritterRole.Head, p(0f, 0.42f, 0f)) {
        color(WorldPalette.DEER_ANTLER) {
            for (side in listOf(1f, -1f)) {
                tube(p(side * 0.1f, 0f, 0f), p(side * 0.24f, 0.22f, -0.04f), 0.045f, 0.04f, segments = 5)
                tube(p(side * 0.24f, 0.22f, -0.04f), p(side * 0.2f, 0.34f, 0.04f), 0.04f, 0.035f, segments = 5)
                tube(p(side * 0.17f, 0.12f, -0.02f), p(side * 0.1f, 0.24f, 0.08f), 0.035f, 0.03f, segments = 5)
            }
        }
    }
    for ((role, side) in listOf(CritterRole.EarLeft to 1f, CritterRole.EarRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.26f, 0.3f, -0.02f), rest = p(0f, 0f, side * 18f)) {
            color(coat) { ellipsoid(p(side * 0.15f, 0f, 0f), 0.17f, 0.075f, 0.055f, rings = 6, segments = 9) }
            color(cream) { ellipsoid(p(side * 0.15f, 0f, 0.03f), 0.11f, 0.045f, 0.035f, rings = 4, segments = 7) }
        }
    }
    for ((role, side) in listOf(CritterRole.EyeLeft to 1f, CritterRole.EyeRight to -1f)) {
        rig.part(role, CritterRole.Head, p(side * 0.15f, 0.22f, 0.3f), rest = p(0f, side * 22f, 0f)) { eye(0.065f) }
    }
    rig.part(CritterRole.Tail, CritterRole.Body, p(0f, 0.12f, -0.6f), rest = p(20f, 0f, 0f)) {
        painted({ _, n -> if (n.z < -0.2f && n.y < 0.3f) cream else coat }) {
            ellipsoid(p(0f, 0f, -0.06f), 0.1f, 0.14f, 0.08f, rings = 5, segments = 8)
        }
    }
    legs(rig, front = p(0.2f, -0.2f, 0.32f), back = p(0.22f, -0.2f, -0.36f)) {
        painted({ q, _ -> if (q.y < -0.68f) WorldPalette.NOSE else coat }) {
            tube(p(0f, 0f, 0f), p(0f, -0.7f, 0f), 0.095f, 0.075f, segments = 6)
        }
    }
    return CritterDesign(Species.Deer, rig.nodes, lie = 0.5f)
}

/** Four legs hung under the body at [front] and [back] (the left side; the right mirrors it). */
private fun legs(rig: Rig, front: Point3, back: Point3, draw: Part.(front: Boolean) -> Unit) {
    val placements = listOf(
        Triple(CritterRole.LegFrontLeft, p(front.x, front.y, front.z), true),
        Triple(CritterRole.LegFrontRight, p(-front.x, front.y, front.z), true),
        Triple(CritterRole.LegBackLeft, p(back.x, back.y, back.z), false),
        Triple(CritterRole.LegBackRight, p(-back.x, back.y, back.z), false),
    )
    for ((role, pivot, isFront) in placements) rig.part(role, CritterRole.Body, pivot, shade = 0.3f) { draw(isFront) }
}

/** A soft triangular ear: a flattened rounded cone of [radius] and [length], its top [tip] share painted [tipColor]. */
private fun Part.pointedEar(radius: Float, length: Float, color: Rgba, tipColor: Rgba, tip: Float) {
    painted({ q, _ -> if (q.y > length * tip) tipColor else color }) {
        placed(Mat4.trs(0f, 0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f, 0.5f)) {
            lathe(
                p(0f, 0f, 0f),
                listOf(
                    0f to -0.02f,
                    radius * 0.9f to 0f,
                    radius to length * 0.25f,
                    radius * 0.72f to length * 0.6f,
                    radius * 0.32f to length * 0.88f,
                    0f to length,
                ),
                segments = 10,
            )
        }
    }
}
