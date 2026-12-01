package id.branchworld.simulation.projection

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.Need
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.ecology.environment.Season
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.environment.cropPerWorker
import id.branchworld.simulation.ecology.environment.rooted
import id.branchworld.simulation.ecology.environment.seasonAt
import id.branchworld.simulation.ecology.environment.soilMoisture
import id.branchworld.simulation.ecology.fire.FireState
import id.branchworld.simulation.ecology.fire.ScarKind
import id.branchworld.simulation.ecology.fire.Succession
import id.branchworld.simulation.ecology.fire.successionAt
import id.branchworld.simulation.ecology.settlement.Settlement
import id.branchworld.simulation.ecology.settlement.StructureKind
import id.branchworld.simulation.ecology.settlement.VillageState
import id.branchworld.simulation.ecology.settlement.VillageTask
import id.branchworld.simulation.ecology.terrainCell
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone
import id.branchworld.simulation.legacy.WorldState
import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.LandmarkKind
import id.branchworld.simulation.terrain.TerrainMap
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

class WorldRenderSource(
    val terrain: TerrainMap,
    val poses: StateFlow<WorldRenderProjection>,
    /** Rules v10: the herd's seasonal way, dry range first. Static for the island, so it is computed once. */
    val herdRoute: List<GroundPoint> = emptyList(),
    /** Taps and hovers on the world, reported by the renderer's input adapter. */
    val pointer: WorldPointer = WorldPointer(),
)

/** Rules v10 range detail: declared refuges and which range the herd is heading for (1 wet, 2 dry). */
data class RangePose(val refuges: List<Int>, val herdBound: Int)

/** Presentation data for a completed tick. Terrain remains a separate static projection. */
data class WorldRenderProjection(
    val tick: Long,
    val creatures: List<CreaturePose>,
    val forage: List<ForagePose> = emptyList(),
    val springs: List<GroundPoint> = emptyList(),
    val ecology: EcologyReadout? = null,
    val climate: ClimatePose? = null,
    val branchId: Int? = null,
    val settlements: List<SettlementPose>? = null,
    val interpolateCreatures: Boolean = false,
    val wildlife: WildlifeReadout? = null,
    val shaping: ShapingPose? = null,
    val livingEcho: LivingEchoProjection? = null,
    val ranges: RangePose? = null,
    /** Rules v11 fire, scars and fallen pines. */
    val fire: FirePose? = null,
    /** Rules v12 living world. */
    val life: LifePose? = null,
) {
    val leadRabbit: CreaturePose? get() = creatures.firstOrNull { it.species == Species.Rabbit }
}

data class GroundPoint(val x: Int, val z: Int, val elevationTwice: Int)

/** Read-only fire scene. Tiles are 2×2 cells; [FireTilePose.ground] is the tile's first cell. */
data class FirePose(
    val burning: List<FireTilePose>,
    val scars: List<ScarPose>,
    /** Pines (terrain prop index) that have fallen or are growing back, with their stage. */
    val stands: Map<Int, Succession>,
    /** Direction the wind carries fire, in eighths from east toward +z. */
    val wind: Int,
    /** Where the gathering storm will strike. */
    val storm: List<GroundPoint>,
    /** The most recent lightning and how many ticks ago it struck, while it is still visible. */
    val lightning: GroundPoint?,
    val lightningAge: Int,
)

data class FireTilePose(val tile: Int, val ground: GroundPoint, val intensity: Int)
data class ScarPose(val tile: Int, val ground: GroundPoint, val stage: Succession, val felled: Boolean)

data class SettlementPose(
    val id: Int,
    val homes: List<GroundPoint>,
    val field: GroundPoint,
    val resident: GroundPoint?,
    val waterBank: GroundPoint? = null,
    val haulingWater: Boolean = false,
    /** Rules v9 village detail; null for earlier histories. */
    val village: VillagePose? = null,
)

/** Read-only village scene: authoritative structures, stocks and each household's current work. */
data class VillagePose(
    val center: GroundPoint,
    val structures: List<StructurePose>,
    val villagers: List<VillagerPose>,
    /** Stock tiers 0..3 for the stores beside the centre. */
    val food: Int,
    val wood: Int,
    val stone: Int,
    /** Last harvest tier 0..3 shown as standing crops. */
    val harvest: Int,
)

data class StructurePose(
    val id: Int,
    val kind: StructureKind,
    val ground: GroundPoint,
    /** Construction progress in quarters, 4 when standing. */
    val stage: Int,
    val level: Int,
    val household: Int?,
    /** Rules v11: the home burned and has not yet been raised again. */
    val burned: Boolean = false,
)

data class VillagerPose(
    val id: Long,
    val household: Int,
    val body: Int,
    val task: VillageTask,
    val home: GroundPoint,
    val work: GroundPoint,
)

