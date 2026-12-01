package id.branchworld.game.data

import id.branchworld.game.domain.IslandSessionKey
import id.branchworld.game.domain.LIVING_WORLD_SLOT
import id.branchworld.game.domain.SHARED_WORLD_SLOT
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.terrain.TerrainKey

/** The world an atlas line refers to. */
internal fun AtlasEntry.key(): IslandSessionKey = IslandSessionKey(
    TerrainKey(seed, worldgen),
    rules,
    Chapter.entries.firstOrNull { it.code == chapter }?.takeIf {
        rules >=
            RANGE_RULES_VERSION
    },
    slot.takeIf(SHARED_WORLD_SLOT::matches),
    slot.takeIf(LIVING_WORLD_SLOT::matches),
    WorldStart.entries.firstOrNull { it.code == start },
)
