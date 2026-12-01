package id.branchworld.renderer.geometry

import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.projection.ForagePose
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.terrain.TerrainMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// The living sandbox's small shapes, as plain arrays for backends without a mesh builder. They follow the Kool
// renderer's forms (scene/life) so every platform shows the same pegs, rings, plants and burrows.

/** A painted board-game peg: a band round the cell, a stake and a round knob that reads from survey height. */
internal fun placementPeg(paint: Rgba, rim: Rgba): SurfaceMesh = ShapeBuilder().apply {
    color = paint
    band(0.17f, 0f, 0.05f)
    color = rim
    band(0.13f, 0.01f, 0.04f)
    color = paint
    for (turn in 0..1) {
        val dx = if (turn == 0) 0.02f else 0f
        val dz = if (turn == 0) 0f else 0.02f
        val side = Point3(1f, 0f, 0f)
        val a = vertex(Point3(-dx, 0f, -dz), side)
        val b = vertex(Point3(dx, 0f, dz), side)
        val c = vertex(Point3(dx * 0.5f, 0.30f, dz * 0.5f), side)
        val d = vertex(Point3(-dx * 0.5f, 0.30f, -dz * 0.5f), side)
        doubleSided(a, b, c)
        doubleSided(a, c, d)
    }
    color = rim
    sphere(Point3(0f, 0.30f, 0f), 0.05f, rings = 5, segments = 8)
    color = paint
    sphere(Point3(0f, 0.36f, 0f), 0.075f, rings = 7, segments = 10)
}.build()

/** The ring under a picked creature, with four notches so it visibly turns. */
internal fun selectionRing(): SurfaceMesh = ShapeBuilder().apply {
    val outer = 0.19f
    val inner = 0.155f
    color = Rgba(1f, 0.95f, 0.78f, 0.96f)
    band(outer, 0f, 0.035f)
    ring(outer, inner, 0.035f)
    color = Rgba(0.48f, 0.34f, 0.22f, 0.96f)
    val up = Point3(0f, 1f, 0f)
    for (notch in 0..<4) {
        val angle = notch * PI.toFloat() / 2f
        val a = vertex(Point3(cos(angle) * inner, 0.038f, sin(angle) * inner), up)
        val b = vertex(Point3(cos(angle + 0.18f) * outer, 0.038f, sin(angle + 0.18f) * outer), up)
        val c = vertex(Point3(cos(angle - 0.18f) * outer, 0.038f, sin(angle - 0.18f) * outer), up)
        doubleSided(a, b, c)
    }
}.build()

/**
 * One tuft of meadow grass (a clump of soft curved blades) or a berry bush (rounded leafy humps dotted with berries),
 * about 0.17 tall; instances scale it by the patch's biomass.
 */
internal fun forageTuft(kind: ForageKind, wildlife: Boolean): SurfaceMesh = ShapeBuilder().apply {
    if (kind == ForageKind.Meadow) {
        paint =
            { p, n ->
                WorldPalette.TUFT.mix(
                    WorldPalette.TUFT_TIP,
                    (p.y / 0.17f).coerceIn(0f, 1f),
                ).occluded(p.y / 0.17f, n.y, 0.3f)
            }
        for (blade in 0..<6) {
            val angle = blade * 2.3999631f
            val lean = 0.035f + (blade % 3) * 0.012f
            val tall = 0.12f + (blade * 5 % 4) * 0.018f
            val foot = Point3(cos(angle) * 0.012f, 0f, sin(angle) * 0.012f)
            val bend = Point3(cos(angle) * lean * 0.6f, tall * 0.62f, sin(angle) * lean * 0.6f)
            val tip = Point3(cos(angle) * lean, tall, sin(angle) * lean)
            tube(foot, bend, 0.016f, 0.011f, segments = 5)
            tube(bend, tip, 0.011f, 0.003f, segments = 5)
        }
    } else {
        paint = { p, n ->
            WorldPalette.SHRUB.mix(WorldPalette.SHRUB_LIGHT, ((n.y + 0.2f) / 1.2f).coerceIn(0f, 1f))
                .occluded(p.y / 0.17f, n.y, 0.32f)
        }
        blob(Point3(0f, 0.075f, 0f), 0.075f, 0.07f, 0.075f, seed = 21, bump = 0.1f, rings = 5, segments = 8)
        blob(Point3(0.055f, 0.05f, 0.03f), 0.05f, 0.048f, 0.05f, seed = 23, bump = 0.1f, rings = 4, segments = 7)
        blob(Point3(-0.05f, 0.052f, -0.035f), 0.052f, 0.05f, 0.052f, seed = 25, bump = 0.1f, rings = 4, segments = 7)
        paint = null
        if (wildlife) {
            color = WorldPalette.BERRY
            for (berry in 0..<5) {
                val angle = berry * 1.9f
                val reach = 0.055f + (berry % 2) * 0.012f
                sphere(
                    Point3(cos(angle) * reach, 0.07f + (berry % 3) * 0.022f, sin(angle) * reach),
                    0.014f,
                    rings = 3,
                    segments = 5,
                )
            }
        }
    }
    paint = null
}.build()