data class ShapingPose(
    val spent: Boolean,
    val warningAt: Long?,
    val shower: ShowerPose?,
    val retainedWater: List<WetRegionPose>,
    val rootedGroves: Int,
    val welfare: VillageWelfarePose?,
)

data class ShowerPose(val region: Int, val age: Int)
data class WetRegionPose(val region: Int, val retained: Int)

data class VillageWelfarePose(
    val water: Int,
    val unmet: Int,
    val harvest: Int,
    val firstShortage: Long?,
    val firstRecovery: Long?,
)

data class CreaturePose(
    val id: Long,
    val species: Species,
    val ground: GroundPoint,
    val heading: CreatureHeading,
    val action: CreatureAction,
    val juvenile: Boolean = false,
    val intent: WildlifeIntent? = null,
    val destination: GroundPoint? = null,
    /** Rules v12: what it is doing and why. */
    val thought: CreatureThought? = null,
    /** Rules v12: sex, reserves, pack and pace. */
    val life: CreatureLifePose? = null,
)

enum class WildlifeIntent { Forage, Browse, Berries, Water, Shelter, Range, Refuge, Prey, Meet, Roam }

data class WildlifeMoment(
    val tick: Long,
    val id: Long,
    val species: Species,
    val kind: WildlifeMilestone,
    val ground: GroundPoint,
)

data class WildlifeReadout(val foxes: Int, val catches: Long, val moments: List<WildlifeMoment>)

data class ForagePose(
    val id: Int,
    val kind: ForageKind,
    val ground: GroundPoint,
    val biomassTier: Int,
    val planted: Boolean = false,
    /** Rules v14: grazed to the roots and slow to regrow. */
    val worn: Boolean = false,
)

data class ClimatePose(
    val day: Long,
    val isDaylight: Boolean,
    val weather: Weather,
    val daylight: Float,
    val dayPhase: Float = 0f,
    val watershed: WatershedPose? = null,
) {
    val isStorm: Boolean get() = weather == Weather.Rain && watershed?.season == Season.Wet
}

data class WatershedPose(val season: Season, val recharge: Int, val bankConditions: Map<LandmarkKind, BankCondition>)

enum class BankCondition { Parched, Holding, Recharged }

data class EcologyReadout(val rabbits: Int, val deer: Int, val forage: Int, val births: Long, val deaths: Long)

fun WorldState.renderProjection(
    previous: WorldRenderProjection? = null,
    terrain: TerrainMap? = null,
): WorldRenderProjection {
    val rabbit = previous?.leadRabbit
    val heading = when {
        rabbit == null -> CreatureHeading.PositiveZ
        bunnyCell.x > rabbit.ground.x -> CreatureHeading.PositiveX
        bunnyCell.x < rabbit.ground.x -> CreatureHeading.NegativeX
        bunnyCell.z > rabbit.ground.z -> CreatureHeading.PositiveZ
        bunnyCell.z < rabbit.ground.z -> CreatureHeading.NegativeZ
        else -> rabbit.heading
    }
    val ground = bunnyCell.project(terrain)
    val moving = rabbit != null && rabbit.ground != ground
    val action = if (moving) CreatureAction.Walking else CreatureAction.Idle
    return WorldRenderProjection(tick, listOf(CreaturePose(bunnyId, Species.Rabbit, ground, heading, action)))
}

private const val LIGHTNING_SHOWN = 16L

fun EcologyState.renderProjection(terrain: TerrainMap) = WorldRenderProjection(
    tick = tick,
    creatures = creatures.map { creaturePose(it, terrain) },
    forage = patches.map {
        ForagePose(
            it.id,
            it.kind,
            it.cell.project(terrain),
            (it.biomass * 4 + it.capacity - 1) / it.capacity,
            it.planted,
            it.wornUntil > tick,
        )
    },
    springs = springs.map { it.project(terrain) },
    ranges = habitat?.let { RangePose(it.refuges.map { refuge -> refuge.region }, it.herd.bound) },
    fire = fire?.let { firePose(it, terrain) },
    ecology = EcologyReadout(
        creatures.count { it.species == Species.Rabbit },
        creatures.count { it.species == Species.Deer },
        patches.sumOf { it.biomass },
        ledger.births,
        ledger.deaths,
    ),
    climate = environment?.let {
        climatePose(tick, it.weather).copy(
            watershed = it.recharge?.let { recharge ->
                watershedPose(terrain, recharge)
            },
        )
    },
    settlements = settlements?.sites?.map { site ->
        val village = settlements.village
        if (village != null) return@map villagePose(site, village, terrain)
        SettlementPose(
            site.id,
            site.lots.take(site.homes).map { it.project(terrain) },
            site.field.project(terrain),
            site.center.takeIf { site.residents > 0 }?.project(terrain),
            site.welfare?.bank?.project(terrain),
            site.residents > 0 && (site.welfare?.unmet ?: 0) > 0,
        )
    },
    shaping = shaping?.let { shape ->
        ShapingPose(
            shape.spent,
            shape.warningAt,
            shape.shower?.let {
                ShowerPose(it.region, (tick - it.startedAt).toInt())
            },
            shape.pools.map { WetRegionPose(it.region, it.retained) },
            patches.count { it.rooted() },
            settlements?.sites?.firstOrNull()?.welfare?.let {
                VillageWelfarePose(it.water, it.unmet, it.cropYield, it.firstShortage, it.firstRecovery)
            },
        )
    },
    life = lifePose(terrain),
    wildlife = wildlife?.let { history ->
        WildlifeReadout(
            creatures.count { it.species == Species.Fox },
            history.catches,
            history.events.map {
                WildlifeMoment(it.tick, it.id, it.species, it.kind, it.cell.project(terrain))
            },
        )
    },
)

