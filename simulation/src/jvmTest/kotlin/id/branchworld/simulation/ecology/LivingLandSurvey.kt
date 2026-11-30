package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.LargeWatershedWorldgenVersion
import id.branchworld.simulation.core.LivingLandRulesVersion
import id.branchworld.simulation.ecology.chapters.IslandSeeds
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.ecology.life.octile
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test

/**
 * Exploration only (E-L6 survey): runs when build/verification/studio-art/survey.txt exists ("ticks extraSeeds [rules]").
 * One island run is a coin toss in the first days, so this runs many: the gallery islands plus extra worldgen-3 seeds,
 * each as a Wild start left alone, with three wolves set down near the start, and with three set down far away. It
 * reports how often each kind is still alive at days 4, 10 and 20, how often all four live together, and how often a
 * kind sat at its limit. Runs are independent and use separate island instances, so they go in parallel.
 */
class LivingLandSurvey {
    private enum class SetDown { Alone, Near, Far }

    private class Run(val seed: Long, val setDown: SetDown, val days: List<IntArray>, val atLimit: Boolean, val line: String,
        val early: Map<String, Int>)

    @Test
    fun survey() {
        val request = File("../build/verification/studio-art/survey.txt")
        if (!request.exists()) return
        val words = request.readText().trim().split(" ")
        val ticks = words.getOrNull(0)?.toIntOrNull() ?: 24_000
        val extra = words.getOrNull(1)?.toIntOrNull() ?: 9
        val rules = words.getOrNull(2)?.toIntOrNull() ?: LivingLandRulesVersion
        val seeds = IslandSeeds + List(extra) { 1_000L + it * 7_919L }
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors().coerceAtMost(8))
        val jobs = seeds.flatMap { seed -> SetDown.entries.map { setDown -> Callable { run(seed, setDown, ticks, rules) } } }
        val runs = pool.invokeAll(jobs).map { it.get() }
        pool.shutdown()
        val out = StringBuilder("SURVEY rules $rules ticks $ticks seeds ${seeds.size}\n")
        val checkpoints = listOf(4, 10, 20).filter { it * 1200 <= ticks }
        for (setDown in SetDown.entries) {
            val group = runs.filter { it.setDown == setDown }
            out.append("$setDown (${group.size} runs):")
            for ((i, day) in checkpoints.withIndex()) {
                val alive = Species.entries.joinToString(" ") { s ->
                    "${s.name.take(1)}${group.count { it.days[i][s.ordinal] > 0 } * 100 / group.size}%"
                }
                val together = group.count { r -> Species.entries.filter { setDown != SetDown.Alone || it != Species.Wolf }.all { r.days[i][it.ordinal] > 0 } }
                out.append("  d$day alive $alive all ${together * 100 / group.size}%")
            }
            out.append("  at-limit ${group.count { it.atLimit } * 100 / group.size}%\n")
            val early = sortedMapOf<String, Int>()
            group.forEach { r -> r.early.forEach { (k, v) -> early.merge(k, v, Int::plus) } }
            out.append("    over the run, births and deaths by kind and cause (scarcity details for the first two days): $early\n")
        }
        out.append("\n")
        runs.forEach { out.append(it.line).append('\n') }
        File(request.parentFile, "E-L6-survey-$ticks-$rules-${seeds.size}.txt").writeText(out.toString())
        println(out)
    }

    private fun run(seed: Long, setDown: SetDown, ticks: Int, rules: Int): Run {
        val terrain = IslandGenerator.generate(TerrainKey(seed, LargeWatershedWorldgenVersion))
        val island = IslandEcology(terrain)
        val engine = EcologyEngine(terrain, rulesVersion = rules, island = island, newStart = WorldStart.Wild)
        val spawn = island.navigation.spawn
        val ring = when (setDown) {
            SetDown.Alone -> emptyList()
            SetDown.Near -> island.reachable.filter { octile(it, spawn) in 20..50 }
            SetDown.Far -> island.reachable.filter { octile(it, spawn) in 110..140 }.ifEmpty { island.reachable.filter { octile(it, spawn) >= 60 } }
        }.sortedBy { octile(it, spawn) * 100_000 + island.grid.cellId(it) }
        var set = 0
        for (cell in ring.filterIndexed { i, _ -> i % 3 == 0 }) {
            if (set == 3) break
            if (engine.place(Species.Wolf, cell)) set++
        }
        val limits = LifeLimits.of(terrain.grid, rules)
        val days = mutableListOf<IntArray>()
        var atLimit = false
        val line = StringBuilder("$seed $setDown wolves=$set ")
        val early = sortedMapOf<String, Int>()
        var before = engine.state.creatures.associateBy { it.id }
        var hunts = emptyMap<Int, Pair<Long, Long>>()
        for (i in 0 until ticks) {
            val state = engine.advance()
            // How each pack hunt ended: a catch, the prey down its warren, the prey gone some other way, time, or tiring.
            val life = state.life
            if (life != null) {
                val warrens = life.warrens.mapTo(HashSet()) { it.cell }
                val alive = state.creatures.associateBy { it.id }
                for (pack in life.packs) {
                    val (was, from) = hunts[pack.id] ?: continue
                    if (was == 0L || pack.target == was) continue
                    val prey = before[was]
                    val caught = state.wildlife?.events?.any { it.tick == state.tick && it.id == was && it.kind == WildlifeMilestone.Caught } == true
                    val end = when {
                        caught -> "caught"
                        alive[was] == null -> "gone"
                        alive[was]!!.cell in warrens -> "warren"
                        state.tick - from > 90 -> "time"
                        else -> "tired" + (state.tick - from).let { d -> if (d < 10) "<10" else if (d < 40) "<40" else "40+" }
                    }
                    early.merge("Hunt-${prey?.species?.name}-$end", 1, Int::plus)
                }
                hunts = life.packs.associate { it.id to (it.target to it.huntFrom) }
            }
            state.wildlife?.events?.filter { it.tick == state.tick && it.kind == WildlifeMilestone.Scarcity && (state.tick <= 2400 || it.species == Species.Wolf) }
                ?.forEach { e ->
                    val last = before[e.id] ?: return@forEach
                    val why = "f${last.food / 100}w${last.water / 100}" + (if (last.life?.threat != 0L) "-threat" else "") +
                        (if (last.species == Species.Wolf) "-prey" + state.creatures.count { it.species != Species.Wolf && it.species != Species.Fox &&
                            kotlin.math.abs(it.cell.x - last.cell.x) <= 40 && kotlin.math.abs(it.cell.z - last.cell.z) <= 40 }.let { n -> if (n == 0) "0" else if (n < 6) "1-5" else if (n < 20) "6-19" else "20+" } else "")
                    early.merge("${e.species.name}-$why-${last.goal?.need?.name}", 1, Int::plus)
                }
            before = state.creatures.associateBy { it.id }
            state.wildlife?.events?.filter { it.tick == state.tick && it.kind != WildlifeMilestone.NewRange && it.kind != WildlifeMilestone.Placed }
                ?.forEach { early.merge("${it.species.name}-${it.kind.name}", 1, Int::plus) }
            if (state.tick % 100 == 0L) for (s in Species.entries) {
                if (state.creatures.count { it.species == s } >= limits.of(s)) atLimit = true
            }
            if (state.tick % 2400 == 0L || state.tick == 4800L) {
                val counts = IntArray(Species.entries.size) { s -> state.creatures.count { it.species.ordinal == s } }
                if (state.tick == 4800L || state.tick == 12_000L || state.tick == 24_000L) days += counts
                if (state.tick % 2400 == 0L) line.append(" d${state.tick / 1200}:${counts.joinToString("/")}")
            }
        }
        line.append("  deaths ${engine.state.ledger.deaths} births ${engine.state.ledger.births}")
        return Run(seed, setDown, days, atLimit, line.toString(), early)
    }
}
