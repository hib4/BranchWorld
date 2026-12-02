package id.branchworld.game.domain.names

import id.branchworld.simulation.core.SplitMix64

/** Given names for the first animals of a world, before the rest are named from a stem and an ending. */
private val FOUNDERS = listOf(
    "Clover", "Bramble", "Pippin", "Thistle", "Alder", "Wren", "Fern", "Russet",
    "Ember", "Sorrel", "Juniper", "Tansy", "Bracken", "Nettle", "Sedge", "Poppy",
    "Rook", "Finch", "Pebble", "Briony", "Yarrow", "Teasel", "Cobble", "Burdock",
    "Heather", "Kestrel", "Marigold", "Barley", "Acorn", "Larch", "Dusk", "Hollyhock",
)
private val STEMS = listOf(
    "Ash", "Beech", "Birch", "Briar", "Brook", "Fawn", "Frost", "Hazel",
    "Lark", "Meadow", "Mist", "Moss", "Rain", "Reed", "Rowan", "Willow",
    "Elm", "Fen", "Flint", "Gorse", "Heath", "Holly", "Ivy", "Linden",
    "Marsh", "Oak", "Pine", "Quill", "Sage", "Sloe", "Thorn", "Vale",
)
private val ENDINGS = listOf(
    "bud", "foot", "leaf", "light", "root", "spring", "step", "tail",
    "burr", "dapple", "ear", "fleck", "hop", "shade", "tuft", "whisk",
)

/** Odd, so stepping by it visits every stem-and-ending pair once before any repeats. */
private const val PAIR_STRIDE = 197

/**
 * The names of one world's animals, drawn from [seed]. Presentation only: names never enter the simulation, and the
 * same seed names the same animal alike on every platform. A world's first animals take given names in an order of
 * their own; later ones take a stem and an ending, every pair used once before any name repeats.
 */
internal class CreatureNames(seed: Long) {
    private val founders: List<String>
    private val pairOffset: Int

    init {
        val random = SplitMix64(seed.toULong())
        val shuffled = FOUNDERS.toMutableList()
        for (index in shuffled.lastIndex downTo 1) {
            val other = random.nextBounded(index + 1)
            shuffled[index] = shuffled[other].also { shuffled[other] = shuffled[index] }
        }
        founders = shuffled
        pairOffset = random.nextBounded(STEMS.size * ENDINGS.size)
    }

    fun of(id: Long): String {
        if (id in 1L..founders.size.toLong()) return founders[id.toInt() - 1]
        val index = (id - founders.size - 1).coerceAtLeast(0)
        val pairs = STEMS.size * ENDINGS.size
        val pair = ((index % pairs) * PAIR_STRIDE + pairOffset).mod(pairs)
        return STEMS[pair % STEMS.size] + ENDINGS[pair / STEMS.size]
    }

    companion object {
        /** The seed for a world's names: its island, and which of the player's worlds it is. */
        fun seedOf(islandSeed: Long, slot: String): Long {
            var mixed = islandSeed
            for (char in slot) mixed = mixed * 31 + char.code
            return mixed
        }
    }
}
