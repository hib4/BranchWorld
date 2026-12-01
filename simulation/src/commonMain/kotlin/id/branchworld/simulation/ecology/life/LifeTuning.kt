package id.branchworld.simulation.ecology.life

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.ecology.environment.DayLength
import id.branchworld.simulation.terrain.Biome

// Tuning for the living sandbox (rules v12). Changing any value changes every v12 history's replay.

internal const val MeadowSeed = 60
internal const val SettleTicks = 240L
internal const val HunterSettleTicks = 400L
internal const val WolfSettleTicks = 1800L
internal const val RabbitSight = 9
internal const val DeerSight = 11
internal const val FoxSight = 9
internal const val WolfSight = 11
internal const val Hearing = 4
internal const val ThumpReach = 6
internal const val AlarmTicks = 30L
internal const val HeardTicks = 20L
internal const val RefugeReach = 10
internal const val ChaseRange = 5
internal const val GiveUpStamina = 150
/** A hunter sets out only with this much stamina (packs too from rules v14). */
internal const val HuntStamina = 400
internal const val SprintFloor = 120
internal const val PackHuntTicks = 90L
internal const val SoloHuntTicks = 70L
internal const val SoloRecovery = 200L
internal const val EscapeTicks = 10L
internal const val ScanEvery = 3L
internal const val PackReach = 10
internal const val PackLimit = 6
internal const val LoneSearch = 22
internal const val Territory = 14
internal const val HungryTerritory = 30
internal const val HowlTicks = 40L
internal const val DigTicks = 40L
internal const val CourtTicks = 12L
internal const val MaleRest = 120L
internal const val WarrenSpacing = 4
internal const val WarrenRange = 10
internal const val FreshGrass = 25
internal const val RabbitMeatWolf = 380
internal const val RabbitMeatFox = 420
internal const val DeerMeat = 3000
internal const val PackRabbitMeat = 900
internal const val BoomFloor = 12
internal const val CrashFloor = 10
internal const val RidgeTwice = 4
internal const val FireAlarm = 3
internal const val FieldBudget = 10
internal const val CachedFields = 128
internal const val RollHeading = 1
internal const val RollRoam = 2
internal const val RollCatch = 3
internal const val RollJink = 4
internal const val RollSide = 5
internal const val RollLitter = 6
internal const val RollSeed = 16
// Rules v14, the living land. Changing any of these changes every v14 history's replay.
/** How far around a mother the ground is counted as feeding her young. */
internal const val FoodReach = 6
/** How far around a vixen her prey is counted. */
internal const val PreyReach = 12
/** Grazed below this share of its capacity (in percent), a patch wears thin. */
internal const val WornPercent = 12
/** How long worn ground regrows slowly. */
internal const val WornTicks = 1200L
/** Worn ground regrows at one part in this many. */
internal const val WornGrowth = 3
/** A rabbit feeds a v14 pack (or a lone wolf) longer, so three wolves need about half as many a day. */
internal const val LandPackRabbitMeat = 1700
internal const val LandRabbitMeatWolf = 700
/** A v14 fox hunts once its food falls below this (berries at 480 too) and a rabbit feeds it longer. */
internal const val LandFoxHunger = 480
internal const val LandRabbitMeatFox = 700
/** A v14 fox hunts only where there are at least this many rabbits for each fox within [PreyReach]... */
internal const val FoxPreyShare = 3
/** ...unless its food has fallen below this. */
internal const val FoxDesperate = 300
/** Where there are fewer rabbits than this for each wolf within [PreyReach], a v14 pack takes deer it can see... */
internal const val WolfPreyShare = 2
/** ...unless the pack on average is this hungry; a lone wolf there waits for prey until it is. */
internal const val WolfDesperate = 400
/** Below this food a v14 wolf, or its pack on average, follows the scent of the nearest prey within [ScentReach]. */
internal const val ScentHunger = 450
internal const val ScentReach = 40
/** How often, in ticks, a hungry v14 wolf or pack leader re-reads the scent it follows. */
internal const val ScentRefresh = 30L
/** A v14 she-wolf raises pups by the prey within this reach for each wolf there, a deer counting as this many rabbits. */
internal const val WolfLitterReach = 20
internal const val DeerAsRabbits = 4
internal val PlantBiomes = setOf(Biome.Meadow, Biome.PineForest, Biome.Wetland)
internal val Headings = listOf(CreatureHeading.PositiveX, CreatureHeading.NegativeX, CreatureHeading.PositiveZ, CreatureHeading.NegativeZ)

        fun packHunger(tick: Long): Int {
            val phase = tick % DayLength
            return if (phase >= 600 || phase < 60) 560 else 360
        }
