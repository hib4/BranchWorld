package id.branchworld.renderer.geometry

import id.branchworld.simulation.terrain.Biome

/** The rounded tree forms the island's pine props are drawn as. To the rules every one of them is a pine. */
internal enum class TreeForm {
    /** Three soft stacked tiers on a chunky trunk. */
    Conifer,

    /** A slimmer conifer of four tiers. */
    TallConifer,

    /** Two plump tiers under a round top. */
    PlumpConifer,

    /** A clustered round crown on a short trunk. */
    Puffy,

    /** A taller trunk with two crowns stacked like a lollipop. */
    TallPuffy,
}

/**
 * One way a tree is drawn: its [form], its grown [height] in scene units and its foliage colours, from the shaded
 * underside [leaf] to the sunlit top [leafLight].
 */
internal data class TreeVariant(val form: TreeForm, val height: Float, val leaf: Rgba, val leafLight: Rgba) {
    /** The tree's mesh, one unit tall, built once for each variant. */
    val mesh: SurfaceMesh by lazy { treeMesh(this) }
}

internal val TREE_VARIANTS = listOf(
    TreeVariant(TreeForm.Conifer, 0.86f, WorldPalette.CONIFER_DEEP, WorldPalette.CONIFER_LIGHT),
    TreeVariant(TreeForm.TallConifer, 1.04f, WorldPalette.CONIFER_DEEP, WorldPalette.CONIFER),
    TreeVariant(TreeForm.PlumpConifer, 0.74f, WorldPalette.CONIFER, WorldPalette.CONIFER_LIGHT),
    TreeVariant(TreeForm.Puffy, 0.8f, WorldPalette.ROUND_LEAF, WorldPalette.ROUND_LEAF_LIGHT),
    TreeVariant(TreeForm.TallPuffy, 0.92f, WorldPalette.ROUND_LEAF, WorldPalette.ROUND_LEAF_LIGHT),
    TreeVariant(TreeForm.Puffy, 0.78f, WorldPalette.BLOSSOM.mix(WorldPalette.FLOWER_PINK, 0.4f), WorldPalette.BLOSSOM),
    TreeVariant(
        TreeForm.Puffy,
        0.82f,
        WorldPalette.ROUND_LEAF_GOLD.mix(WorldPalette.ROUND_LEAF, 0.35f),
        WorldPalette.ROUND_LEAF_GOLD,
    ),
)

/**
 * The tree drawn on a prop whose cell [pattern] (0 to 15) and [biome] are given: woods and uplands are mostly
 * conifers; meadows, wetlands and shores mostly round trees, with the odd blossom or golden crown.
 */
internal fun treeVariantFor(pattern: Int, biome: Biome?): TreeVariant {
    val wooded = biome == Biome.PineForest || biome == Biome.RockyUpland
    val index = if (wooded) {
        when {
            pattern < 6 -> 0
            pattern < 11 -> 1
            pattern < 14 -> 2
            else -> 3
        }
    } else {
        when {
            pattern < 5 -> 3
            pattern < 8 -> 4
            pattern < 9 -> 5
            pattern < 10 -> 6
            pattern < 13 -> 0
            else -> 2
        }
    }
    return TREE_VARIANTS[index]
}

