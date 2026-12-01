package id.branchworld.simulation.ecology.chapters

import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.SHAPING_RULES_VERSION
import id.branchworld.simulation.core.VILLAGE_RULES_VERSION
import id.branchworld.simulation.ecology.range.HabitatState

/** A crafted world-story whose rules the engine applies. The Fading Grove is implied by rules v8–v9 on its seed. */
enum class Chapter(val code: Int, val seed: Long) {
    FadingGrove(1, FADING_GROVE_SEED),
    LastCrossing(2, CROSSING_SEED),

    /** Rules v11: a dry storm over the pinewoods of Heron Reach. */
    EmberSeason(3, EMBER_SEED),
    ;

    internal companion object {
        fun of(code: Int): Chapter? = entries.firstOrNull { it.code == code }
    }
}

internal const val CROSSING_SEED = 271828L

/** The chapter a history belongs to. Sandbox histories on rules v10 have none. */
internal fun chapterOf(rulesVersion: Int, seed: Long, habitat: HabitatState?): Chapter? = when {
    rulesVersion in SHAPING_RULES_VERSION..VILLAGE_RULES_VERSION -> Chapter.FadingGrove.takeIf {
        seed ==
            FADING_GROVE_SEED
    }

    rulesVersion >= RANGE_RULES_VERSION -> habitat?.chapter?.let(Chapter::of)

    else -> null
}

internal const val FADING_GROVE_SEED = 104729L

internal const val EMBER_SEED = 424242L

val ISLAND_SEEDS = listOf(FADING_GROVE_SEED, CROSSING_SEED, EMBER_SEED)