/** One tuft of a wild forage patch: its offset from the cell's centre and its height as a fraction of a full tuft. */
internal class Tuft(val dx: Float, val dz: Float, val height: Float)

/**
 * The tufts a wild meadow or berry patch shows for its biomass tier (0–4): one for a thin patch, two at three quarters,
 * three when full, each as tall as the tier. Grazing visibly thins the ground and regrowth fills it again. The spread
 * turns by the patch id so neighbouring cells do not line up.
 */
internal fun wildTufts(tier: Int, id: Int): List<Tuft> {
    if (tier <= 0) return emptyList()
    val count = when (tier) {
        1, 2 -> 1
        3 -> 2
        else -> 3
    }
    val height = tier / 4f
    val turn = id * 2.3999631f
    return List(count) { index ->
        if (index == 0) {
            Tuft(0f, 0f, height)
        } else {
            val angle = turn + index * 2.0943952f
            Tuft(cos(angle) * CELL_SIZE * 0.3f, sin(angle) * CELL_SIZE * 0.3f, height * 0.8f)
        }
    }
}

/** A tree the player planted stands as a sapling; grass the player sowed stays grass, drawn as tufts. */
internal val ForagePose.drawnAsSapling: Boolean get() = planted && kind == ForageKind.Browse

/** Whether the patch shows any tufts ([forageTufts] is not empty), without building them. */
internal val ForagePose.showsTufts: Boolean get() = !drawnAsSapling && (planted || biomassTier > 0)

/**
 * The tufts a patch shows. A wild patch follows [wildTufts]. Grass the player sowed shows a full clump from the moment
 * it is sown, so the planting reads at once, standing taller as its biomass grows. A planted tree shows no tufts: it is
 * drawn as a [sapling].
 */
internal fun forageTufts(patch: ForagePose): List<Tuft> = when {
    !patch.planted -> wildTufts(patch.biomassTier, patch.id)

    patch.drawnAsSapling -> emptyList()

    else -> {
        val growth = SOWN_MIN_HEIGHT + patch.biomassTier.coerceIn(0, 4) * (1f - SOWN_MIN_HEIGHT) / 4
        wildTufts(4, patch.id).map { Tuft(it.dx, it.dz, it.height * growth) }
    }
}

/** How tall freshly sown grass stands, as a fraction of a full wild tuft. */
private const val SOWN_MIN_HEIGHT = 0.55f

/** Ground grazed to the roots (rules v14): a ragged patch of bare, trodden earth lying on the grass. */
internal fun wornGround(): SurfaceMesh {
    val out = MeshArrays(0)
    val up = Point3(0f, 1f, 0f)
    val centre = out.vertex(Point3(0f, 0.012f, 0f), up, WorldPalette.SOIL)
    val count = 11
    val rim = List(count) { step ->
        val angle = step * (6.2831855f / count)
        val reach = 0.21f + ((step * 7) % 5) * 0.016f
        out.vertex(
            Point3(kotlin.math.cos(angle) * reach, 0.010f, kotlin.math.sin(angle) * reach * 0.86f),
            up,
            WorldPalette.PATH,
        )
    }
    for (step in 0..<count) out.triangle(centre, rim[(step + 1) % count], rim[step])
    return out.build()
}

/** A tree the player planted: a little round-crowned sapling on a slim trunk. */
internal fun sapling(): SurfaceMesh = ShapeBuilder().apply {
    paint = { p, n -> WorldPalette.BARK.mix(WorldPalette.BARK_LIGHT, p.y * 4f).occluded(p.y / 0.4f, n.y) }
    tube(Point3(0f, -0.01f, 0f), Point3(0f, 0.22f, 0f), 0.024f, 0.018f, segments = 6)
    paint = { p, n ->
        WorldPalette.ROUND_LEAF.mix(WorldPalette.ROUND_LEAF_LIGHT, ((n.y + 0.3f) / 1.3f).coerceIn(0f, 1f))
            .occluded(p.y / 0.4f, n.y)
    }
    blob(Point3(0f, 0.29f, 0f), 0.11f, 0.1f, 0.11f, seed = 31, bump = 0.08f, rings = 5, segments = 9)
    blob(Point3(0.06f, 0.22f, 0.03f), 0.06f, 0.055f, 0.06f, seed = 33, bump = 0.08f, rings = 4, segments = 7)
    paint = null
}.build()

