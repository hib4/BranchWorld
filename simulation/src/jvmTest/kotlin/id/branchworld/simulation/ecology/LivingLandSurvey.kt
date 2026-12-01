package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIVING_CLIMATE_RULES_VERSION
import id.branchworld.simulation.ecology.chapters.ISLAND_SEEDS
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.ecology.life.HUNT_STAMINA
import id.branchworld.simulation.ecology.life.LifeGround
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.ecology.life.LifeState
import id.branchworld.simulation.ecology.life.SCENT_HUNGER
import id.branchworld.simulation.ecology.life.WOLF_SIGHT
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.ecology.life.chebyshev
import id.branchworld.simulation.ecology.life.octile
import id.branchworld.simulation.ecology.life.packHunger
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.test.Test

/**
 * Exploration only (E-L6 survey): runs when build/verification/studio-art/survey.txt exists ("ticks extraSeeds [rules]").
 * One island run is a coin toss in the first days, so this runs many: the gallery islands plus extra worldgen-3 seeds,
 * each as a Wild start left alone, with three wolves set down near the start, and with three set down far away. It
 * reports how often each kind is still alive at days 4, 10 and 20, how often all four live together, and how often a
 * kind sat at its limit. Runs are independent and use separate island instances, so they go in parallel.
 */
class LivingLandSurvey {
    private enum class SetDown { Alone, Near, Far, Mixed }

    private class Run(
        val seed: Long,
        val setDown: SetDown,
        val days: List<IntArray>,
        val atLimit: Boolean,
        val line: String,
        val early: Map<String, Int>,
    )

