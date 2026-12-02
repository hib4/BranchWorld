package id.branchworld.game.domain.names

import id.branchworld.simulation.core.SplitMix64

private val FIRST = listOf(
    "Reed", "Willow", "Otter", "Bramble", "Fern", "Moss", "Lark", "Alder",
    "Thistle", "Wren", "Hazel", "Kestrel", "Rush", "Sorrel", "Linden", "Sedge",
    "Plover", "Bracken", "Rowan", "Teal",
)
private val LAST = listOf(
    "holm", "mere", "combe", "ford", "wick", "stead", "haven", "fell",
    "dale", "brook", "moor", "water", "shaw", "ness", "hythe", "wold",
)

/** Names for islands the gallery does not name: one per seed, the same on every platform. */
internal object IslandNames {
    fun of(seed: Long): String {
        val random = SplitMix64(seed.toULong())
        return FIRST[random.nextBounded(FIRST.size)] + LAST[random.nextBounded(LAST.size)]
    }
}
