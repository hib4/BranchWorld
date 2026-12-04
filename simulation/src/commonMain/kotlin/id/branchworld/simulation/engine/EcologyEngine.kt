package id.branchworld.simulation.engine

import id.branchworld.simulation.command.CallRainRegion
import id.branchworld.simulation.command.ClearPlant
import id.branchworld.simulation.command.CutFirebreak
import id.branchworld.simulation.command.EndorsePlan
import id.branchworld.simulation.command.PlaceCreature
import id.branchworld.simulation.command.PlacePlant
import id.branchworld.simulation.command.ProtectRegion
import id.branchworld.simulation.command.ReforestRegion
import id.branchworld.simulation.command.RemoveCreature
import id.branchworld.simulation.command.SetDestination
import id.branchworld.simulation.command.SupplementForage
import id.branchworld.simulation.command.WorldCommand
import id.branchworld.simulation.command.WorldCommands
import id.branchworld.simulation.command.living
import id.branchworld.simulation.core.CIVILIZATION_RULES_VERSION
import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.core.ECOLOGY_RULES_VERSION
import id.branchworld.simulation.core.ENVIRONMENTAL_RULES_VERSION
import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LARGE_LIFE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIFE_RULES_VERSION
import id.branchworld.simulation.core.LIVING_CLIMATE_RULES_VERSION
import id.branchworld.simulation.core.LIVING_LAND_RULES_VERSION
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.SHAPING_RULES_VERSION
import id.branchworld.simulation.core.STEADY_PATH_RULES_VERSION
import id.branchworld.simulation.core.SplitMix64
import id.branchworld.simulation.core.VILLAGE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_RULES_VERSION
import id.branchworld.simulation.core.WILDLIFE_RULES_VERSION
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.EcologyLedger
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.Intervention
import id.branchworld.simulation.ecology.InterventionResult
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.LEGACY_SPECIES
import id.branchworld.simulation.ecology.MAX_RESERVE
import id.branchworld.simulation.ecology.Need
import id.branchworld.simulation.ecology.RegionReadout
import id.branchworld.simulation.ecology.RegionalEcology
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chapters.CROSSING_SEED
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.chapters.chapterOf
import id.branchworld.simulation.ecology.chronicle.EventRef
import id.branchworld.simulation.ecology.chronicle.KeeperAct
import id.branchworld.simulation.ecology.chronicle.WorldChronicle
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.chronicle.lastAct
import id.branchworld.simulation.ecology.environment.CalledShower
import id.branchworld.simulation.ecology.environment.Environment
import id.branchworld.simulation.ecology.environment.GrowingConditions
import id.branchworld.simulation.ecology.environment.OPENING_DRY_END
import id.branchworld.simulation.ecology.environment.ShapeBlock
import id.branchworld.simulation.ecology.environment.ShapePreview
import id.branchworld.simulation.ecology.environment.ShapingState
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.environment.drinkingBank
import id.branchworld.simulation.ecology.environment.growthForSoil
import id.branchworld.simulation.ecology.environment.longestSpell
import id.branchworld.simulation.ecology.environment.rainCovers
import id.branchworld.simulation.ecology.environment.rainGround
import id.branchworld.simulation.ecology.environment.rooted
import id.branchworld.simulation.ecology.environment.soilMoisture
import id.branchworld.simulation.ecology.fire.BurningTile
import id.branchworld.simulation.ecology.fire.EMBER_EARLIEST_WARNING
import id.branchworld.simulation.ecology.fire.EMBER_OPENING_RAIN
import id.branchworld.simulation.ecology.fire.EMBER_OPENING_RECHARGE
import id.branchworld.simulation.ecology.fire.FELLED_WOOD
import id.branchworld.simulation.ecology.fire.FIRE_STEP
import id.branchworld.simulation.ecology.fire.FireRules
import id.branchworld.simulation.ecology.fire.FireState
import id.branchworld.simulation.ecology.fire.FireView
import id.branchworld.simulation.ecology.fire.Scar
import id.branchworld.simulation.ecology.legacy.LegacyCreatureRules
import id.branchworld.simulation.ecology.life.Arrival
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.ecology.life.LifeRules
import id.branchworld.simulation.ecology.life.LifeState
import id.branchworld.simulation.ecology.life.PlacementCheck
import id.branchworld.simulation.ecology.life.PlantKind
import id.branchworld.simulation.ecology.life.WORN_GROWTH
import id.branchworld.simulation.ecology.life.WORN_TICKS
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.ecology.life.prey
import id.branchworld.simulation.ecology.range.HabitatState
import id.branchworld.simulation.ecology.range.MAXIMUM_REFUGES
import id.branchworld.simulation.ecology.range.RANGE_LOG_LIMIT
import id.branchworld.simulation.ecology.range.RangeEvent
import id.branchworld.simulation.ecology.range.RangeEventKind
import id.branchworld.simulation.ecology.range.Refuge
import id.branchworld.simulation.ecology.range.SeasonalRanges
import id.branchworld.simulation.ecology.range.TRAMPLED_GRAZING
import id.branchworld.simulation.ecology.range.disturbedCells
import id.branchworld.simulation.ecology.settlement.Hardship
import id.branchworld.simulation.ecology.settlement.Petition
import id.branchworld.simulation.ecology.settlement.PetitionKind
import id.branchworld.simulation.ecology.settlement.PlanOption
import id.branchworld.simulation.ecology.settlement.SETTLEMENT_TURN
import id.branchworld.simulation.ecology.settlement.SettlementEconomy
import id.branchworld.simulation.ecology.settlement.SettlementWorld
import id.branchworld.simulation.ecology.settlement.VillageRules
import id.branchworld.simulation.ecology.settlement.VillageState
import id.branchworld.simulation.ecology.settlement.giveWood
import id.branchworld.simulation.ecology.settlement.raiseEmberPetition
import id.branchworld.simulation.ecology.settlement.record
import id.branchworld.simulation.ecology.settlement.reservedCells
import id.branchworld.simulation.ecology.wildlife.HUNT_RECOVERY
import id.branchworld.simulation.ecology.wildlife.RangeTurn
import id.branchworld.simulation.ecology.wildlife.SURVIVAL_TICKS
import id.branchworld.simulation.ecology.wildlife.WILDLIFE_FOUNDER_COUNT
import id.branchworld.simulation.ecology.wildlife.Wildlife
import id.branchworld.simulation.ecology.wildlife.WildlifeHistory
import id.branchworld.simulation.ecology.wildlife.later
import id.branchworld.simulation.ecology.wildlife.maturityTicks
import id.branchworld.simulation.ecology.wildlife.populationLimit
import id.branchworld.simulation.terrain.TerrainMap