    @Test
    fun survey() {
        val request = File("../build/verification/studio-art/survey.txt")
        if (!request.exists()) return
        val words = request.readText().trim().split(" ")
        val ticks = words.getOrNull(0)?.toIntOrNull() ?: 24_000
        val extra = words.getOrNull(1)?.toIntOrNull() ?: 9
        val rules = words.getOrNull(2)?.toIntOrNull() ?: LIVING_CLIMATE_RULES_VERSION
        val seeds = ISLAND_SEEDS + List(extra) { 1_000L + it * 7_919L }
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors().coerceAtMost(8))
        val jobs = seeds.flatMap { seed ->
            SetDown.entries.map { setDown -> Callable { run(seed, setDown, ticks, rules) } }
        }
        val runs = pool.invokeAll(jobs).map { it.get() }
        pool.shutdown()
        val out = StringBuilder("SURVEY rules $rules ticks $ticks seeds ${seeds.size}\n")
        val checkpoints = listOf(4, 10, 20, 40).filter { it * 1200 <= ticks }
        for (setDown in SetDown.entries) {
            val group = runs.filter { it.setDown == setDown }
            out.append("$setDown (${group.size} runs):")
            for ((i, day) in checkpoints.withIndex()) {
                val alive = Species.entries.joinToString(" ") { s ->
                    "${s.name.take(1)}${group.count { it.days[i][s.ordinal] > 0 } * 100 / group.size}%"
                }
                val together = group.count { r ->
                    Species.entries.filter {
                        setDown != SetDown.Alone ||
                            it != Species.Wolf
                    }.all { r.days[i][it.ordinal] > 0 }
                }
                out.append("  d$day alive $alive all ${together * 100 / group.size}%")
            }
            out.append("  at-limit ${group.count { it.atLimit } * 100 / group.size}%\n")
            val early = sortedMapOf<String, Int>()
            group.forEach { r -> r.early.forEach { (k, v) -> early.merge(k, v, Int::plus) } }
            out.append(
                "    over the run, births and deaths by kind and cause (scarcity details for the first two days): $early\n",
            )
        }
        out.append("\n")
        runs.forEach { out.append(it.line).append('\n') }
        File(request.parentFile, "E-L6-survey-$ticks-$rules-${seeds.size}.txt").writeText(out.toString())
        println(out)
    }

    private fun run(seed: Long, setDown: SetDown, ticks: Int, rules: Int): Run =
        SurveyRun(seed, setDown, rules).also { it.play(ticks) }.result()

    /** One island under one set-down: plays it out and notes births, deaths, hunts and idle packs as it goes. */
    private class SurveyRun(val seed: Long, val setDown: SetDown, val rules: Int) {
        private val terrain = IslandGenerator.generate(TerrainKey(seed, LARGE_WATERSHED_WORLDGEN_VERSION))
        private val island = IslandEcology(terrain)
        private val engine = EcologyEngine(terrain, rulesVersion = rules, island = island, newStart = WorldStart.Wild)
        private val spawn = island.navigation.spawn
        private val limits = LifeLimits.of(terrain.grid, rules)
        private val ground = LifeGround(island, rules)
        private val days = mutableListOf<IntArray>()
        private var atLimit = false
        private val early = sortedMapOf<String, Int>()
        private var before = engine.state.creatures.associateBy { it.id }
        private var hunts = emptyMap<Int, Pair<Long, Long>>()
        private val far = byDistance(
            island.reachable.filter { octile(it, spawn) in 110..140 }
                .ifEmpty { island.reachable.filter { octile(it, spawn) >= 60 } },
        )
        private val mid = byDistance(island.reachable.filter { octile(it, spawn) in 60..90 })
        private val wolves = setDownWolves()
        private val line = StringBuilder("$seed $setDown wolves=$wolves ")

        private fun byDistance(cells: List<GridCell>) = cells.sortedBy {
            octile(it, spawn) * 100_000 +
                island.grid.cellId(it)
        }

        private fun setDownWolves(): Int {
            val ring = when (setDown) {
                SetDown.Alone -> emptyList()
                SetDown.Near, SetDown.Mixed -> byDistance(island.reachable.filter { octile(it, spawn) in 20..50 })
                SetDown.Far -> far
            }
            var set = 0
            for (cell in ring.filterIndexed { i, _ -> i % 3 == 0 }) {
                if (set == 3) break
                if (engine.place(Species.Wolf, cell)) set++
            }
            return set
        }

        fun play(ticks: Int) {
            for (i in 0..<ticks) {
                // Mixed: after the wolves, deer and foxes set down far away on day 1 and rabbits in mid-distance on day 2.
                if (setDown == SetDown.Mixed && i == 1200) {
                    for (cell in far.filterIndexed { n, _ -> n % 5 == 0 }.take(4)) engine.place(Species.Deer, cell)
                    for (cell in far.filterIndexed { n, _ -> n % 7 == 3 }.take(2)) engine.place(Species.Fox, cell)
                }
                if (setDown == SetDown.Mixed && i == 2400) {
                    for (cell in mid.filterIndexed { n, _ -> n % 4 == 0 }.take(6)) engine.place(Species.Rabbit, cell)
                }
                val state = engine.advance()
                state.life?.let {
                    noteHuntEnds(state, it)
                    hunts = it.packs.associate { pack -> pack.id to (pack.target to pack.huntFrom) }
                    noteIdlePacks(state, it)
                }
                noteScarcity(state)
                noteWeather(state)
                before = state.creatures.associateBy { it.id }
                val milestones = state.wildlife?.events.orEmpty().filter {
                    it.tick == state.tick && it.kind != WildlifeMilestone.NewRange &&
                        it.kind != WildlifeMilestone.Placed
                }
                for (event in milestones) early.merge("${event.species.name}-${event.kind.name}", 1, Int::plus)
                noteCounts(state)
            }
        }

        /** Rain, the watershed's level and fires, to compare climates (E-C1). */
        private fun noteWeather(state: EcologyState) {
            val environment = state.environment ?: return
            if (environment.weather == Weather.Rain) early.merge("Weather-rainTicks", 1, Int::plus)
            if (state.tick % 100L == 0L) early.merge("Weather-recharge/100", environment.recharge ?: 0, Int::plus)
            for (event in state.chronicle?.events.orEmpty()) {
                if (event.tick != state.tick) continue
                if (event.kind == WorldEventKind.FireStarted) early.merge("Fire-started", 1, Int::plus)
                if (event.kind == WorldEventKind.Lightning) early.merge("Fire-lightning", 1, Int::plus)
            }
        }

        fun result(): Run {
            line.append("  deaths ${engine.state.ledger.deaths} births ${engine.state.ledger.births}")
            return Run(seed, setDown, days, atLimit, line.toString(), early)
        }

        /** How each pack hunt ended: a catch, the prey down its warren, the prey gone some other way, time, or tiring. */
        private fun noteHuntEnds(state: EcologyState, life: LifeState) {
            val warrens = life.warrens.mapTo(HashSet()) { it.cell }
            val alive = state.creatures.associateBy { it.id }
            for (pack in life.packs) {
                val (was, from) = hunts[pack.id] ?: continue
                if (was == 0L || pack.target == was) continue
                val caught = state.wildlife?.events?.any {
                    it.tick == state.tick && it.id == was && it.kind == WildlifeMilestone.Caught
                } == true
                val prey = alive[was]
                val lasted = state.tick - from
                val end = when {
                    caught -> "caught"
                    prey == null -> "gone"
                    prey.cell in warrens -> "warren"
                    lasted > 90 -> "time"
                    lasted < 10 -> "tired<10"
                    lasted < 40 -> "tired<40"
                    else -> "tired40+"
                }
                early.merge("Hunt-${before[was]?.species?.name}-$end", 1, Int::plus)
            }
        }

        /** Why a hungry pack is not hunting: the first reason that holds, per pack per tick. */
        private fun noteIdlePacks(state: EcologyState, life: LifeState) {
            for (pack in life.packs) {
                if (pack.target != 0L) continue
                val members = state.creatures.filter { it.species == Species.Wolf && it.life?.packId == pack.id }
                if (members.isEmpty()) continue
                val mean = members.sumOf { it.food } / members.size
                if (mean >= SCENT_HUNGER) continue
                early.merge("Idle-${idleReason(state, life, pack.id, members, mean)}", 1, Int::plus)
            }
        }

        private fun idleReason(
            state: EcologyState,
            life: LifeState,
            packId: Int,
            members: List<Creature>,
            mean: Int,
        ): String {
            val leader = members.firstOrNull { it.matureAt <= state.tick } ?: members.first()
            val phase = state.tick % 1200
            val night = phase >= 600 || phase < 60
            val preys = state.creatures.filter {
                it.species == Species.Rabbit || (it.species == Species.Deer && members.size >= 2)
            }
            val nearest = preys.minOfOrNull { p -> members.minOf { chebyshev(it.cell, p.cell) } } ?: 999
            return when {
                phase in 560..<610 -> "dusk"
                !night && members.any { it.action == CreatureAction.Sleeping } -> "dayDen"
                members.any { state.tick < checkNotNull(it.wildlife).huntUntil } -> "fed-lockout"
                checkNotNull(leader.life).stamina < HUNT_STAMINA -> "tired"
                mean >= packHunger(state.tick) -> if (night) "full-night" else "full-day"
                nearest > 40 -> "noPrey40"
                nearest > WOLF_SIGHT -> "prey12-40"
                else -> inReachReason(state, life, packId, members, preys)
            }
        }

        private fun inReachReason(
            state: EcologyState,
            life: LifeState,
            packId: Int,
            members: List<Creature>,
            preys: List<Creature>,
        ): String {
            ground.updateCover(state.patches, emptySet(), life.warrens)
            val close = preys.filter { p -> members.any { chebyshev(it.cell, p.cell) <= WOLF_SIGHT } }
            val open = close.filter { !ground.refuge(it) }
            val seen = open.filter { p -> members.any { ground.sees(it.cell, p.cell, WOLF_SIGHT) } }
            return when {
                open.isEmpty() -> "inReach-warren"
                seen.isEmpty() -> if (open.all { it.cell in ground.cover }) "inReach-hidden" else "inReach-blocked"
                (state.tick + packId) % 3 != 0L -> "inReach-scanWait"
                else -> "inReach-seen-" + seen.map { it.species.name.take(1) }.toSortedSet().joinToString("")
            }
        }

        private fun noteScarcity(state: EcologyState) {
            val starved = state.wildlife?.events.orEmpty().filter {
                it.tick == state.tick && it.kind == WildlifeMilestone.Scarcity &&
                    (state.tick <= 2400 || it.species == Species.Wolf)
            }
            for (e in starved) {
                val last = before[e.id] ?: continue
                val threat = if (last.life?.threat != 0L) "-threat" else ""
                val prey = if (last.species == Species.Wolf) "-prey${preyBand(state, last)}" else ""
                val why = "f${last.food / 100}w${last.water / 100}$threat$prey"
                early.merge("${e.species.name}-$why-${last.goal?.need?.name}", 1, Int::plus)
            }
        }

        /** How many grazers were within 40 cells of a wolf when it starved. */
        private fun preyBand(state: EcologyState, wolf: Creature): String {
            val n = state.creatures.count {
                it.species != Species.Wolf && it.species != Species.Fox &&
                    abs(it.cell.x - wolf.cell.x) <= 40 && abs(it.cell.z - wolf.cell.z) <= 40
            }
            return when {
                n == 0 -> "0"
                n < 6 -> "1-5"
                n < 20 -> "6-19"
                else -> "20+"
            }
        }

        private fun noteCounts(state: EcologyState) {
            if (state.tick % 100 == 0L &&
                Species.entries.any { s -> state.creatures.count { it.species == s } >= limits.of(s) }
            ) {
                atLimit = true
            }
            if (state.tick % 2400 == 0L || state.tick == 4800L) {
                val counts = IntArray(Species.entries.size) { s -> state.creatures.count { it.species.ordinal == s } }
                if (state.tick in setOf(4800L, 12_000L, 24_000L, 48_000L)) days += counts
                if (state.tick % 2400 == 0L) line.append(" d${state.tick / 1200}:${counts.joinToString("/")}")
            }
        }
    }
}
