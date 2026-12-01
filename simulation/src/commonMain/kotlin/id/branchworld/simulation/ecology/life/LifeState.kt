package id.branchworld.simulation.ecology.life

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LIVING_LAND_RULES_VERSION
import id.branchworld.simulation.core.mix64
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.terrain.TerrainGrid
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** How a new living world begins. */
@Serializable
enum class WorldStart(val code: Int) {
    /** Terrain and its wild plants; every animal comes from the player. */
    Empty(1),

    /** A starter ecosystem of rabbits, deer and foxes. Wolves are left for the player to bring. */
    Wild(2),
}

@Serializable
enum class Sex(internal val code: Int) { Female(1), Male(2) }

/** Where a rules-v12 creature came from. */
@Serializable
enum class Origin(val code: Int) { Seeded(1), Placed(2), Born(3) }

/** What the player can plant. */
@Serializable
enum class PlantKind(val code: Int) {
    /** A young pine. Once rooted it shelters animals and browsers feed on it. */
    Tree(1),

    /** A patch of grass that rabbits and deer graze. */
    Meadow(2),
}

/** Most stamina a creature can hold; sprinting spends it and walking restores it. */
internal const val MAX_STAMINA = 1000

/** Centi-cells a stride needs: 100 for an orthogonal step, 141 for a diagonal. */
internal const val ORTHOGONAL_STRIDE = 100
internal const val DIAGONAL_STRIDE = 141

@Serializable
data class CreatureLife(
    val sex: Sex,
    val origin: Origin,
    val stamina: Int = MAX_STAMINA,
    /** Progress toward the next cell, in centi-cells. */
    val stride: Int = 0,
    /** The predator this animal is running from, or 0. */
    val threat: Long = 0,
    val alarmUntil: Long = 0,
    /** The alarm came from a neighbour's thump rather than the animal's own eyes; heard alarms are not passed on. */
    val heard: Boolean = false,
    /** The wolf pack this animal belongs to, or 0. */
    val packId: Int = 0,
    /** Digging, howling or courting holds the animal until this tick. */
    val busyUntil: Long = 0,
    /** A carrying mother gives birth on this tick; 0 when not carrying. */
    val pregnantUntil: Long = 0,
    /** The tick the current hunt or flight began, or 0. */
    val chaseFrom: Long = 0,
    val kills: Int = 0,
    val litters: Int = 0,
)

/** A wolf pack: its den, territory and the prey it hunts together. */
@Serializable
data class Pack(
    val id: Int,
    val formedAt: Long,
    val den: GridCell,
    val target: Long = 0,
    val huntFrom: Long = 0,
    val lastKillAt: Long = -1,
)

/** A rabbit warren: safety, a nursery and a place to rest. */
@Serializable
data class Warren(val cell: GridCell, val dugAt: Long)

/** The last low and high count of a species, for booms and crashes. */
@Serializable
data class Census(val species: Species, val low: Int, val high: Int)