private fun EcologyState.villagePose(site: Settlement, village: VillageState, terrain: TerrainMap): SettlementPose {
    val households = village.active(site.id)
    val structures = village.structures.filter { it.siteId == site.id }
    val occupied = households.mapNotNull { household ->
        structures.firstOrNull { it.id == household.home }?.let {
            it.id to
                household.id
        }
    }.toMap()
    val homes = structures.filter { it.kind == StructureKind.Home && it.completedAt != null && it.id in occupied }
    val underway = village.underway(site.id)
    val fields = village.fields(site.id).map { it.cell }.ifEmpty { listOf(site.field) }
    val local = patches.filter { terrain.grid.region(it.cell) == terrain.grid.region(site.center) }
    fun nearest(kind: ForageKind) = local.filter { it.kind == kind && !it.planted }
        .sortedWith(
            compareBy<ForagePatch> {
                abs(it.cell.x - site.center.x) + abs(it.cell.z - site.center.z)
            }.thenBy { it.id },
        )
        .map { it.cell }
    val meadow = nearest(ForageKind.Meadow)
    val browse = nearest(ForageKind.Browse)
    val quarry = quarryCell(site.center, terrain)
    val villagers = buildList {
        for (household in households) {
            val home = structures.firstOrNull { it.id == household.home }?.cell ?: site.center
            // At most two figures per household keep the scene readable on phones.
            for (member in 0..<minOf(household.members, 2)) {
                val pick = household.id + member
                val work = when (household.task) {
                    VillageTask.Farming -> fields[pick % fields.size]
                    VillageTask.Gathering -> meadow.getOrNull(pick % maxOf(1, minOf(3, meadow.size))) ?: site.field
                    VillageTask.Woodcutting -> browse.getOrNull(pick % maxOf(1, minOf(3, browse.size))) ?: site.center
                    VillageTask.Quarrying -> quarry ?: site.center
                    VillageTask.Building, VillageTask.Settling -> underway?.cell ?: home
                    VillageTask.HaulingWater -> checkNotNull(site.welfare).bank
                    VillageTask.Idle -> home
                }
                add(
                    VillagerPose(
                        household.id * 8L + member,
                        household.id,
                        (household.name + member) % 3,
                        household.task,
                        home.project(terrain),
                        work.project(terrain),
                    ),
                )
            }
        }
    }
    fun tier(amount: Int, full: Int) = when {
        amount <= 0 -> 0
        amount < full / 3 -> 1
        amount < full -> 2
        else -> 3
    }
    return SettlementPose(
        site.id,
        homes.map { it.cell.project(terrain) },
        site.field.project(terrain),
        null,
        site.welfare?.bank?.project(terrain),
        households.isNotEmpty() && (site.welfare?.unmet ?: 0) > 0,
        VillagePose(
            site.center.project(terrain),
            structures.map {
                StructurePose(
                    it.id,
                    it.kind,
                    it.cell.project(terrain),
                    if (it.complete) 4 else (it.progress * 4 / it.required).coerceIn(0, 3),
                    it.level,
                    occupied[it.id],
                    burned = it.burnedAt != null && !it.complete,
                )
            },
            villagers,
            tier(site.food, site.residents * 6),
            tier(site.wood, 24),
            tier(site.stone, 12),
            tier(site.welfare?.cropYield ?: 0, maxOf(1, site.residents * 2)),
        ),
    )
}

/** Nearest upland rock to a settlement, where its masons quarry. */
private fun quarryCell(center: GridCell, terrain: TerrainMap): GridCell? {
    var best: GridCell? = null
    var bestDistance = Int.MAX_VALUE
    for (dz in -12..12) {
        for (dx in -12..12) {
            val distance = abs(dx) + abs(dz)
            if (distance > 12 || distance >= bestDistance) continue
            val ground = terrain.cellAt(center.x + dx, center.z + dz) ?: continue
            if (!ground.walkable || ground.biome != Biome.RockyUpland) continue
            best = GridCell(center.x + dx, center.z + dz)
            bestDistance = distance
        }
    }
    return best
}