/** Single writer of ecology state. Distances are rebuilt from terrain. */
@Suppress("LargeClass") // Versioned rule owner; splitting it is an architecture change (AGENTS.md 5.1).
class EcologyEngine(
    private val terrain: TerrainMap,
    checkpoint: EcologyState? = null,
    replayInputs: List<WorldCommand> = emptyList(),
    rulesVersion: Int = checkpoint?.rulesVersion ?: ECOLOGY_RULES_VERSION,
    recordHistory: Boolean = true,
    /** The crafted story a new rules-v10 history begins. Ignored when resuming a checkpoint. */
    newChapter: Chapter? = null,
    /** How a new rules-v12 living world begins. Ignored when resuming a checkpoint. */
    newStart: WorldStart = WorldStart.Empty,
    /** Static habitat for [terrain]. Callers validating many states of one island on one thread may share it. */
    private val island: IslandEcology = IslandEcology(terrain),
) {
    private val grid = terrain.grid
    private val wildlife by lazy { Wildlife(island, rulesVersion) }
    private val regional by lazy { RegionalEcology(island) }
    private val economy by lazy { SettlementEconomy(island) }
    private val ranges by lazy { island.baseline.let { SeasonalRanges(island, it.springs, it.patches) } }
    private val villageRules by lazy {
        VillageRules(island, economy) {
            if (rulesVersion >= RANGE_RULES_VERSION) {
                ranges
            } else {
                null
            }
        }
    }
    private val fireRules by lazy { FireRules(island) }
    private val lifeRules by lazy { LifeRules(island, rulesVersion) }
    private val legacyCreatures by lazy { LegacyCreatureRules(island) }
    val story: Chapter? = if (rulesVersion >= LIFE_RULES_VERSION) {
        null
    } else {
        chapterOf(
            rulesVersion,
            terrain.key.seed,
            checkpoint?.habitat
                ?: if (rulesVersion >= RANGE_RULES_VERSION) HabitatState(newChapter?.code ?: 0) else null,
        )
    }
    private val chapter = story != null
    private val drought = story == Chapter.FadingGrove
    private val ember = story == Chapter.EmberSeason
    private val openingRain = when {
        drought -> OPENING_DRY_END
        ember -> EMBER_OPENING_RAIN
        else -> 300L
    }

    /** Ember Season opens after wet rains: the marsh is full, but the woods will cure through the long dry spell. */
    private val openingRecharge = if (ember) EMBER_OPENING_RECHARGE else 64
    private val rainSoils by lazy { List(grid.regionCount) { rainGround(terrain, it) } }
    private val inputs = WorldCommands<WorldCommand>(recordHistory)

    var state: EcologyState = checkpoint ?: island.initialState().let {
        when (rulesVersion) {
            LIFE_RULES_VERSION, LARGE_LIFE_RULES_VERSION, LIVING_LAND_RULES_VERSION, LIVING_CLIMATE_RULES_VERSION,
            STEADY_PATH_RULES_VERSION,
            -> {
                // A living world: terrain, wild plants, weather and fire, but no village, story or founders.
                val land = it.copy(
                    creatures = emptyList(),
                    nextEntityId = 1,
                    environment = Environment.start(
                        terrain.key.seed,
                        watershed = true,
                        firstRain = openingRain,
                        recharge = openingRecharge,
                    ),
                    shaping = ShapingState(),
                    fire = FireState.start(terrain.key.seed),
                    chronicle = WorldChronicle(),
                    wildlife = WildlifeHistory(),
                    life = LifeState(
                        newStart,
                        rules = if (rulesVersion >= LIVING_LAND_RULES_VERSION) {
                            rulesVersion
                        } else {
                            0
                        },
                    ),
                )
                if (newStart == WorldStart.Wild) lifeRules.placement.seedWild(land) else land
            }

            FIRE_RULES_VERSION, RANGE_RULES_VERSION, VILLAGE_RULES_VERSION, SHAPING_RULES_VERSION,
            WILDLIFE_RULES_VERSION, WATERSHED_RULES_VERSION,
            -> {
                val opening = it.copy(
                    environment = Environment.start(
                        terrain.key.seed,
                        watershed = true,
                        firstRain = openingRain,
                        recharge = openingRecharge,
                    ),
                    settlements = SettlementWorld(
                        village = if (rulesVersion >= VILLAGE_RULES_VERSION) {
                            VillageState()
                        } else {
                            null
                        },
                    ),
                    shaping = if (rulesVersion >= SHAPING_RULES_VERSION) ShapingState() else null,
                    habitat = if (rulesVersion >= RANGE_RULES_VERSION) HabitatState(story?.code ?: 0) else null,
                    fire = if (rulesVersion >= FIRE_RULES_VERSION) FireState.start(terrain.key.seed) else null,
                    chronicle = if (rulesVersion >= FIRE_RULES_VERSION) WorldChronicle() else null,
                )
                if (rulesVersion >= WILDLIFE_RULES_VERSION) wildlife.populate(opening) else opening
            }

            CIVILIZATION_RULES_VERSION -> it.copy(
                environment = Environment.start(terrain.key.seed),
                settlements = SettlementWorld(),
            )

            ENVIRONMENTAL_RULES_VERSION -> it.copy(environment = Environment.start(terrain.key.seed))

            else -> it
        }
    }
        private set

    var interventionResults = emptyList<InterventionResult>()
        private set
    var appliedCommands = emptyList<WorldCommand>()
        private set

    init {
        require(state.rulesVersion == rulesVersion)
        require((rulesVersion in WATERSHED_RULES_VERSION..STEADY_PATH_RULES_VERSION) == (terrain.watershed != null))
        require(
            (rulesVersion >= LARGE_LIFE_RULES_VERSION) ==
                (terrain.key.worldgenVersion == LARGE_WATERSHED_WORLDGEN_VERSION),
        )
        require(story != Chapter.LastCrossing || terrain.key.seed == CROSSING_SEED)
        require(story != Chapter.EmberSeason || (terrain.key.seed == EMBER_SEED && rulesVersion >= FIRE_RULES_VERSION))
        require(
            (state.fire == null) == (state.chronicle == null) &&
                (state.fire == null || state.habitat != null || state.life != null),
        )
        require(
            state.life == null ||
                (state.settlements == null && state.habitat == null && state.fire != null && state.shaping != null),
        )
        require(
            state.life != null || state.creatures.none {
                it.life != null || it.species == Species.Wolf ||
                    it.heading.canonicalId > CreatureHeading.NegativeZ.canonicalId ||
                    it.action.canonicalId > CreatureAction.Chasing.canonicalId ||
                    (it.goal?.need?.canonicalId ?: 0) > Need.Meet.canonicalId
            },
        )
        require(
            state.environment?.recharge?.let {
                it in 0..255 && (state.settlements != null || state.life != null)
            } != false,
        )
        require(state.settlements == null || state.environment != null)
        require(state.wildlife == null || state.environment?.recharge != null)
        require(state.shaping == null || (state.wildlife != null && (state.settlements != null || state.life != null)))
        require(state.terrain == island.identity && state.tick >= 0)
        require(state.springs.all(island.navigation::contains))
        require(state.patches.zipWithNext().all { (first, next) -> first.id < next.id })
        require(
            state.patches.all {
                island.navigation.contains(it.cell) && it.id == grid.cellId(it.cell) &&
                    it.capacity > 0 && it.regrowth > 0 && it.biomass in 0..it.capacity
            },
        )
        require(state.creatures.zipWithNext().all { (first, next) -> first.id < next.id })
        require(
            state.creatures.all {
                it.id in 1..<state.nextEntityId && island.navigation.contains(it.cell) &&
                    it.food in 0..MAX_RESERVE && it.water in 0..MAX_RESERVE && it.energy in 0..MAX_RESERVE &&
                    (it.goal == null || island.navigation.contains(it.goal.cell)) &&
                    (it.waypoint == null || island.navigation.contains(it.waypoint))
            },
        )
        require(
            Species.entries.all { species ->
                state.creatures.count { it.species == species } <=
                    species.populationLimit(rulesVersion, grid)
            },
        )
        if (state.life != null) {
            lifeRules.validate(state)
        } else if (state.wildlife == null) {
            require(
                state.creatures.all {
                    it.species in LEGACY_SPECIES && it.wildlife == null &&
                        it.action.canonicalId <= CreatureAction.Resting.canonicalId &&
                        (it.goal?.need?.canonicalId ?: 0) <= Need.Roam.canonicalId
                },
            )
        } else {
            val rabbits = state.creatures.filter { it.species == Species.Rabbit }.mapTo(mutableSetOf()) { it.id }
            require(
                state.creatures.all { creature ->
                    val life = checkNotNull(creature.wildlife)
                    life.bornAt in 0..state.tick && island.navigation.contains(life.home) &&
                        (
                            if (creature.id <= WILDLIFE_FOUNDER_COUNT) {
                                life.bornAt == 0L && creature.matureAt == 0L
                            } else {
                                life.bornAt > 0 &&
                                    creature.matureAt == later(life.bornAt, creature.species.maturityTicks())
                            }
                            ) &&
                        (
                            if (creature.species == Species.Fox) {
                                life.huntUntil in 0..later(state.tick, HUNT_RECOVERY) &&
                                    (life.prey == null || (life.prey in rabbits && life.huntUntil > state.tick))
                            } else {
                                life.huntUntil == 0L && life.prey == null
                            }
                            )
                },
            )
        }
        require(state.environment?.let { it.nextChange > state.tick || state.tick == Long.MAX_VALUE } != false)
        for (command in replayInputs) {
            require(validTarget(command) && inputs.submit(state.tick, command))
        }
    }

    fun submit(command: WorldCommand): Boolean = validTarget(command) && (
        command !is EndorsePlan || state.settlements?.let {
            villageRules.endorse(it, command.tick, command.petitionId, command.option)
        } == true
        ) &&
        (
            command !is SetDestination ||
                (
                    state.life == null && state.creatures.any {
                        it.id == command.entityId && it.species == Species.Rabbit
                    }
                    )
            ) &&
        inputs.submit(state.tick, command)

    private fun validTarget(command: WorldCommand) = if (command.living !=
        (state.life != null)
    ) {
        false
    } else {
        when (command) {
            is PlaceCreature -> island.navigation.contains(command.cell)

            is RemoveCreature -> command.entityId > 0

            is PlacePlant -> island.navigation.contains(command.cell)

            is ClearPlant -> island.navigation.contains(command.cell)

            is SetDestination -> command.entityId > 0 && island.navigation.contains(command.cell)

            is ReforestRegion -> state.environment != null && command.region in 0..<grid.regionCount

            is SupplementForage ->
                state.environment != null && state.shaping == null &&
                    command.region in 0..<grid.regionCount

            is CallRainRegion -> state.shaping != null && command.region in 0..<grid.regionCount

            is EndorsePlan -> state.settlements?.village != null && command.petitionId > 0

            is ProtectRegion -> state.habitat != null && command.region in 0..<grid.regionCount

            is CutFirebreak -> state.fire != null && command.region in 0..<grid.regionCount
        }
    }

    fun acceptedCommands(): List<WorldCommand> = inputs.accepted()
    fun pendingCommands(): List<WorldCommand> = inputs.pending()
    fun inspectRegions(): List<RegionReadout> = if (state.environment == null) emptyList() else regional.inspect(state)

    /** Persistence checks invariants that are stronger than synthetic simulation fixtures require. */
    fun validateSavedState() {
        if (state.life != null) return validateLivingState()
        val baseline = island.baseline
        val ledger = state.ledger
        require(state.springs == baseline.springs)
        val initialNextId = if (state.wildlife == null) baseline.nextEntityId else WILDLIFE_FOUNDER_COUNT + 1L
        require(state.nextEntityId >= initialNextId)
        require(ledger.births == state.nextEntityId - initialNextId)
        require(ledger.deaths == state.nextEntityId - 1 - state.creatures.size && ledger.deaths >= 0)
        require(ledger.consumed >= 0 && ledger.regrown >= 0 && ledger.introduced >= 0)
        state.wildlife?.validate(state, island)
        require(
            state.creatures.all {
                it.matureAt >= 0 && it.breedAfter >= 0 &&
                    it.depletedTicks in 0..<SURVIVAL_TICKS
            },
        )
        validateBiomassBalance()
        validateEnvironment()
        state.habitat?.let(::validateHabitat)
        validateFireAndItsVillage()
        state.settlements?.let {
            if (it.village != null) {
                villageRules.validate(it, state.tick, state.patches, state.springs, baseline.patches)
            } else {
                economy.validate(it, state.tick, state.patches, state.springs, state.shaping != null)
            }
            require(it.gatheredFood.toULong() + it.gatheredWood.toULong() <= ledger.consumed.toULong())
        }
    }

    /** Every unit of biomass is accounted for: what was eaten and stands now equals what grew and was planted. */
    private fun validateBiomassBalance() {
        val baseline = island.baseline
        val ledger = state.ledger
        val natural = state.patches.filterNot { it.planted }
        val cleared = state.settlements?.village?.cleared.orEmpty().toSet()
        require(natural.none { it.id in cleared })
        require(natural.map { it.copy(biomass = it.capacity) } == baseline.patches.filterNot { it.id in cleared })
        val planted = state.patches.filter { it.planted }
        require(planted.all { regional.validSapling(it, state.springs) })
        require(ledger.introduced >= planted.size * RegionalEcology.SAPLING_BIOMASS)
        val supply = ledger.introduced.toULong() + ledger.regrown.toULong()
        val required = ledger.consumed.toULong() + state.patches.sumOf { it.biomass }.toULong()
        val initial = baseline.patches.sumOf { it.biomass }.toULong()
        require(required >= initial && required - initial == supply)
    }

    private fun validateEnvironment() {
        val environment = requireNotNull(state.environment)
        state.shaping?.validate(state.tick, chapter, grid.regionCount)
        if (state.tick < openingRain) {
            require(environment == openingEnvironment(terrain.watershed != null))
        } else {
            require(environment.nextChange - state.tick in 0..longestSpell(state.rulesVersion))
        }
    }

    private fun openingEnvironment(watershed: Boolean): Environment {
        val opening = Environment.start(state.terrain.key.seed, watershed, openingRain, openingRecharge)
        val drain = if (state.rulesVersion >= LIVING_CLIMATE_RULES_VERSION) 1 else 2
        val recharge = opening.recharge?.let { (it - drain * (state.tick / 10).toInt()).coerceAtLeast(0) }
        return opening.copy(recharge = recharge)
    }

    private fun validateHabitat(habitat: HabitatState) {
        require(habitat.chapter == (story?.code ?: 0))
        require(
            habitat.refuges.size <= MAXIMUM_REFUGES &&
                habitat.refuges.map { it.region }.distinct().size == habitat.refuges.size,
        )
        require(habitat.refuges.all { it.region in 0..<grid.regionCount && it.declaredAt in 1..state.tick })
        require(habitat.refuges.zipWithNext().all { (a, b) -> a.declaredAt <= b.declaredAt })
        with(habitat.herd) {
            require(
                bound in 0..2 && departedAt in 0..state.tick && crossings in 0..4096 && forced in 0..crossings + 1,
            )
            require(arrivedAt?.let { it in departedAt..state.tick } != false && calves in 0..4096)
        }
        require(habitat.log.size <= RANGE_LOG_LIMIT && habitat.log.zipWithNext().all { (a, b) -> a.tick <= b.tick })
        require(habitat.log.all { it.tick in 1..state.tick && island.terrain.cellAt(it.cell.x, it.cell.z) != null })
    }

    private fun validateFireAndItsVillage() {
        val fire = state.fire
        if (fire != null) {
            fireRules.validate(fire, state.chronicle, state.tick, state.settlements?.village)
            checkNotNull(state.chronicle).validate(state.tick, island)
        } else {
            val village = state.settlements?.village
            require(
                village == null || (
                    village.petitions.none { it.kind == PetitionKind.Ember } &&
                        village.structures.none { it.burnedAt != null } &&
                        village.households.none { it.leftBecause == Hardship.Fire }
                    ),
            )
        }
    }

    /** Rules v12 persistence checks: the player's hand is accounted for in the ledger and the biomass balance. */
    private fun validateLivingState() {
        val baseline = island.baseline
        val ledger = state.ledger
        val life = checkNotNull(state.life)
        require(state.springs == baseline.springs)
        require(state.nextEntityId >= 1 && life.placed <= state.nextEntityId - 1)
        require(ledger.births == state.nextEntityId - 1 - life.placed)
        require(ledger.deaths >= 0 && ledger.deaths + life.removed == state.nextEntityId - 1 - state.creatures.size)
        require(ledger.consumed >= 0 && ledger.regrown >= 0 && ledger.introduced >= 0)
        checkNotNull(state.wildlife).validate(state, island)
        require(
            state.creatures.all {
                it.matureAt >= 0 && it.breedAfter >= 0 &&
                    it.depletedTicks in 0..<SURVIVAL_TICKS
            },
        )
        val natural = state.patches.filterNot { it.planted }
        require(natural.map { it.copy(biomass = it.capacity, wornUntil = 0) } == baseline.patches)
        // Rules v14 alone wears ground, and never for longer than one rest.
        require(
            state.patches.all {
                it.wornUntil == 0L ||
                    (state.rulesVersion >= LIVING_LAND_RULES_VERSION && it.wornUntil in 1..state.tick + WORN_TICKS)
            },
        )
        val planted = state.patches.filter { it.planted }
        require(
            planted.size == life.planted - life.cleared &&
                planted.size <= LifeLimits.of(grid, state.rulesVersion).planted,
        )
        require(planted.all { lifeRules.placement.validPlanted(it, state.springs) })
        val supply = ledger.introduced.toULong() + ledger.regrown.toULong()
        val required = ledger.consumed.toULong() + state.patches.sumOf { it.biomass }.toULong()
        val initial = baseline.patches.sumOf { it.biomass }.toULong()
        require(required >= initial && required - initial == supply)
        val environment = requireNotNull(state.environment)
        checkNotNull(state.shaping).validate(state.tick, false, grid.regionCount)
        if (state.tick < openingRain) {
            require(environment == openingEnvironment(watershed = true))
        } else {
            require(environment.nextChange - state.tick in 0..longestSpell(state.rulesVersion))
        }
        fireRules.validate(checkNotNull(state.fire), state.chronicle, state.tick, null)
        checkNotNull(state.chronicle).validate(state.tick, island, living = true)
    }

    private fun shapingBlock(
        kind: Intervention,
        region: Int,
        shaping: ShapingState,
        weather: Weather,
        sites: List<GridCell>,
    ): ShapeBlock? = when {
        chapter && shaping.warningAt == null -> ShapeBlock.AwaitWarning

        kind == Intervention.Protect && state.habitat?.protects(region) == true -> ShapeBlock.AlreadyProtected

        shaping.spent -> ShapeBlock.Spent

        kind == Intervention.Rain && weather == Weather.Rain -> ShapeBlock.AlreadyRaining

        kind == Intervention.Rain && !rainSoils[region].available -> ShapeBlock.NoGround

        kind == Intervention.Reforest && sites.isEmpty() -> ShapeBlock.NoSites

        kind == Intervention.Firebreak && fireRules.firebreakTiles(
            region,
            checkNotNull(state.fire),
        ).isEmpty() -> ShapeBlock.NoFuel

        else -> null
    }

    fun preview(kind: Intervention, region: Int): ShapePreview? {
        val shaping = state.shaping ?: return null
        if (region !in 0..<grid.regionCount || kind == Intervention.Supplement || kind == Intervention.Plan) {
            return null
        }
        if (kind == Intervention.Protect && state.habitat == null) return null
        if (kind == Intervention.Firebreak && state.fire == null) return null
        val village = state.settlements?.sites?.lastOrNull { it.residents > 0 }
        val sites = if (kind == Intervention.Reforest) {
            regional.plantingSites(
                region,
                state.patches,
                state.springs,
                state.settlements?.reservedCells().orEmpty(),
            )
        } else {
            emptyList()
        }
        val field = village?.field?.takeIf { kind == Intervention.Rain && grid.rainCovers(region, it) }
        val bank = village?.let { island.drinkingBank(it.center, state.springs) }
            ?.takeIf { kind == Intervention.Rain && grid.rainCovers(region, it) }
        val blocker = shapingBlock(kind, region, shaping, checkNotNull(state.environment).weather, sites)
        val booked = pendingShape() != null
        val cut = state.fire?.takeIf { kind == Intervention.Firebreak }?.let { fire ->
            fireRules.firebreakTiles(region, fire).flatMap(fireRules::landIn)
        }.orEmpty()
        return ShapePreview(sites, field, bank, if (booked) ShapeBlock.Reserved else blocker, cut)
    }

    fun recommendedRainRegion(): Int {
        val village = state.settlements?.sites?.lastOrNull { it.residents > 0 }
        return village?.field?.let(grid::region) ?: rainSoils.indexOfFirst { it.available }
    }

    fun recommendedGroveRegion(): Int =
        if (drought) 9 else inspectRegions().indexOfFirst { it.canPlant }.coerceAtLeast(0)

    /** The region holding the herd's wet-season pasture (rules v10). */
    fun pastureRegion(): Int? = if (state.habitat == null) null else grid.region(ranges.wet)

    /** The herd's seasonal way, dry range first (rules v10). */
    fun herdRoute(): List<GridCell> = if (state.habitat == null) emptyList() else ranges.route

    /** The village's open petition and the plans it can carry out. */
    fun openPetition(): Petition? = state.settlements?.village?.openPetition()

    fun pendingEndorsement(): EndorsePlan? = inputs.pending().firstOrNull { it is EndorsePlan } as EndorsePlan?

    fun endorse(option: PlanOption): Boolean {
        val petition = openPetition() ?: return false
        if (option !in petition.options || pendingEndorsement() != null || state.tick >= petition.deadline) return false
        return inputs.submitNext(state.tick) { tick, sequence -> EndorsePlan(tick, sequence, petition.id, option) }
    }

    fun cancelEndorsement(): Boolean = pendingEndorsement()?.let(inputs::cancel) ?: false

    fun pendingShape(): WorldCommand? = if (state.shaping == null) {
        null
    } else {
        inputs.pending().firstOrNull {
            it is CallRainRegion || it is ReforestRegion || it is ProtectRegion ||
                it is CutFirebreak
        }
    }

    fun cancelShape(): Boolean = pendingShape()?.let(inputs::cancel) ?: false

    fun intervene(kind: Intervention, region: Int): Boolean {
        if (kind == Intervention.Plan) return false
        if (state.shaping != null) {
            if (preview(kind, region)?.let { it.blocked == null } != true) return false
        } else {
            val availability = inspectRegions().getOrNull(region) ?: return false
            val unavailable = (kind == Intervention.Reforest && !availability.canPlant) ||
                (kind == Intervention.Supplement && !availability.canSupplement)
            if (kind == Intervention.Rain || unavailable) {
                return false
            }
            if (kind == Intervention.Protect || kind == Intervention.Firebreak) return false
            val nextTick = state.tick + 1
            if (inputs.pending().any { command ->
                    command.tick == nextTick && when (command) {
                        is ReforestRegion -> kind == Intervention.Reforest && command.region == region

                        is SupplementForage -> kind == Intervention.Supplement && command.region == region

                        is CallRainRegion, is SetDestination, is EndorsePlan, is ProtectRegion, is CutFirebreak,
                        is PlaceCreature, is RemoveCreature, is PlacePlant, is ClearPlant,
                        -> false
                    }
                }
            ) {
                return false
            }
        }
        return inputs.submitNext(state.tick) { tick, sequence ->
            when (kind) {
                Intervention.Reforest -> ReforestRegion(tick, sequence, region)
                Intervention.Supplement -> SupplementForage(tick, sequence, region)
                Intervention.Rain -> CallRainRegion(tick, sequence, region)
                Intervention.Protect -> ProtectRegion(tick, sequence, region)
                Intervention.Firebreak -> CutFirebreak(tick, sequence, region)
                Intervention.Plan -> error("Plans are endorsed through a petition")
            }
        }
    }

    // ----- rules v12: the player's hand in a living world -----

    private fun queuedArrivals(): List<PlaceCreature> = inputs.pending().filterIsInstance<PlaceCreature>()
    private fun queuedPlants(): List<PlacePlant> = inputs.pending().filterIsInstance<PlacePlant>()

    /** Whether [species] could be set down on [cell] now, counting placements already queued. */
    fun creatureCheck(species: Species, cell: GridCell): PlacementCheck =
        lifeRules.placement.checkCreature(state, species, cell, queuedArrivals().map { it.species })

    fun plantCheck(kind: PlantKind, cell: GridCell): PlacementCheck =
        lifeRules.placement.checkPlant(state, kind, cell, queuedPlants().map { it.cell })

    fun place(species: Species, cell: GridCell): Boolean = creatureCheck(species, cell) == PlacementCheck.Ok &&
        inputs.submitNext(state.tick) { tick, sequence -> PlaceCreature(tick, sequence, species, cell) }

    fun plant(kind: PlantKind, cell: GridCell): Boolean = plantCheck(kind, cell) == PlacementCheck.Ok &&
        inputs.submitNext(state.tick) { tick, sequence -> PlacePlant(tick, sequence, kind, cell) }

    fun remove(id: Long): Boolean = state.life != null && state.creatures.any { it.id == id } &&
        inputs.pending().none { it is RemoveCreature && it.entityId == id } &&
        inputs.submitNext(state.tick) { tick, sequence -> RemoveCreature(tick, sequence, id) }

    fun clearPlant(cell: GridCell): Boolean =
        state.life != null && state.patches.any { it.planted && it.cell == cell } &&
            inputs.pending().none { it is ClearPlant && it.cell == cell } &&
            inputs.submitNext(state.tick) { tick, sequence -> ClearPlant(tick, sequence, cell) }

    fun steeringTarget(left: Boolean): GridCell? = if (left) island.navigation.west else island.navigation.east

    fun steer(left: Boolean) {
        queueSteering(left)
    }

    fun queueSteering(left: Boolean): Boolean {
        if (state.life != null) return false
        val rabbit = state.creatures.firstOrNull { it.species == Species.Rabbit } ?: return false
        val target = steeringTarget(left) ?: return false
        return inputs.submitNext(state.tick) { tick, sequence -> SetDestination(tick, sequence, rabbit.id, target) }
    }

    /** Advances the world one tick: this tick's commands, growth and fire, then the rules era's own turn. */
    fun advance(): EcologyState {
        val start = beginStep()
        return (if (start.life != null) finishLivingStep(start) else finishEarlierStep(start)).also { state = it }
    }

    /** What every step shares since rules v3: apply this tick's commands, grow the forage and spread any fire. */
    private fun beginStep(): StepStart {
        val previous = state
        check(previous.tick < Long.MAX_VALUE) { "World tick limit reached" }
        val tick = previous.tick + 1
        val environment = previous.environment?.at(tick, previous.rulesVersion)
        val step =
            StepInputs(
                previous,
                tick,
                environment,
                previous.shaping?.advance(tick, checkNotNull(environment), rainSoils),
            )
        val random = SplitMix64(previous.randomState)
        appliedCommands = inputs.at(tick)
        interventionResults = buildList { for (command in appliedCommands) step.apply(command, this) }
        val shaping = step.shaping
        val patches = step.patches
        val waypoints = step.waypoints
        val habitat = step.habitat
        val introduced = step.introduced
        val felledBiomass = step.felledBiomass
        val lifeState = step.lifeState
        val removals = step.removals
        val arrivals = step.arrivals
        var endorsed = step.endorsed
        var fire = step.fire
        var chronicle = step.chronicle
        val conditions = shaping?.let {
            GrowingConditions(terrain, checkNotNull(environment?.recharge), it.pools, patches)
        }
        val before = patches.sumOf { it.biomass }
        regrow(patches, tick, environment, conditions, fire)
        val afterGrowth = patches.sumOf { it.biomass }
        if (fire != null && tick % FIRE_STEP == 0L) {
            val outcome = fireRules.step(
                tick,
                fire,
                checkNotNull(chronicle),
                checkNotNull(environment),
                checkNotNull(shaping),
                patches,
                endorsed,
            )
            fire = outcome.fire
            chronicle = outcome.chronicle
            endorsed = outcome.settlements
        }
        return StepStart(
            previous, tick, environment, shaping, patches, waypoints, random, endorsed, habitat, fire, chronicle,
            introduced, felledBiomass, before, afterGrowth, conditions, lifeState, removals, arrivals,
        )
    }

    /** Every tenth tick the plants regrow, faster in rain and on moist ground, slower on ash and worn ground. */
    private fun regrow(
        patches: MutableList<ForagePatch>,
        tick: Long,
        environment: Environment?,
        conditions: GrowingConditions?,
        fire: FireState?,
    ) {
        if (tick % 10L == 0L) {
            val multiplier = if (environment?.weather == Weather.Rain) 2 else 1
            for ((index, patch) in patches.withIndex()) {
                if (patch.biomass < patch.capacity) {
                    val recharge = environment?.recharge
                    val growth = if (recharge == null) {
                        patch.regrowth * multiplier
                    } else {
                        val soil = conditions?.moisture(patch.cell) ?: terrain.soilMoisture(patch.cell, recharge)
                        val establishment = if (conditions != null && patch.planted && !patch.rooted() && soil >= 100) {
                            2
                        } else {
                            0
                        }
                        val base = growthForSoil(soil, patch.regrowth) + establishment
                        // Rules v11: nothing grows in fresh ash; grass returns to burned ground in a rich flush.
                        fire?.let { base * fireRules.growthFactor(it, patch.cell, tick) } ?: base
                    }
                    // Rules v14: worn ground regrows at a third of its pace until it has rested.
                    val grown = if (patch.wornUntil > tick) growth / WORN_GROWTH else growth
                    patches[index] = patch.copy(biomass = minOf(patch.capacity, patch.biomass + grown))
                }
            }
        }
    }

    /** What the player's commands change at the start of one step, applied in the order they were queued. */
    private inner class StepInputs(
        val previous: EcologyState,
        val tick: Long,
        val environment: Environment?,
        var shaping: ShapingState?,
    ) {
        val reserved = previous.settlements?.reservedCells().orEmpty()
        val waypoints = mutableMapOf<Long, GridCell>()
        val patches = previous.patches.toMutableList()
        var introduced = 0
        var endorsed = previous.settlements
        var habitat = previous.habitat
        var fire = previous.fire
        var chronicle = previous.chronicle
        var felledBiomass = 0

        // Rules v12: what the player set down, lifted out, planted or cleared on this tick.
        val removals = mutableListOf<Long>()
        val arrivals = mutableListOf<Arrival>()
        var lifeState = previous.life
        private val acted = mutableSetOf<Pair<KeeperAct, Int>>()

        fun apply(command: WorldCommand, results: MutableList<InterventionResult>) {
            when (command) {
                is PlaceCreature -> place(command)
                is RemoveCreature -> remove(command)
                is PlacePlant -> plant(command)
                is ClearPlant -> clear(command)
                is EndorsePlan -> endorse(command)
                is SetDestination -> waypoints[command.entityId] = command.cell
                is ReforestRegion -> reforest(command, results)
                is CallRainRegion -> callRain(command, results)
                is ProtectRegion -> protect(command, results)
                is CutFirebreak -> cutFirebreak(command, results)
                is SupplementForage -> supplement(command, results)
            }
        }

        // Rules v11 records each of the Keeper's acts so later events can name them as causes.
        private fun keeperAct(act: KeeperAct, subject: Int, cell: GridCell): EventRef? = chronicle?.let { log ->
            log.record(tick, WorldEventKind.KeeperAct, cell, subject, act.code).also { chronicle = it.first }.second
        }

        private fun livingAct(act: KeeperAct, subject: Int, cell: GridCell) {
            if (acted.add(act to subject)) keeperAct(act, subject, cell)
        }

        fun place(command: PlaceCreature) {
            val queued = arrivals.map { it.species }
            val gone = previous.copy(creatures = previous.creatures.filter { it.id !in removals })
            if (lifeRules.placement.checkCreature(gone, command.species, command.cell, queued) ==
                PlacementCheck.Ok
            ) {
                arrivals.add(Arrival(command.species, command.cell))
                livingAct(KeeperAct.Place, command.species.canonicalId, command.cell)
            }
        }

        fun remove(command: RemoveCreature) {
            val animal = previous.creatures.firstOrNull { it.id == command.entityId }
            if (animal != null && command.entityId !in removals) {
                removals.add(command.entityId)
                livingAct(KeeperAct.Remove, animal.species.canonicalId, animal.cell)
            }
        }

        fun plant(command: PlacePlant) {
            val current = checkNotNull(lifeState)
            val planted = previous.copy(patches = patches)
            if (lifeRules.placement.checkPlant(planted, command.kind, command.cell, emptyList()) ==
                PlacementCheck.Ok
            ) {
                val patch = lifeRules.placement.plantPatch(command.kind, command.cell)
                patches.add(patch)
                patches.sortBy(ForagePatch::id)
                introduced += patch.biomass
                lifeState = current.copy(planted = current.planted + 1)
                livingAct(KeeperAct.Plant, command.kind.code, command.cell)
            }
        }

        fun clear(command: ClearPlant) {
            val current = checkNotNull(lifeState)
            val index = patches.indexOfFirst { it.planted && it.cell == command.cell }
            if (index >= 0) {
                felledBiomass += patches[index].biomass
                val kind = if (patches[index].kind == ForageKind.Browse) {
                    PlantKind.Tree
                } else {
                    PlantKind.Meadow
                }
                patches.removeAt(index)
                lifeState = current.copy(cleared = current.cleared + 1)
                livingAct(KeeperAct.Clear, kind.code, command.cell)
            }
        }

        fun endorse(command: EndorsePlan) {
            val before = endorsed
            endorsed =
                endorsed?.let {
                    villageRules.applyEndorsement(it, tick, command.petitionId, command.option)
                }
            if (endorsed != before) {
                keeperAct(
                    KeeperAct.Endorse,
                    command.option.code,
                    endorsed?.sites?.firstOrNull()?.center ?: grid.regionCenter(0),
                )
            }
        }

        fun reforest(command: ReforestRegion, results: MutableList<InterventionResult>) {
            val current = shaping
            val allowed = current == null || allows(
                Intervention.Reforest,
                command.region,
                current,
                regional.plantingSites(command.region, patches, previous.springs, reserved),
            )
            val count = if (allowed) regional.plant(command.region, patches, previous.springs, reserved) else 0
            if (count > 0 && current != null) shaping = current.copy(spent = true)
            if (count > 0) keeperAct(KeeperAct.Grove, command.region, grid.regionCenter(command.region))
            introduced += count * RegionalEcology.SAPLING_BIOMASS
            results.add(InterventionResult(Intervention.Reforest, command.region, tick, count))
        }

        fun callRain(command: CallRainRegion, results: MutableList<InterventionResult>) {
            val current = checkNotNull(shaping)
            val applied = allows(Intervention.Rain, command.region, current)
            if (applied) {
                shaping = current.copy(spent = true, shower = CalledShower(command.region, tick))
                keeperAct(KeeperAct.Rain, command.region, grid.regionCenter(command.region))
            }
            results.add(InterventionResult(Intervention.Rain, command.region, tick, if (applied) 1 else 0))
        }

        fun protect(command: ProtectRegion, results: MutableList<InterventionResult>) {
            val current = checkNotNull(shaping)
            val refuge = checkNotNull(habitat)
            val applied = refuge.refuges.size < MAXIMUM_REFUGES && allows(Intervention.Protect, command.region, current)
            if (applied) {
                val center = grid.regionCenter(command.region)
                shaping = current.copy(spent = true)
                habitat = refuge.copy(refuges = refuge.refuges + Refuge(command.region, tick))
                    .record(RangeEvent(tick, RangeEventKind.RefugeDeclared, command.region, center))
                keeperAct(KeeperAct.Protect, command.region, center)
            }
            results.add(InterventionResult(Intervention.Protect, command.region, tick, if (applied) 1 else 0))
        }

        fun cutFirebreak(command: CutFirebreak, results: MutableList<InterventionResult>) {
            val current = checkNotNull(shaping)
            val woods = checkNotNull(fire)
            val allowed = allows(Intervention.Firebreak, command.region, current)
            val tiles = if (allowed) fireRules.firebreakTiles(command.region, woods) else emptyList()
            if (tiles.isNotEmpty()) {
                val standing = patches.sumOf { it.biomass }
                val cut = fireRules.cut(tiles, tick, woods, patches, fireRules.patchIndex(patches), null)
                felledBiomass += standing - patches.sumOf { it.biomass }
                shaping = current.copy(spent = true)
                val middle = grid.tileCell(tiles[tiles.size / 2])
                val act = checkNotNull(keeperAct(KeeperAct.Firebreak, command.region, middle))
                chronicle = chronicle
                    ?.record(tick, WorldEventKind.TreesFelled, middle, cut.pines, tiles.size, listOf(act))
                    ?.first
                fire = cut.fire.copy(scars = cut.fire.scars.map { if (it.cause == -1) it.copy(cause = act.id) else it })
                endorsed = endorsed?.giveWood(cut.pines * FELLED_WOOD)
            }
            results.add(InterventionResult(Intervention.Firebreak, command.region, tick, tiles.size))
        }

        /** Whether the shaping rules let this power act on [region] now (nothing blocks it). */
        private fun allows(
            kind: Intervention,
            region: Int,
            current: ShapingState,
            sites: List<GridCell> = emptyList(),
        ) = shapingBlock(kind, region, current, checkNotNull(environment).weather, sites) == null

        fun supplement(command: SupplementForage, results: MutableList<InterventionResult>) {
            val amount = regional.supplement(command.region, patches)
            introduced += amount
            results.add(InterventionResult(Intervention.Supplement, command.region, tick, amount))
        }
    }

    /** Rules v12 and later: the living sandbox's animals take their turn. */
    private fun finishLivingStep(start: StepStart): EcologyState {
        val previous = start.previous
        val tick = start.tick
        val environment = start.environment
        val shaping = start.shaping
        val patches = start.patches
        val fire = start.fire
        val lifeState = start.life
        val before = start.before
        val afterGrowth = start.afterGrowth
        val felledBiomass = start.felledBiomass
        val introduced = start.introduced
        val removals = start.removals
        val arrivals = start.arrivals
        val chronicle = start.chronicle
        val view = fire?.let { fireView(it, tick) }
        val turn = lifeRules.advance(
            previous.copy(life = lifeState),
            tick,
            checkNotNull(environment?.recharge),
            patches,
            view,
            removals,
            arrivals,
            checkNotNull(chronicle),
        )
        val ledger = previous.ledger
        return previous.copy(
            tick = tick,
            patches = patches,
            creatures = turn.animals,
            nextEntityId = turn.nextId,
            environment = environment,
            wildlife = turn.history,
            shaping = shaping,
            fire = fire,
            chronicle = turn.chronicle,
            life = turn.life,
            ledger = EcologyLedger(
                consumed = ledger.consumed + afterGrowth - patches.sumOf { it.biomass } + felledBiomass,
                regrown = ledger.regrown + afterGrowth - before,
                births = ledger.births + turn.born,
                deaths = ledger.deaths + turn.died,
                introduced = ledger.introduced + introduced,
            ),
        )
    }

    /** Rules v3–v11: wildlife or the first herds, seasonal ranges, settlements and the chapters' turning points. */
    private fun finishEarlierStep(start: StepStart): EcologyState {
        val previous = start.previous
        val tick = start.tick
        val environment = start.environment
        var shaping = start.shaping
        val patches = start.patches
        val waypoints = start.waypoints
        val random = start.random
        var endorsed = start.settlements
        var habitat = start.habitat
        var fire = start.fire
        var chronicle = start.chronicle
        val conditions = start.conditions
        val before = start.before
        val afterGrowth = start.afterGrowth
        val felledBiomass = start.felledBiomass
        val introduced = start.introduced
        val range = habitat?.let { RangeTurn(ranges, endorsed?.disturbedCells(island).orEmpty(), it) }
        val view = fire?.let { fireView(it, tick) }
        val (animals, nextId, history) = if (previous.wildlife == null) {
            legacyCreatures.advance(previous, tick, patches, waypoints, random)
        } else {
            wildlife.advance(
                previous, tick,
                checkNotNull(environment?.recharge),
                patches, waypoints, random, conditions, range, view,
            )
        }
        if (fire != null && wildlife.fledFromFire.isNotEmpty()) {
            val (marked, log) = recordFlights(fire, chronicle, tick)
            fire = marked
            chronicle = log
        }
        if (range != null) {
            endorsed = trampled(endorsed, range, tick)
            habitat = range.habitat
        }
        val births = nextId - previous.nextEntityId
        val deaths = previous.creatures.size - animals.size + births
        val ledger = previous.ledger
        var settlements = endorsed?.let {
            advanceSettlements(it, animals, tick, environment, patches, previous.springs, conditions, habitat)
        }
        val turn = chapterWarnings(ChapterTurn(shaping, fire, chronicle, settlements), tick, patches, environment)
        shaping = turn.shaping
        fire = turn.fire
        settlements = turn.settlements
        chronicle = turn.chronicle?.let { recordVillageTurns(it, previous.settlements, settlements, tick) }
        return previous.copy(
            tick = tick,
            randomState = random.state,
            patches = patches,
            creatures = animals,
            nextEntityId = nextId,
            environment = environment,
            settlements = settlements,
            wildlife = history,
            shaping = shaping,
            habitat = habitat,
            fire = fire,
            chronicle = chronicle,
            ledger = EcologyLedger(
                consumed = ledger.consumed + afterGrowth - patches.sumOf { it.biomass } + felledBiomass,
                regrown = ledger.regrown + afterGrowth - before,
                births = ledger.births + births,
                deaths = ledger.deaths + deaths,
                introduced = ledger.introduced + introduced,
            ),
        )
    }

    /** Rules v11: the first animals to flee each fire are written into the chronicle as caused by that fire. */
    private fun recordFlights(
        fire: FireState,
        chronicle: WorldChronicle?,
        tick: Long,
    ): Pair<FireState, WorldChronicle?> {
        var log = chronicle
        val activeFires = fire.active.map { active ->
            val fled = wildlife.fledFromFire[active.number]
            if (active.fled || fled == null) return@map active
            val started = log?.find(active.started)?.ref
                ?: EventRef(active.started, active.startedAt, WorldEventKind.FireStarted)
            val subject = (fled.id and Int.MAX_VALUE.toLong()).toInt()
            log = log
                ?.record(
                    tick,
                    WorldEventKind.AnimalsFled,
                    fled.cell,
                    subject,
                    fled.species.canonicalId,
                    listOf(started),
                )
                ?.first
            active.copy(fled = true)
        }
        return fire.copy(active = activeFires) to log
    }

    /** A herd pushing through a settlement tramples its fields as surely as grazing beside them. */
    private fun trampled(endorsed: SettlementWorld?, range: RangeTurn, tick: Long): SettlementWorld? {
        val pushedThrough = range.habitat.log.lastOrNull()
            ?.let { it.tick == tick && it.kind == RangeEventKind.HerdPushedThrough } == true
        if (!pushedThrough) return endorsed
        return endorsed?.let { world ->
            world.village?.let { world.copy(village = it.copy(grazing = minOf(it.grazing + TRAMPLED_GRAZING, 4096))) }
                ?: world
        }
    }

    private fun advanceSettlements(
        world: SettlementWorld,
        animals: List<Creature>,
        tick: Long,
        environment: Environment?,
        patches: MutableList<ForagePatch>,
        springs: List<GridCell>,
        conditions: GrowingConditions?,
        habitat: HabitatState?,
    ): SettlementWorld = if (world.village != null) {
        val grazed = villageRules.graze(world, animals)
        villageRules.advance(
            grazed,
            tick,
            checkNotNull(environment),
            patches,
            springs,
            checkNotNull(conditions),
            habitat,
            story,
        )
    } else if (tick % SETTLEMENT_TURN == 0L) {
        economy.advance(
            world,
            tick,
            requireNotNull(environment).weather,
            patches,
            springs,
            environment.recharge,
            conditions,
        )
    } else {
        world
    }

    /** The parts of a step that a chapter's warning can change. */
    private data class ChapterTurn(
        val shaping: ShapingState?,
        val fire: FireState?,
        val chronicle: WorldChronicle?,
        val settlements: SettlementWorld?,
    )

    /** Each chapter's warning, raised once on a settlement turn when its conditions first hold. */
    private fun chapterWarnings(
        turn: ChapterTurn,
        tick: Long,
        patches: MutableList<ForagePatch>,
        environment: Environment?,
    ): ChapterTurn {
        var shaping = turn.shaping
        var fire = turn.fire
        var chronicle = turn.chronicle
        var settlements = turn.settlements
        val current = shaping
        // Ember Season: a dry storm gathers once the woods have cured, and the village asks what to do before it breaks.
        val stormDue = ember && current?.warningAt == null && tick % SETTLEMENT_TURN == 0L &&
            tick >= EMBER_EARLIEST_WARNING
        if (stormDue && settlements?.village?.awaitsEmberPetition() == true &&
            fireRules.cure(tick, checkNotNull(fire), checkNotNull(environment)) >= 100
        ) {
            val log = checkNotNull(chronicle)
            val center = settlements.sites.first().center
            val planned = fireRules.planStorm(
                tick,
                checkNotNull(fire),
                patches,
                checkNotNull(settlements.village),
                center,
                log.nextId,
            )
            val strike = planned.strikes.firstOrNull()
            if (strike != null) {
                chronicle =
                    log.record(
                        tick,
                        WorldEventKind.DryStorm,
                        grid.tileCell(strike.tile),
                        strike.tile,
                        planned.wind,
                    ).first
                fire = planned
                shaping = checkNotNull(current).copy(warningAt = tick)
                settlements = settlements.copy(village = checkNotNull(settlements.village).raiseEmberPetition(1, tick))
            }
        }
        val droughtDue = drought && current?.warningAt == null && tick % SETTLEMENT_TURN == 0L
        if (droughtDue && checkNotNull(environment?.recharge) <= 16 &&
            settlements?.sites?.firstOrNull()?.residents?.let { it > 0 } == true
        ) {
            shaping = checkNotNull(current).copy(warningAt = tick)
        }
        // The Last Crossing: the warning is the village asking to settle the herd's pasture.
        if (story == Chapter.LastCrossing && current?.warningAt == null && tick % SETTLEMENT_TURN == 0L &&
            settlements?.village?.openPetition()?.options?.contains(PlanOption.Pasture) == true
        ) {
            shaping = checkNotNull(current).copy(warningAt = tick)
        }
        return ChapterTurn(shaping, fire, chronicle, settlements)
    }

    /** What the shared first half of a step hands to the rules era that finishes it. */
    private class StepStart(
        val previous: EcologyState,
        val tick: Long,
        val environment: Environment?,
        val shaping: ShapingState?,
        val patches: MutableList<ForagePatch>,
        val waypoints: Map<Long, GridCell>,
        val random: SplitMix64,
        val settlements: SettlementWorld?,
        val habitat: HabitatState?,
        val fire: FireState?,
        val chronicle: WorldChronicle?,
        val introduced: Int,
        val felledBiomass: Int,
        val before: Int,
        val afterGrowth: Int,
        val conditions: GrowingConditions?,
        val life: LifeState?,
        val removals: List<Long>,
        val arrivals: List<Arrival>,
    )

    private var bareSource: List<Scar>? = null
    private var bareEpoch = -1L
    private var bare: Set<GridCell> = emptySet()
    private var burningSource: List<BurningTile>? = null
    private val fireTiles = IntArray(grid.tileCount)
    private val emptyFireTiles = IntArray(0)

    /** What wildlife sees of the fire this tick. Bare ground is rebuilt only when scars or their stages change. */
    private fun fireView(fire: FireState, tick: Long): FireView {
        val epoch = tick / FIRE_STEP
        if (fire.scars !== bareSource || epoch != bareEpoch) {
            bare = fireRules.bareCells(fire, tick)
            bareSource = fire.scars
            bareEpoch = epoch
        }
        if (fire.burning !== burningSource) {
            fireTiles.fill(0)
            for (tile in fire.burning) fireTiles[tile.tile] = tile.fire
            burningSource = fire.burning
        }
        return FireView(grid, if (fire.burning.isEmpty()) emptyFireTiles else fireTiles, bare)
    }

    /** Rules v11 chronicle entries for village changes the fire rules did not record themselves. */
    private fun recordVillageTurns(
        log: WorldChronicle,
        before: SettlementWorld?,
        after: SettlementWorld?,
        tick: Long,
    ): WorldChronicle {
        val village = after?.village ?: return log
        var chronicle = log
        val earlier = before?.village
        for (petition in village.petitions) {
            if (petition.kind != PetitionKind.Ember || petition.choice == null) continue
            if (earlier?.petitions?.firstOrNull { it.id == petition.id }?.choice != null) continue
            val storm = chronicle.events.lastOrNull { it.kind == WorldEventKind.DryStorm }?.ref
            val keeper = if (petition.byKeeper) chronicle.lastAct(KeeperAct.Endorse) else null
            chronicle = chronicle.record(
                tick,
                WorldEventKind.PlanChosen,
                after.sites.first().center,
                petition.id,
                checkNotNull(petition.choice).code,
                listOfNotNull(storm, keeper),
            ).first
        }
        for (structure in village.structures) {
            if (structure.burnedAt == null || structure.completedAt != tick) continue
            val burned = chronicle.events.lastOrNull {
                it.kind == WorldEventKind.HomeBurned &&
                    it.subject == structure.id
            }?.ref
            chronicle =
                chronicle.record(
                    tick,
                    WorldEventKind.HomeRebuilt,
                    structure.cell,
                    structure.id,
                    structure.siteId,
                    listOfNotNull(burned),
                ).first
        }
        return chronicle
    }
}

/** An Ember Season village that has people and no open petition can be asked about the coming storm. */
private fun VillageState.awaitsEmberPetition() = openPetition() == null && active(1).isNotEmpty()
