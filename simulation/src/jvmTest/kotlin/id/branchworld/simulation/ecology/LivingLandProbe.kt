package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.LargeLifeRulesVersion
import id.branchworld.simulation.core.LargeWatershedWorldgenVersion
import id.branchworld.simulation.core.LivingLandRulesVersion
import id.branchworld.simulation.ecology.chapters.IslandSeeds
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.ecology.life.octile
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import java.io.File
import kotlin.test.Test
import kotlin.time.TimeSource

/**
 * Exploration only (E-L6): runs when build/verification/studio-art/probe.txt exists. On each large gallery island,
 * rules v13 against v14, it runs (a) a Wild start left alone and (b) a Wild start with three wolves set down, and
 * reports each kind's numbers every two days, how often a kind sat at its limit, deaths by cause and step cost.
 */
class LivingLandProbe {
    @Test
    fun probe() {
        val request = File("../build/verification/studio-art/probe.txt")
        if (!request.exists()) return
        val words = request.readText().trim().split(" ")
        val ticks = words[0].toIntOrNull() ?: 24_000
        val versions = words.drop(1).mapNotNull { it.toIntOrNull() }.ifEmpty { listOf(LargeLifeRulesVersion, LivingLandRulesVersion) }
        val out = StringBuilder()
        for (seed in IslandSeeds) {
            val terrain = IslandGenerator.generate(TerrainKey(seed, LargeWatershedWorldgenVersion))
            val island = IslandEcology(terrain)
            for (rules in versions) for (wolves in listOf(0, 3)) {
                val engine = EcologyEngine(terrain, rulesVersion = rules, island = island, newStart = WorldStart.Wild)
                val spawn = island.navigation.spawn
                val far = island.reachable.filter { octile(it, spawn) in 110..140 }.sortedBy { octile(it, spawn) * 100_000 + island.grid.cellId(it) }
                repeat(wolves) { check(engine.place(Species.Wolf, far[it * 3])) }
                val limits = LifeLimits.of(terrain.grid, rules)
                val atLimit = sortedMapOf<String, Int>()
                val peak = sortedMapOf<String, Int>()
                val steps = LongArray(ticks)
                out.append("SEED $seed rules $rules wolves $wolves\n  ")
                for (i in 0 until ticks) {
                    val mark = TimeSource.Monotonic.markNow()
                    val state = engine.advance()
                    steps[i] = mark.elapsedNow().inWholeMicroseconds
                    if (state.tick % 100 == 0L) for (s in Species.entries) {
                        val n = state.creatures.count { it.species == s }
                        peak.merge(s.name, n, ::maxOf)
                        if (n >= limits.of(s)) atLimit.merge(s.name, 1, Int::plus)
                    }
                    if (state.tick % 2400 == 0L) {
                        val c = Species.entries.joinToString("/") { s -> state.creatures.count { it.species == s }.toString() }
                        val worn = state.patches.count { it.wornUntil > state.tick }
                        out.append("d${state.tick / 1200}:$c w$worn  ")
                    }
                }
                steps.sort()
                val samples = ticks / 100
                out.append("\n  peak $peak at-limit-share ${atLimit.mapValues { "${it.value * 100 / samples}%" }} " +
                    "deaths ${engine.state.ledger.deaths} births ${engine.state.ledger.births} " +
                    "step p50=${steps[ticks / 2]}us p95=${steps[ticks * 95 / 100]}us\n")
            }
        }
        File(request.parentFile, "E-L6-$ticks-${versions.joinToString("-")}.txt").writeText(out.toString())
        println(out)
    }
}