/**
 * Grassy mounds with a dark burrow mouth over each warren, and at each pack's den a rocky mound with an entrance and a
 * ring of rounded stones, in world space.
 */
internal fun warrensAndDens(terrain: TerrainMap, warrens: List<GroundPoint>, dens: List<GroundPoint>): SurfaceMesh =
    ShapeBuilder().apply {
        for (warren in warrens) {
            val p = cellPosition(warren.x, warren.z, warren.elevationTwice)
            val y = terrain.heightAt(p.x, p.z)
            paint =
                { q, n ->
                    if (n.y >
                        0.55f
                    ) {
                        WorldPalette.MEADOW_LIGHT
                    } else {
                        WorldPalette.WARREN_EARTH.occluded(0.5f, n.y)
                    }
                }
            blob(
                Point3(p.x, y - 0.02f, p.z),
                0.075f,
                0.055f,
                0.07f,
                seed = warren.x * 31 + warren.z,
                bump = 0.1f,
                rings = 5,
                segments = 9,
            )
            paint = null
            color = WorldPalette.BURROW
            ellipsoid(Point3(p.x + 0.05f, y + 0.008f, p.z + 0.03f), 0.024f, 0.02f, 0.012f, rings = 4, segments = 7)
        }
        for (den in dens) {
            val p = cellPosition(den.x, den.z, den.elevationTwice)
            val y = terrain.heightAt(p.x, p.z)
            paint =
                { q, n ->
                    WorldPalette.STONE_WARM.mix(
                        WorldPalette.MOSS_CAP,
                        if (n.y >
                            0.7f
                        ) {
                            0.5f
                        } else {
                            0f
                        },
                    ).occluded(0.5f, n.y)
                }
            blob(
                Point3(p.x, y - 0.03f, p.z),
                0.1f,
                0.08f,
                0.09f,
                seed = den.x * 17 + den.z,
                bump = 0.12f,
                rings = 5,
                segments = 9,
            )
            paint = null
            color = WorldPalette.BURROW
            ellipsoid(Point3(p.x, y + 0.012f, p.z + 0.082f), 0.04f, 0.032f, 0.016f, rings = 4, segments = 7)
            for (stone in 0..<7) {
                val angle = stone * 2f * PI.toFloat() / 7f
                val x = p.x + cos(angle) * 0.15f
                val z = p.z + sin(angle) * 0.15f
                paint =
                    { _, n ->
                        (
                            if (stone % 2 ==
                                0
                            ) {
                                WorldPalette.STONE
                            } else {
                                WorldPalette.STONE_WARM
                            }
                            ).occluded(0.6f, n.y)
                    }
                val r = 0.024f + (stone % 3) * 0.006f
                blob(
                    Point3(x, terrain.heightAt(x, z) + r * 0.2f, z),
                    r,
                    r * 0.8f,
                    r,
                    seed = stone + den.z,
                    bump = 0.12f,
                    rings = 4,
                    segments = 6,
                )
            }
            paint = null
        }
    }.build()

/** Copies of [shape] placed by [placements] (each a matrix), merged into one mesh for a single draw. */
internal fun instanced(shape: SurfaceMesh, placements: List<Mat4>): SurfaceMesh {
    val n = shape.vertexCount
    val positions = FloatArray(n * 3 * placements.size)
    val normals = FloatArray(n * 3 * placements.size)
    val colors = FloatArray(n * 4 * placements.size)
    val indices = IntArray(shape.indices.size * placements.size)
    for (copy in placements.indices) {
        val matrix = placements[copy]
        for (v in 0..<n) {
            val p = matrix.point(Point3(shape.positions[v * 3], shape.positions[v * 3 + 1], shape.positions[v * 3 + 2]))
            val d = matrix.direction(Point3(shape.normals[v * 3], shape.normals[v * 3 + 1], shape.normals[v * 3 + 2]))
            val at = (copy * n + v) * 3
            positions[at] = p.x
            positions[at + 1] = p.y
            positions[at + 2] = p.z
            normals[at] = d.x
            normals[at + 1] = d.y
            normals[at + 2] = d.z
        }
        shape.colors.copyInto(colors, copy * n * 4)
        for (i in shape.indices.indices) indices[copy * shape.indices.size + i] = shape.indices[i] + copy * n
    }
    return SurfaceMesh(positions, normals, colors, indices)
}
