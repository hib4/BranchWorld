package id.branchworld.simulation.core

// Every rule set and world generator a save can name. Old versions keep replaying exactly, so a value here is never
// reused or changed; a new rule set takes the next number.

/** Rules v1: one rabbit walking the first island square. */
internal const val RULES_VERSION = 1

/** Rules v2: the same walk over generated terrain. */
internal const val TERRAIN_RULES_VERSION = 2

/** Rules v3: forage, needs and breeding for rabbits and deer. */
internal const val ECOLOGY_RULES_VERSION = 3

/** Rules v4: weather, seasons and soil moisture. */
internal const val ENVIRONMENTAL_RULES_VERSION = 4

/** Rules v5: the first settlements and their economy. */
const val CIVILIZATION_RULES_VERSION = 5

/** Rules v6: rivers, pools and banks from the drainage world generator. */
const val WATERSHED_RULES_VERSION = 6

/** Rules v7: foxes, hunting and wildlife history. */
internal const val WILDLIFE_RULES_VERSION = 7

/** Rules v8: local rain, planting and shaping of regions. */
const val SHAPING_RULES_VERSION = 8

/** Rules v9: named households, construction, petitions to the Keeper and a truthful village chronicle. */
const val VILLAGE_RULES_VERSION = 9

/**
 * Rules v10: seasonal deer ranges, the crossing between them, settlements that disturb the way and refuges the Keeper
 * can declare. Earlier rules never carry a habitat section, so their canonical bytes and hashes are unchanged.
 */
const val RANGE_RULES_VERSION = 10

/**
 * Rules v11: wildfire and regrowth. Fire moves over 2×2-cell tiles in fixed steps, with integer arithmetic and its own
 * random stream, so the wildlife sequence is never shifted by a fire draw. Earlier rules never carry a fire section.
 */
const val FIRE_RULES_VERSION = 11

/**
 * Rules v12, the living sandbox. The player creates an island, sets down animals and plants, and watches what the
 * shared rules make of them. No story, petition or village: every consequence comes from the creatures themselves.
 */
const val LIFE_RULES_VERSION = 12

/** World generator v2: drainage, rivers and landmarks. Version 1 is the original island generator. */
const val WATERSHED_WORLDGEN_VERSION = 2

/**
 * Rules v13: the living sandbox of v12 on a world-generator-3 island, twice as wide and long. Creatures, plants and fire
 * follow the same rules as v12; only the room they have changes, with population limits sized to four times the land.
 */
const val LARGE_LIFE_RULES_VERSION = 13

/**
 * Rules v14, the living land: rules v13 islands where food, not a fixed cap, sets how many young are born, grazed-out
 * ground wears thin and recovers slowly, and the island's room is a performance ceiling rather than the usual limit.
 * Marked in the state by [id.branchworld.simulation.ecology.life.LifeState.rules], so v12 and v13 bytes never change.
 */
const val LIVING_LAND_RULES_VERSION = 14

/**
 * Rules v15, the gentler climate: the living land of v14 with rain about one day in two to one shower a day instead of
 * half the time. Showers are shorter and fewer but soak in harder, so rivers and meadows hold about as much water. New
 * worlds use it; earlier worlds keep their own weather. Marked like v14 by
 * [id.branchworld.simulation.ecology.life.LifeState.rules].
 */
const val LIVING_CLIMATE_RULES_VERSION = 15

/**
 * Rules v16, steady paths: the gentler climate of v15, with animals that no longer step back and forth between two
 * cells. On one errand an animal never walks straight back into the cell it just left; when that is the only way on, it
 * pauses a moment first. A fleeing animal may also hold its ground when every way out is closer to the danger. The
 * left cell is kept in [id.branchworld.simulation.ecology.Creature.waypoint], which earlier living-world rules clear
 * every tick. New worlds use it; earlier worlds keep their own movement. Marked like v14 by
 * [id.branchworld.simulation.ecology.life.LifeState.rules].
 */
const val STEADY_PATH_RULES_VERSION = 16

/** World generator v3: the drainage island of v2, laid out on a 128-cell grid at twice the scale. */
const val LARGE_WATERSHED_WORLDGEN_VERSION = 3
