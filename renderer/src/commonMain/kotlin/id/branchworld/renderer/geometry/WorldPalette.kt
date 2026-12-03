package id.branchworld.renderer.geometry

/**
 * Every colour the world is painted with, named by what it paints. Display colours for the clay light
 * ([id.branchworld.renderer.lighting.ClayLight]): under a clear midday sun a surface reads as its palette colour. Warm,
 * natural ground and foliage with pastel flowers and soft water, chosen together so the island reads as one handmade
 * miniature.
 */
internal object WorldPalette {
    // Ground
    val MEADOW = Rgba(0.51f, 0.74f, 0.37f)
    val MEADOW_LIGHT = Rgba(0.63f, 0.81f, 0.42f)
    val MEADOW_DEEP = Rgba(0.41f, 0.66f, 0.32f)
    val FOREST_FLOOR = Rgba(0.39f, 0.60f, 0.32f)
    val UPLAND = Rgba(0.64f, 0.74f, 0.42f)
    val HEATHER = Rgba(0.82f, 0.58f, 0.76f)
    val MOSS = Rgba(0.49f, 0.69f, 0.35f)
    val MARSH = Rgba(0.47f, 0.65f, 0.43f)
    val MUD = Rgba(0.58f, 0.50f, 0.38f)
    val SAND = Rgba(0.96f, 0.87f, 0.66f)
    val SOIL = Rgba(0.67f, 0.49f, 0.35f)
    val PATH = Rgba(0.80f, 0.66f, 0.48f)
    val CLIFF = Rgba(0.80f, 0.62f, 0.48f)
    val CLIFF_BAND = Rgba(0.70f, 0.52f, 0.42f)
    val CLIFF_LIGHT = Rgba(0.88f, 0.74f, 0.58f)

    // Stones
    val STONE = Rgba(0.76f, 0.74f, 0.79f)
    val STONE_WARM = Rgba(0.82f, 0.77f, 0.71f)
    val STONE_SHADE = Rgba(0.60f, 0.59f, 0.67f)
    val MOSS_CAP = Rgba(0.56f, 0.73f, 0.38f)

    // Water
    val SHALLOWS = Rgba(0.56f, 0.90f, 0.87f)
    val LAGOON = Rgba(0.37f, 0.78f, 0.84f)
    val SEA = Rgba(0.25f, 0.59f, 0.79f)
    val DEEP_SEA = Rgba(0.19f, 0.43f, 0.67f)
    val FOAM = Rgba(0.97f, 0.99f, 1f)

    // The sky overhead (the horizon itself is the weather's haze, CoastalLight.haze)
    val SKY_ZENITH = Rgba(0.38f, 0.63f, 0.88f)
    val SKY_ZENITH_DUSK = Rgba(0.42f, 0.45f, 0.72f)
    val SKY_ZENITH_NIGHT = Rgba(0.08f, 0.11f, 0.24f)
    val SKY_ZENITH_RAIN = Rgba(0.45f, 0.53f, 0.61f)

    // Trees
    val CONIFER = Rgba(0.27f, 0.58f, 0.43f)
    val CONIFER_LIGHT = Rgba(0.40f, 0.71f, 0.47f)
    val CONIFER_DEEP = Rgba(0.20f, 0.47f, 0.38f)
    val ROUND_LEAF = Rgba(0.42f, 0.69f, 0.33f)
    val ROUND_LEAF_LIGHT = Rgba(0.56f, 0.79f, 0.38f)
    val ROUND_LEAF_GOLD = Rgba(0.93f, 0.71f, 0.33f)
    val BLOSSOM = Rgba(0.98f, 0.77f, 0.83f)
    val BARK = Rgba(0.56f, 0.39f, 0.28f)
    val BARK_LIGHT = Rgba(0.68f, 0.50f, 0.36f)
    val HEARTWOOD = Rgba(0.90f, 0.76f, 0.54f)
    val CHAR = Rgba(0.32f, 0.27f, 0.26f)

