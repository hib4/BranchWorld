package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LIFE_RULES_VERSION
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.CROSSING_SEED
import id.branchworld.simulation.ecology.chapters.EMBER_SEED
import id.branchworld.simulation.ecology.chapters.FADING_GROVE_SEED
import id.branchworld.simulation.ecology.life.octile
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import java.io.File
import kotlin.test.Test
import kotlin.time.TimeSource

/** Exploration only: runs when build/verification/living-sandbox-10/probe.txt exists. Prints what rabbits and wolves do. */
class LifeProbe {
    @Test
    fun probe() {
        val request = File("../build/verification/living-sandbox-10/probe.txt")
        if (!request.exists()) return
        val ticks = request.readText().trim().toLongOrNull() ?: 6000L
        for (seed in listOf(FADING_GROVE_SEED, CROSSING_SEED, EMBER_SEED)) println(probeSeed(seed, ticks.toInt()))
    }

    private fun probeSeed(seed: Long, ticks: Int): String {
        val terrain = IslandGenerator.generate(TerrainKey(seed, WATERSHED_WORLDGEN_VERSION))
        val island = IslandEcology(terrain)
        val engine = EcologyEngine(terrain, rulesVersion = LIFE_RULES_VERSION, island = island)
        val spawn = island.navigation.spawn
        val meadow = island.roamCells(Species.Rabbit).sortedBy { octile(it, spawn) }
        val far = island.reachable.filter { octile(it, spawn) in 110..140 }
            .sortedBy { octile(it, spawn) * 1000 + cellId(it) }
        meadow.filterIndexed { i, _ -> i % 5 == 0 }.take(6).forEach { check(engine.place(Species.Rabbit, it)) }
        for (i in 0..<minOf(3, far.size)) check(engine.place(Species.Wolf, far[i * 3]))
        val samples = LongArray(ticks)
        val journal = ProbeJournal()
        for (i in 0..<ticks) {
            val before = engine.state.creatures.associateBy { it.id }
            val mark = TimeSource.Monotonic.markNow()
            val state = engine.advance()
            samples[i] = mark.elapsedNow().inWholeMicroseconds
            journal.record(state, before)
            if (state.tick % 300 == 0L) engine.validateSavedState()
        }
        samples.sort()
        val p50 = samples[samples.size / 2]
        val p95 = samples[samples.size * 95 / 100]
        return "SEED $seed p50=${p50}us p95=${p95}us max=${samples.last()}us\n${journal.log}deaths ${journal.causes}\n"
    }

    /** What happened on each tick: chronicle events, causes of death, and a census every 600 ticks. */
    private class ProbeJournal {
        val log = StringBuilder()
        val causes = sortedMapOf<String, Int>()
        private val trail = HashMap<Long, ArrayDeque<GridCell>>()
        private var seen = 0
        private var stuckShown = 0

        fun record(state: EcologyState, before: Map<Long, Creature>) {
            val events = checkNotNull(state.chronicle).events
            for (event in events.filter { it.id > seen }) {
                log.append("  t${state.tick} ${event.kind} s=${event.subject} d=${event.detail}\n")
            }
            seen = events.maxOfOrNull { it.id } ?: seen
            for (e in checkNotNull(state.wildlife).events) {
                if (e.tick != state.tick || e.kind == WildlifeMilestone.Birth ||
                    e.kind == WildlifeMilestone.Placed
                ) {
                    continue
                }
                causes.merge("${e.species}-${e.kind}", 1, Int::plus)
                if (e.kind == WildlifeMilestone.Scarcity) before[e.id]?.let { noteScarcity(e.id, e.species, it) }
            }
            if (state.tick % 600 == 0L) census(state)
            for (c in state.creatures) {
                trail.getOrPut(c.id) { ArrayDeque() }.apply {
                    addLast(c.cell)
                    if (size > 120) removeFirst()
                }
            }
        }

        private fun noteScarcity(id: Long, species: Species, b: Creature) {
            val why = if (b.water <= 1) "thirst" else "hunger"
            causes.merge("$species-$why-${b.action}-${b.goal?.need}", 1, Int::plus)
            val t = trail[id].orEmpty()
            if (stuckShown++ < 6) {
                log.append(
                    "    dead $id at ${b.cell} goal=${b.goal} distinct=${t.toSet().size} " +
                        "stride=${b.life?.stride} thr=${b.life?.threat} last=${t.takeLast(6)}\n",
                )
            }
        }

        private fun census(state: EcologyState) {
            val c = Species.entries.associateWith { s -> state.creatures.count { it.species == s } }
            val acts = state.creatures.groupingBy { it.action }.eachCount()
            val life = checkNotNull(state.life)
            log.append(
                "t${state.tick} catches=${checkNotNull(state.wildlife).catches} $c packs=${life.packs.size} " +
                    "warrens=${life.warrens.size} acts=$acts\n",
            )
        }
    }
}
