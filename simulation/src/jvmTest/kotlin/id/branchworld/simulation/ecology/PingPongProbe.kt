package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.ISLAND_SEEDS
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import id.branchworld.simulation.terrain.TerrainMap
import id.branchworld.simulation.timeline.Timeline
import java.io.File
import kotlin.test.Test
import kotlin.time.TimeSource

/**
 * Exploration only (Experiment Ledger E-L7): runs when build/verification/ping-pong/probe.txt exists, holding
 * "<rules> <ticks>". Counts animals caught stepping back and forth between two cells, or turning back and forth on
 * the spot, on each gallery island begun wild, and says what they were doing and whether water was near.
 */
class PingPongProbe {
    @Test
    fun probe() {
        val request = File("../build/verification/ping-pong/probe.txt")
        if (!request.exists()) return
        val words = request.readText().trim().split(Regex("\\s+"))
        val rules = words[0].toInt()
        val ticks = words.getOrNull(1)?.toInt() ?: 6_000
        val report = StringBuilder("PINGPONG rules=$rules ticks=$ticks\n")
        for (seed in ISLAND_SEEDS) report.append(probeSeed(seed, rules, ticks))
        File("../build/verification/ping-pong/report-$rules.txt").writeText(report.toString())
        println(report)
    }

    private fun probeSeed(seed: Long, rules: Int, ticks: Int): String {
        val terrain = IslandGenerator.generate(TerrainKey(seed, LARGE_WATERSHED_WORLDGEN_VERSION))
        val timeline = Timeline.start(terrain, rules, start = WorldStart.Wild)
        val watch = Watch(terrain)
        val counts = StringBuilder()
        val micros = LongArray(ticks)
        repeat(ticks) { index ->
            val before = timeline.state.creatures.associateBy { it.id }
            val mark = TimeSource.Monotonic.markNow()
            timeline.advance()
            micros[index] = mark.elapsedNow().inWholeMicroseconds
            watch.record(timeline.state.tick, timeline.state.creatures, before)
            if (timeline.state.tick % 2_000 == 0L) {
                val census = timeline.state.creatures.groupingBy { it.species }.eachCount().toSortedMap()
                counts.append(" ${timeline.state.tick}:$census")
            }
        }
        val census = timeline.state.creatures.groupingBy { it.species }.eachCount().toSortedMap()
        micros.sort()
        val timing = "p50=${micros[ticks / 2]}us p95=${micros[ticks * 95 / 100]}us max=${micros.last()}us"
        return "SEED $seed $timing census=$census over$counts ${watch.summary()}\n"
    }

    private class Watch(val terrain: TerrainMap) {
        private val moves = HashMap<Long, ArrayDeque<Pair<Long, GridCell>>>()
        private val turns = HashMap<Long, ArrayDeque<CreatureHeading>>()
        private val pinging = HashSet<Long>()
        private val turning = HashSet<Long>()
        private val kinds = sortedMapOf<String, Int>()
        private val examples = mutableListOf<String>()
        var episodes = 0
        var pingTicks = 0
        var nearWater = 0
        var turnEpisodes = 0
        var turnTicks = 0
        var moveCount = 0L

        fun record(tick: Long, creatures: List<Creature>, before: Map<Long, Creature>) {
            for (animal in creatures) {
                val prior = before[animal.id] ?: continue
                if (animal.cell != prior.cell) moved(tick, animal) else stood(animal, prior)
            }
        }

        private fun moved(tick: Long, animal: Creature) {
            moveCount++
            val trail = moves.getOrPut(animal.id) { ArrayDeque() }
            trail.addLast(tick to animal.cell)
            if (trail.size > 6) trail.removeFirst()
            turns.remove(animal.id)
            turning.remove(animal.id)
            val pinging = trail.size == 6 && alternates(trail.map { it.second }) && tick - trail.first().first <= 60
            if (!pinging) {
                this.pinging.remove(animal.id)
                return
            }
            pingTicks++
            if (!this.pinging.add(animal.id)) return
            episodes++
            val a = trail[0].second
            val b = trail[1].second
            val wet = wetNear(a) || wetNear(b)
            if (wet) nearWater++
            val kind = "${animal.species}/${animal.goal?.need}/${animal.action}${if (wet) "/water" else ""}"
            kinds[kind] = (kinds[kind] ?: 0) + 1
            val shown = examples.count { it.contains(" $kind ") }
            if (shown < 2) {
                examples += "    t=$tick #${animal.id} $kind ${a.x},${a.z}<->${b.x},${b.z} goal=${animal.goal?.cell}" +
                    " food=${animal.food} water=${animal.water} energy=${animal.energy}"
            }
        }

        private fun stood(animal: Creature, prior: Creature) {
            val headings = turns.getOrPut(animal.id) { ArrayDeque() }
            if (animal.heading == prior.heading) {
                headings.clear()
                turning.remove(animal.id)
                return
            }
            headings.addLast(animal.heading)
            if (headings.size > 6) headings.removeFirst()
            if (headings.size < 6 || !alternates(headings.toList())) return
            turnTicks++
            if (turning.add(animal.id)) {
                turnEpisodes++
                val kind = "turn:${animal.species}/${animal.goal?.need}/${animal.action}" +
                    if (wetNear(animal.cell)) "/water" else ""
                kinds[kind] = (kinds[kind] ?: 0) + 1
            }
        }

        private fun <T> alternates(items: List<T>) =
            items[0] != items[1] && items.indices.all { items[it] == items[it % 2] }

        private fun wetNear(cell: GridCell): Boolean {
            val watershed = terrain.watershed ?: return false
            for (dz in -2..2) {
                for (dx in -2..2) {
                    if (watershed.waterAt(cell.x + dx, cell.z + dz) != null) return true
                }
            }
            return false
        }

        fun summary(): String = buildString {
            append("moves=$moveCount pingEpisodes=$episodes pingMoves=$pingTicks nearWater=$nearWater ")
            append("turnEpisodes=$turnEpisodes turnTicks=$turnTicks\n")
            for ((kind, count) in kinds.entries.sortedByDescending { it.value }) append("  $count $kind\n")
            for (line in examples) append(line).append('\n')
        }
    }
}
