package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.fire.FireRules
import id.branchworld.simulation.ecology.fire.ScarKind
import id.branchworld.simulation.ecology.fire.TILE_COUNT
import id.branchworld.simulation.ecology.fire.TILE_GRID
import id.branchworld.simulation.ecology.fire.tileCell
import id.branchworld.simulation.ecology.fire.tileOf
import id.branchworld.simulation.ecology.settlement.PlanOption
import id.branchworld.simulation.ecology.settlement.StructureKind
import id.branchworld.simulation.ecology.settlement.VillageEventKind
import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.terrain.TerrainMap
import id.branchworld.simulation.timeline.ChapterOutcome
import id.branchworld.simulation.timeline.Timeline
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test

/** Experiments E2/E3: one Ember Season warning, four answers. Runs only on request. */
class EmberExperiment {
    private class Variant(val name: String, val act: (Timeline) -> Unit)

    @Test
    fun experiment(): Unit = runBlocking {
        val root = File(System.getProperty("user.dir")).parentFile
        val request = File(root, "build/verification/living-worlds-09/experiment.txt")
        if (!request.exists()) return@runBlocking
        val horizon = request.readText().trim().toLongOrNull() ?: 4800L
        val terrain = IslandGenerator.generate(TerrainKey(EMBER_SEED, WATERSHED_WORLDGEN_VERSION))
        val timeline = Timeline.start(terrain, FIRE_RULES_VERSION, Chapter.EmberSeason)
        while (timeline.state.shaping?.warningAt == null && timeline.state.tick < 3000) timeline.advance()
        val warning = timeline.state.tick
        val fire0 = checkNotNull(timeline.state.fire)
        val sites = checkNotNull(timeline.state.settlements).sites
        val strikes = fire0.strikes.map { tileCell(it.tile) to tileCell(it.tile).region() }
        println("WARNING at $warning site=${sites.map { it.center }} strikes=$strikes wind=${fire0.wind}")
        println("village=${sites.map { it.center }} petition=${timeline.openPetition()}")
        val mainId = timeline.branchId
        val fireRules = FireRules(IslandEcology(terrain))
        val strikeRegion = tileCell(fire0.strikes.first().tile).region()
        val villageRegion = sites.first().center.region()
        for (region in 0..<REGION_COUNT) {
            val tiles = fireRules.firebreakTiles(region, fire0)
            if (tiles.isNotEmpty()) {
                println(
                    "firebreak r$region tiles=${tiles.size} from ${tileCell(
                        tiles.first(),
                    )} to ${tileCell(tiles.last())}",
                )
            }
        }
        val breakRegion = System.getProperty("breakRegion")?.toInt()
            ?: File(root, "build/verification/living-worlds-09/break.txt").takeIf { it.exists() }
                ?.readText()?.trim()?.toInt()
            ?: villageRegion
        val variants = listOf(
            Variant("A village decides") { },
            Variant("B keep + firebreak r$breakRegion") {
                it.endorse(PlanOption.KeepGrove)
                check(it.intervene(Intervention.Firebreak, breakRegion)) {
                    "firebreak refused ${it.preview(Intervention.Firebreak, breakRegion)}"
                }
            },
            Variant("C keep grove") { it.endorse(PlanOption.KeepGrove) },
            Variant("D keep + rain r$strikeRegion") {
                it.endorse(PlanOption.KeepGrove)
                check(it.intervene(Intervention.Rain, strikeRegion))
            },
        )
        val forest = ForestMap(terrain, fireRules)
        for (variant in variants) {
            timeline.show(checkNotNull(timeline.seek(mainId, warning)).replay())
            check(timeline.fork(variant.name.take(24)))
            variant.act(timeline)
            playOut(timeline, horizon, warning)
            report(variant, timeline, forest)
        }
    }

    /** Plays to the horizon, printing how many tiles burn whenever that changes in the first 900 ticks. */
    private fun playOut(timeline: Timeline, horizon: Long, warning: Long) {
        var lastBurning = -1
        while (timeline.state.tick < horizon) {
            timeline.advance()
            val f = checkNotNull(timeline.state.fire)
            val early = timeline.state.tick < warning + 900
            if (timeline.state.tick % 10 == 0L && f.burning.size != lastBurning && early) {
                lastBurning = f.burning.size
                print("${timeline.state.tick}:${f.burning.size} ")
            }
        }
        println()
    }

    private fun report(variant: Variant, timeline: Timeline, forest: ForestMap) {
        val s = timeline.state
        val f = checkNotNull(s.fire)
        val village = checkNotNull(checkNotNull(s.settlements).village)
        val out = ChapterOutcome.of(timeline.summaries().first { it.id == timeline.branchId }, s)
        val forestTiles = (0..<TILE_COUNT).count(forest::forested)
        val burnedForest = f.scars.count { it.kind == ScarKind.Burned && forest.forested(it.tile) }
        println(
            "== ${variant.name}: fires=${f.fires} tilesBurned=${f.tilesBurned} " +
                "forest=$burnedForest/$forestTiles homesBurned=${f.homesBurned} " +
                "felled=${out.pinesFelled} pinesBurned=${out.pinesBurned} " +
                "people=${out.people} homes=${out.homes} left=${out.departed} deer=${out.deer} " +
                "rabbits=${out.rabbits} foxes=${out.foxes} plan=${out.emberPlan} " +
                "canClose=${timeline.canCloseChapter} hash=${s.canonicalHash()}",
        )
        val notable = setOf(
            VillageEventKind.HouseholdLeft,
            VillageEventKind.Thirst,
            VillageEventKind.Hunger,
            VillageEventKind.HomeBurned,
            VillageEventKind.HouseholdArrived,
            VillageEventKind.WorkCompleted,
        )
        val villageEvents = village.chronicle.filter { it.kind in notable }
        println("   village: " + villageEvents.joinToString { "${it.tick} ${it.kind}(${it.detail})" })
        val chronicle = checkNotNull(s.chronicle).events.joinToString(" | ") {
            "${it.tick} ${it.kind}(${it.subject},${it.detail})<-${it.causes.map { c -> c.kind }}"
        }
        println("   chronicle: $chronicle")
        println(forest.burnMap(s))
    }

    /** Which tiles are pine forest, and a text map of homes, burns, fellings, water, forest and open ground. */
    private class ForestMap(val terrain: TerrainMap, val fireRules: FireRules) {
        fun forested(tile: Int) =
            fireRules.landIn(tile).count { terrain.terrainCell(it).biome == Biome.PineForest } >= 2

        fun burnMap(state: EcologyState): String {
            val fire = checkNotNull(state.fire)
            val structures = checkNotNull(checkNotNull(state.settlements).village).structures
            val map = StringBuilder()
            for (tz in 0..<TILE_GRID) {
                for (tx in 0..<TILE_GRID) {
                    val tile = tz * TILE_GRID + tx
                    val homes = structures.filter { tileOf(it.cell) == tile && it.kind == StructureKind.Home }
                    val scar = fire.scarAt(tile)
                    val c = tileCell(tile)
                    val glyph = when {
                        homes.isNotEmpty() -> if (structures.any {
                                tileOf(it.cell) == tile && it.burnedAt != null
                            }
                        ) {
                            'X'
                        } else {
                            'H'
                        }

                        scar?.kind == ScarKind.Burned -> '#'

                        scar?.kind == ScarKind.Felled -> '='

                        !checkNotNull(terrain.cellAt(c.x, c.z)).land -> '~'

                        fireRules.burnable(tile) -> if (forested(tile)) 'f' else '.'

                        else -> '^'
                    }
                    map.append(glyph)
                }
                map.append('\n')
            }
            return map.toString()
        }
    }
}
