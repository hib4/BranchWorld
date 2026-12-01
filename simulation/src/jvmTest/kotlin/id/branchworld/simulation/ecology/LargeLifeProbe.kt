package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.LARGE_LIFE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.ISLAND_SEEDS
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.ecology.life.octile
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import java.io.File
import kotlin.test.Test
import kotlin.time.TimeSource

/**
 * Exploration only (E-L4/E-L5): runs when build/verification/bigger-island/probe.txt exists. On each large gallery
 * island it (1) leaves 6 rabbits and 3 wolves alone for the requested ticks, and (2) fills every species to its limit
 * under the requested rules ("ticks [rules]", rules v13 by default) and times the step.
 */
class LargeLifeProbe {
    @Test
    fun probe() {
        val request = File("../build/verification/bigger-island/probe.txt")
        if (!request.exists()) return
        val words = request.readText().trim().split(" ")
        val ticks = words[0].toIntOrNull() ?: 24_000
        val rules = words.getOrNull(1)?.toIntOrNull() ?: LARGE_LIFE_RULES_VERSION
        val out = StringBuilder()
        for (seed in ISLAND_SEEDS) {
            val terrain = IslandGenerator.generate(TerrainKey(seed, LARGE_WATERSHED_WORLDGEN_VERSION))
            val island = IslandEcology(terrain)
            val spawn = island.navigation.spawn

            // (1) The first essential experience, on four times the land.
            val engine = EcologyEngine(terrain, rulesVersion = rules, island = island)
            val meadow = island.roamCells(Species.Rabbit).sortedBy { octile(it, spawn) }
            val far = island.reachable.filter { octile(it, spawn) in 110..140 }.sortedBy {
                octile(it, spawn) * 100_000 +
                    island.grid.cellId(it)
            }
            meadow.filterIndexed { i, _ -> i % 5 == 0 }.take(6).forEach { check(engine.place(Species.Rabbit, it)) }
            repeat(3) { check(engine.place(Species.Wolf, far[it * 3])) }
            val soak = LongArray(ticks)
            val causes = sortedMapOf<String, Int>()
            out.append("SEED $seed soak\n")
            for (i in 0..<ticks) {
                val mark = TimeSource.Monotonic.markNow()
                val state = engine.advance()
                soak[i] = mark.elapsedNow().inWholeMicroseconds
                for (e in state.wildlife!!.events) {
                    if (e.tick == state.tick && e.kind != WildlifeMilestone.Birth &&
                        e.kind != WildlifeMilestone.Placed
                    ) {
                        causes.merge("${e.species}-${e.kind}", 1, Int::plus)
                    }
                }
                if (state.tick % 2400 == 0L) {
                    val c = Species.entries.associateWith { s -> state.creatures.count { it.species == s } }
                    out.append(
                        "  day ${state.tick / 1200} catches=${state.wildlife!!.catches} $c packs=${state.life!!.packs.size} warrens=${state.life!!.warrens.size}\n",
                    )
                }
                if (state.tick % 1200 == 0L) engine.validateSavedState()
            }
            soak.sort()
            out.append(
                "  deaths $causes\n  soak step p50=${soak[ticks / 2]}us p95=${soak[ticks * 95 / 100]}us max=${soak.last()}us\n",
            )

            // (2) Every species at its limit, spread over the whole island.
            val full = EcologyEngine(terrain, rulesVersion = rules, island = island)
            val limits = LifeLimits.of(terrain.grid, rules)
            val spread = island.reachable.filterIndexed { i, _ -> i % 37 == 0 }
            var next = 0
            for (species in Species.entries) {
                var placed = 0
                while (placed < limits.of(species) && next < spread.size) {
                    if (full.place(species, spread[next++])) placed++
                }
                full.advance()
            }
            val crowd = full.state.creatures.size
            // While the island is still full: the first 600 ticks after every limit is reached.
            val fresh = LongArray(600)
            for (i in fresh.indices) {
                val mark = TimeSource.Monotonic.markNow()
                full.advance()
                fresh[i] = mark.elapsedNow().inWholeMicroseconds
            }
            fresh.sort()
            out.append(
                "  full ($crowd placed, ${full.state.creatures.size} after 600 ticks) step p50=${fresh[300]}us " +
                    "p95=${fresh[570]}us max=${fresh.last()}us\n",
            )
            val samples = LongArray(3000)
            for (i in samples.indices) {
                val mark = TimeSource.Monotonic.markNow()
                full.advance()
                samples[i] = mark.elapsedNow().inWholeMicroseconds
            }
            samples.sort()
            out.append(
                "  at the limits ($crowd placed, ${full.state.creatures.size} after 3600 ticks) " +
                    "step p50=${samples[1500]}us " +
                    "p95=${samples[2850]}us max=${samples.last()}us\n",
            )
        }
        println(out)
        File("../build/verification/bigger-island/E-L4-E-L5-rules$rules.txt").writeText(out.toString())
    }
}