internal fun climatePose(tick: Long, weather: Weather): ClimatePose {
    val phase = tick % DAY_LENGTH
    val daylight = minOf((phase + 60f) / 120f, (660f - phase) / 120f).coerceIn(0f, 1f)
    val dawn = ((phase - 1140f) / 120f).coerceIn(0f, 0.5f)
    return ClimatePose(
        tick / DAY_LENGTH + 1,
        phase < DAY_LENGTH / 2,
        weather,
        maxOf(daylight, dawn),
        phase.toFloat() / DAY_LENGTH,
    )
}

fun GridCell.project(terrain: TerrainMap?) = GroundPoint(x, z, terrain?.terrainCell(this)?.elevationTwice ?: 0)

private val FORAGE_BIOMES = setOf(Biome.Meadow, Biome.PineForest)

private fun EcologyState.creaturePose(animal: Creature, terrain: TerrainMap) = CreaturePose(
    animal.id, animal.species, animal.cell.project(terrain), animal.heading, animal.action,
    juvenile = animal.wildlife != null && tick < animal.matureAt,
    intent = animal.wildlife?.let { intentOf(animal) },
    destination = animal.goal?.cell?.takeIf { animal.wildlife != null }?.project(terrain),
    thought = thought(animal),
    life = animal.lifePose(),
)

/** Where a wild animal's current goal is taking it, as the interface names it. */
private fun EcologyState.intentOf(animal: Creature): WildlifeIntent = when (animal.goal?.need) {
    Need.Food -> when (animal.species) {
        Species.Fox, Species.Wolf -> WildlifeIntent.Berries

        Species.Deer, Species.Rabbit -> {
            val browse = patches.any { it.cell == animal.goal.cell && it.kind == ForageKind.Browse }
            if (browse) WildlifeIntent.Browse else WildlifeIntent.Forage
        }
    }

    Need.Water -> WildlifeIntent.Water

    Need.Rest -> WildlifeIntent.Shelter

    Need.Flee -> WildlifeIntent.Refuge

    Need.Hunt -> WildlifeIntent.Prey

    Need.Meet -> WildlifeIntent.Meet

    Need.Roam -> WildlifeIntent.Range

    else -> WildlifeIntent.Roam
}

private fun EcologyState.firePose(burning: FireState, terrain: TerrainMap): FirePose {
    val strike = chronicle?.events?.lastOrNull { it.kind == WorldEventKind.Lightning }
        ?.takeIf { tick - it.tick < LIGHTNING_SHOWN }
    return FirePose(
        burning.burning.map {
            FireTilePose(it.tile, terrain.grid.tileCell(it.tile).project(terrain), (it.fuel / 60).coerceIn(1, 4))
        },
        burning.scars.map {
            ScarPose(
                it.tile,
                terrain.grid.tileCell(it.tile).project(terrain),
                successionAt(tick - it.at),
                it.kind == ScarKind.Felled,
            )
        },
        burning.stands.associate { it.prop to successionAt(tick - it.at) },
        burning.wind,
        burning.strikes.map { terrain.grid.tileCell(it.tile).project(terrain) },
        strike?.cell?.project(terrain),
        strike?.let { (tick - it.tick).toInt() } ?: 0,
    )
}

/** How each landmark's drinking bank stands this season, read from the soil moisture of the meadow around it. */
private fun EcologyState.watershedPose(terrain: TerrainMap, recharge: Int): WatershedPose {
    val landmarks = checkNotNull(terrain.watershed).landmarks
    return WatershedPose(
        seasonAt(tick),
        recharge,
        landmarks.associate { landmark ->
            val moisture = bankMoisture(terrain, GridCell(landmark.x, landmark.z), recharge)
            landmark.kind to when (cropPerWorker(moisture)) {
                1 -> BankCondition.Parched
                2 -> BankCondition.Holding
                else -> BankCondition.Recharged
            }
        },
    )
}

private fun bankMoisture(terrain: TerrainMap, center: GridCell, recharge: Int): Int {
    var sum = 0
    var sampled = 0
    for (dz in -4..4) {
        for (dx in -4..4) {
            if (abs(dx) + abs(dz) > 4) continue
            val cell = GridCell(center.x + dx, center.z + dz)
            val ground = terrain.cellAt(cell.x, cell.z) ?: continue
            if (!ground.walkable || ground.biome !in FORAGE_BIOMES) continue
            sum += terrain.soilMoisture(cell, recharge)
            sampled++
        }
    }
    return if (sampled > 0) sum / sampled else recharge
}