    // Small plants
    val SHRUB = Rgba(0.35f, 0.62f, 0.34f)
    val SHRUB_LIGHT = Rgba(0.50f, 0.75f, 0.38f)
    val BERRY = Rgba(0.88f, 0.27f, 0.38f)
    val TUFT = Rgba(0.46f, 0.73f, 0.33f)
    val TUFT_TIP = Rgba(0.74f, 0.89f, 0.47f)
    val REED = Rgba(0.55f, 0.71f, 0.36f)
    val CATTAIL = Rgba(0.55f, 0.36f, 0.25f)
    val FLOWER_PINK = Rgba(0.98f, 0.67f, 0.77f)
    val FLOWER_BUTTER = Rgba(1f, 0.88f, 0.45f)
    val FLOWER_WHITE = Rgba(0.99f, 0.97f, 0.93f)
    val FLOWER_LILAC = Rgba(0.79f, 0.67f, 0.95f)
    val FLOWER_CORAL = Rgba(1f, 0.58f, 0.47f)
    val FLOWER_HEART = Rgba(1f, 0.80f, 0.33f)
    val CAP_RED = Rgba(0.91f, 0.31f, 0.29f)
    val CAP_BROWN = Rgba(0.74f, 0.52f, 0.35f)
    val CAP_DOT = Rgba(1f, 0.96f, 0.88f)
    val STALK = Rgba(0.97f, 0.92f, 0.82f)

    // Animals
    val RABBIT_COAT = Rgba(0.95f, 0.89f, 0.79f)
    val RABBIT_CREAM = Rgba(1f, 0.97f, 0.92f)
    val RABBIT_EAR = Rgba(0.98f, 0.71f, 0.75f)
    val RABBIT_NOSE = Rgba(0.95f, 0.56f, 0.63f)
    val FOX_COAT = Rgba(0.96f, 0.57f, 0.21f)
    val FOX_WHITE = Rgba(1f, 0.96f, 0.90f)
    val FOX_SOCK = Rgba(0.35f, 0.25f, 0.23f)
    val WOLF_COAT = Rgba(0.45f, 0.46f, 0.51f)
    val WOLF_PALE = Rgba(0.74f, 0.75f, 0.79f)
    val WOLF_DARK = Rgba(0.30f, 0.30f, 0.35f)
    val DEER_COAT = Rgba(0.64f, 0.40f, 0.25f)
    val DEER_CREAM = Rgba(0.97f, 0.89f, 0.75f)
    val DEER_ANTLER = Rgba(0.91f, 0.81f, 0.63f)
    val EYE = Rgba(0.13f, 0.11f, 0.13f)
    val EYE_SHINE = Rgba(1f, 1f, 1f)
    val NOSE = Rgba(0.20f, 0.15f, 0.16f)
    val BLUSH = Rgba(0.99f, 0.66f, 0.66f)

    // Homes and marks on the ground
    val WARREN_EARTH = Rgba(0.69f, 0.53f, 0.38f)
    val BURROW = Rgba(0.24f, 0.17f, 0.15f)
    val CONTACT_SHADOW = Rgba(0.16f, 0.22f, 0.18f)
}

/** [this] colour multiplied by [factor], alpha kept: shade baked into vertex colours. */
internal operator fun Rgba.times(factor: Float) = Rgba(r * factor, g * factor, b * factor, a)

/**
 * Soft ambient occlusion baked into a shape: darker toward its base and where its surface faces down, so forms sit
 * on the ground and read as solid without screen-space effects. [height] is how far up the shape (0 at the bottom,
 * 1 at the top) a vertex sits.
 */
internal fun Rgba.occluded(height: Float, normalY: Float, strength: Float = 0.28f): Rgba {
    val low = 1f - height.coerceIn(0f, 1f)
    val under = (-normalY).coerceIn(0f, 1f)
    return this * (1f - strength * (0.6f * low * low + 0.4f * under))
}
