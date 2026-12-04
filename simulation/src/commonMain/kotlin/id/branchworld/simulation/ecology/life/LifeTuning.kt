package id.branchworld.simulation.ecology.life

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.terrain.Biome

// Tuning for the living sandbox (rules v12). Changing any value changes every v12 history's replay.

internal const val MEADOW_SEED = 60
internal const val SETTLE_TICKS = 240L
internal const val HUNTER_SETTLE_TICKS = 400L
internal const val WOLF_SETTLE_TICKS = 1800L
internal const val RABBIT_SIGHT = 9
internal const val DEER_SIGHT = 11
internal const val FOX_SIGHT = 9
internal const val WOLF_SIGHT = 11
internal const val HEARING = 4
internal const val THUMP_REACH = 6
internal const val ALARM_TICKS = 30L
internal const val HEARD_TICKS = 20L
internal const val REFUGE_REACH = 10
internal const val CHASE_RANGE = 5
internal const val GIVE_UP_STAMINA = 150

/** A hunter sets out only with this much stamina (packs too from rules v14). */
internal const val HUNT_STAMINA = 400
internal const val SPRINT_FLOOR = 120
internal const val PACK_HUNT_TICKS = 90L
internal const val SOLO_HUNT_TICKS = 70L
internal const val SOLO_RECOVERY = 200L
internal const val ESCAPE_TICKS = 10L
internal const val SCAN_EVERY = 3L
internal const val PACK_REACH = 10
internal const val PACK_LIMIT = 6
internal const val LONE_SEARCH = 22
internal const val TERRITORY = 14
internal const val HUNGRY_TERRITORY = 30
internal const val HOWL_TICKS = 40L
internal const val DIG_TICKS = 40L
internal const val COURT_TICKS = 12L
internal const val MALE_REST = 120L
internal const val WARREN_SPACING = 4
internal const val WARREN_RANGE = 10
internal const val FRESH_GRASS = 25
internal const val RABBIT_MEAT_WOLF = 380
internal const val RABBIT_MEAT_FOX = 420
internal const val DEER_MEAT = 3000
internal const val PACK_RABBIT_MEAT = 900
internal const val BOOM_FLOOR = 12
internal const val CRASH_FLOOR = 10
internal const val RIDGE_TWICE = 4
internal const val FIRE_ALARM = 3
internal const val FIELD_BUDGET = 10
internal const val CACHED_FIELDS = 128

/** Rules v16: a goal that has moved no more than two cells since the last step is still the same errand. */
internal const val SAME_ERRAND_REACH = 200

/** Rules v16: a worn-out animal that has begun resting keeps at it until its energy is back to this. */
internal const val REFRESHED_ENERGY = 360

/** Rules v16: an animal that went to drink or eat despite a threat keeps at it until its water or food is back here. */
internal const val BRAVE_WATER = 320
internal const val BRAVE_FOOD = 300
internal const val ROLL_HEADING = 1
internal const val ROLL_ROAM = 2
internal const val ROLL_CATCH = 3
internal const val ROLL_JINK = 4
internal const val ROLL_SIDE = 5
internal const val ROLL_LITTER = 6
internal const val ROLL_SEED = 16
// Rules v14, the living land. Changing any of these changes every v14 history's replay.

/** How far around a mother the ground is counted as feeding her young. */
internal const val FOOD_REACH = 6

/** How far around a vixen her prey is counted. */
internal const val PREY_REACH = 12

/** Grazed below this share of its capacity (in percent), a patch wears thin. */
internal const val WORN_PERCENT = 12

/** How long worn ground regrows slowly. */
internal const val WORN_TICKS = 1200L

/** Worn ground regrows at one part in this many. */
internal const val WORN_GROWTH = 3

/** A rabbit feeds a v14 pack (or a lone wolf) longer, so three wolves need about half as many a day. */
internal const val LAND_PACK_RABBIT_MEAT = 1700
internal const val LAND_RABBIT_MEAT_WOLF = 700

/** A v14 fox hunts once its food falls below this (berries at 480 too) and a rabbit feeds it longer. */
internal const val LAND_FOX_HUNGER = 480
internal const val LAND_RABBIT_MEAT_FOX = 700

/** A v14 fox hunts only where there are at least this many rabbits for each fox within [PREY_REACH]... */
internal const val FOX_PREY_SHARE = 3

/** ...unless its food has fallen below this. */
internal const val FOX_DESPERATE = 300

/** Where there are fewer rabbits than this for each wolf within [PREY_REACH], a v14 pack takes deer it can see... */
internal const val WOLF_PREY_SHARE = 2

/** ...unless the pack on average is this hungry; a lone wolf there waits for prey until it is. */
internal const val WOLF_DESPERATE = 400

/** Below this food a v14 wolf, or its pack on average, follows the scent of the nearest prey within [SCENT_REACH]. */
internal const val SCENT_HUNGER = 450
internal const val SCENT_REACH = 40

/** How often, in ticks, a hungry v14 wolf or pack leader re-reads the scent it follows. */
internal const val SCENT_REFRESH = 30L

/** A v14 she-wolf raises pups by the prey within this reach for each wolf there, a deer counting as this many rabbits. */
internal const val WOLF_LITTER_REACH = 20
internal const val DEER_AS_RABBITS = 4
internal val PLANT_BIOMES = setOf(Biome.Meadow, Biome.PineForest, Biome.Wetland)
internal val HEADINGS =
    listOf(CreatureHeading.PositiveX, CreatureHeading.NegativeX, CreatureHeading.PositiveZ, CreatureHeading.NegativeZ)

fun packHunger(tick: Long): Int {
    val phase = tick % DAY_LENGTH
    return if (phase >= 600 || phase < 60) 560 else 360
}
