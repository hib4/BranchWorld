package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.environment.seasonAt
import id.branchworld.simulation.ecology.environment.soilMoisture
import id.branchworld.simulation.ecology.settlement.StructureKind
import id.branchworld.simulation.terrain.Biome
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.PropKind
import id.branchworld.simulation.terrain.TerrainGrid
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.terrain.TerrainMap
import id.branchworld.simulation.timeline.Timeline
import java.io.File
import kotlin.test.Test

/** Experiment E1: what fuel, moisture and village layout Heron Reach offers a fire. Runs only on request. */
class HeronReachAudit {
    @Test
    fun audit() {
        val root = File(System.getProperty("user.dir")).parentFile
        if (!File(root, "build/verification/living-worlds-09/audit.txt").exists()) return
        for (seed in listOf(424242L, 271828L, 104729L)) {
            val terrain = IslandGenerator.generate(TerrainKey(seed, WATERSHED_WORLDGEN_VERSION))
            val island = IslandEcology(terrain)
            println("=== seed $seed landscape=${terrain.watershed?.landscape}")
            val pines = (0..<terrain.propCount).map(terrain::prop).filter { it.kind == PropKind.Pine }
            println("pines=${pines.size}")
            for (region in 0..<REGION_COUNT) {
                val cells = island.reachable.filter { it.region() == region }
                if (cells.isEmpty()) continue
                val biomes = cells.groupingBy { terrain.terrainCell(it).biome }.eachCount()
                val p = pines.count { GridCell(it.x, it.z).region() == region }
                val moist16 = cells.map { terrain.soilMoisture(it, 16) }.sorted()
                val moist64 = cells.map { terrain.soilMoisture(it, 64) }.sorted()
                println(
                    "r$region cells=${cells.size} pines=$p ${biomes.entries.joinToString {
                        "${it.key}=${it.value}"
                    }} " +
                        "m16 p10/50/90=${moist16[moist16.size / 10]}/${moist16[moist16.size / 2]}/" +
                        "${moist16[moist16.size * 9 / 10]} " +
                        "m64=${moist64[moist64.size / 2]}",
                )
            }
            val timeline = Timeline.start(terrain, RANGE_RULES_VERSION)
            var lastWeather: Weather? = null
            var low = 0L
            while (timeline.state.tick < 9600) {
                timeline.advance()
                val env = timeline.state.environment!!
                if (env.weather != lastWeather) {
                    println(
                        "t=${timeline.state.tick} ${seasonAt(
                            timeline.state.tick,
                        )} ${env.weather} recharge=${env.recharge} until=${env.nextChange}",
                    )
                    lastWeather = env.weather
                }
                if (env.recharge!! <= 24 && timeline.state.tick - low > 300) {
                    low = timeline.state.tick
                    println(
                        "  low recharge ${env.recharge} at ${timeline.state.tick} (day-phase ${timeline.state.tick % 2400})",
                    )
                }
            }
            val sites = timeline.state.settlements!!.sites
            for (site in sites) {
                println(
                    "site ${site.id} center=${site.center} region=${site.center.region()} field=${site.field} lots=${site.lots}",
                )
            }
            val village = timeline.state.settlements!!.village!!
            println(
                "households=${village.households.count {
                    it.active
                }} homes=${village.structures.filter { it.kind == StructureKind.Home }.map { it.cell }}",
            )
            val center = sites.first().center
            val nearPines = pines.filter { kotlin.math.abs(it.x - center.x) + kotlin.math.abs(it.z - center.z) <= 10 }
            println(
                "pines within 10 of village: ${nearPines.size} nearest=${pines.minOfOrNull {
                    kotlin.math.abs(it.x - center.x) + kotlin.math.abs(it.z - center.z)
                }}",
            )
            val map = StringBuilder()
            for (z in TerrainGrid.CLASSIC.min..31) {
                for (x in TerrainGrid.CLASSIC.min..31) {
                    val cell = terrain.cellAt(x, z)!!
                    val c = GridCell(x, z)
                    map.append(
                        when {
                            c == center -> '@'
                            village.structures.any { it.cell == c } -> 'H'
                            pines.any { it.x == x && it.z == z } -> 'P'
                            !cell.land -> '~'
                            cell.biome == Biome.PineForest -> 'f'
                            cell.biome == Biome.Meadow -> '.'
                            cell.biome == Biome.Wetland -> 'w'
                            cell.biome == Biome.RockyUpland -> '^'
                            cell.biome == Biome.Beach -> ','
                            else -> '?'
                        },
                    )
                }
                map.append('\n')
            }
            println(map)
        }
    }
}
