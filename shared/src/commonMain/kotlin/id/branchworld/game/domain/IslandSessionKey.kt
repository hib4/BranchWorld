package id.branchworld.game.domain

import id.branchworld.simulation.core.CIVILIZATION_RULES_VERSION
import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_LIFE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIFE_RULES_VERSION
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.SHAPING_RULES_VERSION
import id.branchworld.simulation.core.STEADY_PATH_RULES_VERSION
import id.branchworld.simulation.core.VILLAGE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.chapters.ISLAND_SEEDS
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.terrain.TerrainKey

internal val SHARED_WORLD_SLOT = Regex("shared-[0-9a-f]{8}\\.json")

/** A living world's own save slot, numbered from the profile. */
internal val LIVING_WORLD_SLOT = Regex("world-[0-9]{1,9}\\.json")

/** The living island a new player's title and opening film show. It is never written to storage or the atlas. */
internal val SHOWCASE_SLOT = Regex("showcase-n?[0-9]{1,19}\\.json")

/**
 * The showcase's island, chosen by playing each gallery island begun wild (PLAN.md Experiment Ledger): the second
 * stays free of fire for at least 6,000 ticks, where the first burns twelve seconds in.
 */
internal val SHOWCASE_SEED = ISLAND_SEEDS[1]

/**
 * How far the showcase has lived before anyone sees it: the dawn of its fourth day, with rabbits, deer and foxes
 * spread across the island and about half a minute of clear sky ahead.
 */
internal const val SHOWCASE_DAWN_TICK = 3_600L

internal val ISLAND_GALLERY = ISLAND_SEEDS.map { TerrainKey(it, WATERSHED_WORLDGEN_VERSION) }

/** The gallery islands as new living worlds are made: world generator 3, twice as wide and long. */
internal val LIVING_GALLERY = ISLAND_SEEDS.map { TerrainKey(it, LARGE_WATERSHED_WORLDGEN_VERSION) }

internal data class IslandSessionKey(
    val terrain: TerrainKey,
    val rules: Int = when (terrain.worldgenVersion) {
        LARGE_WATERSHED_WORLDGEN_VERSION -> STEADY_PATH_RULES_VERSION
        WATERSHED_WORLDGEN_VERSION -> VILLAGE_RULES_VERSION
        else -> CIVILIZATION_RULES_VERSION
    },
    /** The crafted story of a rules-v10 history. The Fading Grove is implied by its seed under rules v8–v9. */
    val chapter: Chapter? = null,
    val sharedSlot: String? = null,
    /** A living world's own slot. */
    val worldSlot: String? = null,
    /** How a new living world begins; a living world opened without saying begins as empty land. */
    val start: WorldStart? = if (rules >= LIFE_RULES_VERSION) WorldStart.Empty else null,
) {
    /** Rules v12: a freeform living world rather than a story or an earlier sandbox. */
    val living: Boolean get() = rules >= LIFE_RULES_VERSION

    val story: Chapter? get() = chapter ?: Chapter.FadingGrove.takeIf {
        rules in SHAPING_RULES_VERSION..VILLAGE_RULES_VERSION && terrain == ISLAND_GALLERY.first()
    }

    val sandbox: Boolean get() = rules >= RANGE_RULES_VERSION && chapter == null
    val isShared: Boolean get() = sharedSlot != null

    /** The never-saved living island behind a new player's title; see [showcase]. */
    val isShowcase: Boolean get() = worldSlot?.let(SHOWCASE_SLOT::matches) == true

    /** The island's own save slot in the World Atlas. */
    val slot: String get() {
        sharedSlot?.let { return it }
        worldSlot?.let { return it }
        val seed = if (terrain.seed < 0) "n${-(terrain.seed + 1)}" else terrain.seed.toString()
        return when {
            living -> "world-$seed.json"

            chapter == Chapter.LastCrossing -> "story-last-crossing.json"

            chapter == Chapter.EmberSeason -> "story-ember-season.json"

            story == Chapter.FadingGrove && rules == VILLAGE_RULES_VERSION -> "story-fading-grove.json"

            // Rules-v11 sandboxes have their own slot, so islands shaped under earlier rules keep theirs.
            sandbox && rules >= FIRE_RULES_VERSION -> "sandbox-$seed-w${terrain.worldgenVersion}-r$rules.json"

            sandbox -> "sandbox-$seed-w${terrain.worldgenVersion}.json"

            else -> "island-$seed-w${terrain.worldgenVersion}-r$rules.json"
        }
    }

    companion object {
        fun sandbox(seed: Long) = IslandSessionKey(TerrainKey(seed, WATERSHED_WORLDGEN_VERSION), FIRE_RULES_VERSION)

        fun living(seed: Long, slot: String, start: WorldStart) = IslandSessionKey(
            TerrainKey(seed, LARGE_WATERSHED_WORLDGEN_VERSION),
            STEADY_PATH_RULES_VERSION,
            worldSlot = slot,
            start = start,
        )

        /**
         * The living island a player with no worlds sees on the title and in the opening film: a gallery island begun
         * wild, with rabbits, deer and foxes living by the real rules. It is never saved.
         */
        fun showcase(seed: Long = SHOWCASE_SEED): IslandSessionKey {
            val name = if (seed < 0) "n${-(seed + 1)}" else seed.toString()
            return living(seed, "showcase-$name.json", WorldStart.Wild)
        }
    }
}