/** How far up the tree a point sways: the trunk stands, the crown moves more toward its top (vertex alpha). */
private fun crownSway(y: Float): Float {
    val t = ((y - 0.24f) / 0.76f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun treeMesh(variant: TreeVariant): SurfaceMesh {
    val shape = ShapeBuilder()
    fun paint(color: (Float, Point3) -> Rgba, block: ShapeBuilder.() -> Unit) {
        shape.paint = { p, n -> color(p.y, n).occluded(p.y, n.y, 0.3f).copy(a = crownSway(p.y)) }
        shape.block()
        shape.paint = null
    }
    val bark = { y: Float, _: Point3 -> WorldPalette.BARK.mix(WorldPalette.BARK_LIGHT, (y * 2f).coerceIn(0f, 1f)) }
    val foliage = { y: Float, n: Point3 ->
        val top = ((n.y + 0.3f) / 1.3f).coerceIn(0f, 1f) * 0.7f + y * 0.3f
        variant.leaf.mix(variant.leafLight, top.coerceIn(0f, 1f))
    }
    when (variant.form) {
        TreeForm.Conifer -> {
            paint(bark) { tube(Point3(0f, 0.06f, 0f), Point3(0f, 0.3f, 0f), 0.075f, 0.06f, segments = 7) }
            paint(foliage) { tiers(listOf(0.2f to 0.37f, 0.42f to 0.29f, 0.62f to 0.2f), tierHeight = 0.36f) }
        }

        TreeForm.TallConifer -> {
            paint(bark) { tube(Point3(0f, 0.06f, 0f), Point3(0f, 0.26f, 0f), 0.06f, 0.05f, segments = 7) }
            paint(foliage) {
                tiers(listOf(0.17f to 0.3f, 0.36f to 0.25f, 0.54f to 0.19f, 0.71f to 0.13f), tierHeight = 0.29f)
            }
        }

        TreeForm.PlumpConifer -> {
            paint(bark) { tube(Point3(0f, 0.06f, 0f), Point3(0f, 0.28f, 0f), 0.08f, 0.07f, segments = 7) }
            paint(foliage) {
                tiers(listOf(0.2f to 0.42f, 0.46f to 0.33f), tierHeight = 0.38f)
                blob(Point3(0f, 0.86f, 0f), 0.15f, 0.15f, 0.15f, seed = 3, bump = 0.06f, rings = 5, segments = 8)
            }
        }

        TreeForm.Puffy -> {
            paint(bark) {
                tube(Point3(0f, 0.06f, 0f), Point3(0f, 0.42f, 0f), 0.075f, 0.055f, segments = 7)
                tube(Point3(0f, 0.3f, 0f), Point3(0.14f, 0.46f, 0.04f), 0.035f, 0.025f, segments = 5)
            }
            paint(foliage) {
                blob(Point3(0f, 0.64f, 0f), 0.34f, 0.3f, 0.34f, seed = 11, bump = 0.08f, rings = 6, segments = 10)
                blob(Point3(0.2f, 0.52f, 0.12f), 0.2f, 0.18f, 0.2f, seed = 5, bump = 0.08f, rings = 5, segments = 8)
                blob(
                    Point3(-0.22f, 0.54f, -0.06f),
                    0.21f,
                    0.19f,
                    0.21f,
                    seed = 7,
                    bump = 0.08f,
                    rings = 5,
                    segments = 8,
                )
                blob(Point3(0.02f, 0.84f, -0.04f), 0.2f, 0.16f, 0.2f, seed = 9, bump = 0.08f, rings = 5, segments = 8)
            }
        }

        TreeForm.TallPuffy -> {
            paint(bark) { tube(Point3(0f, 0.06f, 0f), Point3(0f, 0.56f, 0f), 0.065f, 0.05f, segments = 7) }
            paint(foliage) {
                blob(Point3(0f, 0.66f, 0f), 0.27f, 0.22f, 0.27f, seed = 13, bump = 0.07f, rings = 6, segments = 10)
                blob(Point3(0f, 0.88f, 0f), 0.18f, 0.15f, 0.18f, seed = 17, bump = 0.07f, rings = 5, segments = 8)
            }
        }
    }
    return shape.build()
}

/**
 * Soft stacked tiers round the trunk: each a rounded cone with a turned-under lip, standing at its (base, radius) in
 * [tiers] and [tierHeight] tall.
 */
private fun ShapeBuilder.tiers(tiers: List<Pair<Float, Float>>, tierHeight: Float) {
    for ((base, radius) in tiers) {
        lathe(
            Point3(0f, 0f, 0f),
            listOf(
                0f to base + 0.01f,
                radius * 0.7f to base - 0.015f,
                radius to base + 0.035f,
                radius * 0.82f to base + tierHeight * 0.3f,
                radius * 0.42f to base + tierHeight * 0.68f,
                radius * 0.12f to base + tierHeight * 0.92f,
                0f to base + tierHeight,
            ),
            segments = 13,
        )
    }
}