@Serializable
@OptIn(ExperimentalSerializationApi::class)
data class LifeState(
    val start: WorldStart,
    /** Animals the player set down, plus the Wild starters. */
    val placed: Long = 0,
    val removed: Long = 0,
    /** Plants the player has planted and later cleared. */
    val planted: Int = 0,
    val cleared: Int = 0,
    val packs: List<Pack> = emptyList(),
    val nextPackId: Int = 1,
    val warrens: List<Warren> = emptyList(),
    val census: List<Census> = emptyList(),
    /** One-shot milestones already recorded, as a bit set. */
    val firsts: Int = 0,
    /** The living-world rule set when it is v14 or later; 0 (never written) for v12 and v13, whose bytes stay as they were. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val rules: Int = 0,
)

internal const val CENSUS_INTERVAL = 600L

/**
 * How much life one island holds. Rules v12 islands use [Classic]; rules v13 islands, with four times the land, use
 * [Large]. Distances creatures see, hear and travel are in cells, and a cell keeps its size, so only the room changes.
 * (E-L5: widening the hungry pack's range to 45 cells on the large island led wolves away from their prey to starve.)
 */
internal class LifeLimits private constructor(
    private val rabbits: Int,
    private val deer: Int,
    private val foxes: Int,
    private val wolves: Int,
    val island: Int,
    val packs: Int,
    val warrens: Int,
    val planted: Int,
    val loneSearch: Int,
    val hungryTerritory: Int,
    /** The Wild start: rabbits, deer and foxes already living on the island. */
    val wildStart: List<Pair<Species, Int>>,
) {
    fun of(species: Species) = when (species) {
        Species.Rabbit -> rabbits
        Species.Deer -> deer
        Species.Fox -> foxes
        Species.Wolf -> wolves
    }

    companion object {
        /** Rules v12. Provisional until the measured performance experiment (E-L1). */
        val CLASSIC = LifeLimits(
            40, 14, 8, 12, island = 80, packs = 8, warrens = 24, planted = 192,
            loneSearch = LONE_SEARCH, hungryTerritory = HUNGRY_TERRITORY,
            wildStart = listOf(Species.Rabbit to 8, Species.Deer to 4, Species.Fox to 2),
        )

        /** Rules v13. Provisional, measured in E-L4. */
        val LARGE = LifeLimits(
            80, 28, 16, 24, island = 160, packs = 12, warrens = 48, planted = 384,
            loneSearch = LONE_SEARCH, hungryTerritory = HUNGRY_TERRITORY,
            wildStart = listOf(Species.Rabbit to 14, Species.Deer to 7, Species.Fox to 3),
        )

        /**
         * Rules v14. Food now sets how many young are born, so these are a ceiling for the step's cost, not the usual
         * size of a population. Provisional, measured in E-L6.
         */
        val LAND = LifeLimits(
            140, 40, 20, 28, island = 220, packs = 12, warrens = 64, planted = 384,
            loneSearch = LONE_SEARCH, hungryTerritory = HUNGRY_TERRITORY,
            wildStart = listOf(Species.Rabbit to 14, Species.Deer to 7, Species.Fox to 3),
        )

        fun of(grid: TerrainGrid, rules: Int = 0) = when {
            rules >= LIVING_LAND_RULES_VERSION -> LAND
            grid == TerrainGrid.LARGE -> LARGE
            else -> CLASSIC
        }
    }
}

/** Rules v12 population limit of a species on a classic island. */
internal fun Species.lifeLimit() = LifeLimits.CLASSIC.of(this)

/** What each predator hunts in rules v12. */
internal fun Species.prey(): Set<Species> = when (this) {
    Species.Fox -> FOX_PREY
    Species.Wolf -> WOLF_PREY
    else -> emptySet()
}

private val FOX_PREY = setOf(Species.Rabbit)
private val WOLF_PREY = setOf(Species.Rabbit, Species.Deer)

internal val Species.predator get() = this == Species.Fox || this == Species.Wolf

/** Male on even ids, female on odd: two animals set down one after the other always make a pair. */
internal fun sexOf(id: Long) = if (id % 2L == 0L) Sex.Male else Sex.Female

/** Centi-cells per tick for a walk, a stalk and a sprint. */
internal data class Gait(val walk: Int, val stalk: Int, val sprint: Int, val sprintCost: Int, val recovery: Int)

internal val Species.gait get() = when (this) {
    Species.Rabbit -> Gait(walk = 45, stalk = 30, sprint = 96, sprintCost = 22, recovery = 9)
    Species.Deer -> Gait(walk = 35, stalk = 25, sprint = 95, sprintCost = 10, recovery = 6)
    Species.Fox -> Gait(walk = 40, stalk = 25, sprint = 88, sprintCost = 12, recovery = 6)
    Species.Wolf -> Gait(walk = 45, stalk = 25, sprint = 100, sprintCost = 8, recovery = 5)
}

/** Octile distance in tenths of a cell: 10 per orthogonal step and 14 per diagonal. */
internal fun octile(a: GridCell, b: GridCell): Int {
    val dx = abs(a.x - b.x)
    val dz = abs(a.z - b.z)
    return 10 * max(dx, dz) + 4 * min(dx, dz)
}

/** Steps on an eight-way grid. */
internal fun chebyshev(a: GridCell, b: GridCell) = max(abs(a.x - b.x), abs(a.z - b.z))

/**
 * A counter-based roll in 0 until [bound] for one decision. It depends only on the world seed, the tick, the creature
 * and the purpose, so placing an animal on one side of the island never reshuffles a decision on the other.
 */
internal fun lifeRoll(seed: Long, tick: Long, id: Long, purpose: Int, bound: Int): Int {
    val mixed = mix64(
        seed.toULong() xor LIFE_SALT xor mix64(
            tick.toULong() * 0x9e3779b97f4a7c15uL xor
                (id.toULong() shl 8) xor purpose.toULong(),
        ),
    )
    return (mixed % bound.toULong()).toInt()
}

private const val LIFE_SALT = 0x3c6ef372fe94f82buL
