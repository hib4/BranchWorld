package id.branchworld.simulation.ecology

import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.core.LIVING_LAND_RULES_VERSION
import id.branchworld.simulation.ecology.chapters.ISLAND_SEEDS
import id.branchworld.simulation.ecology.life.LifeLimits
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import java.io.File
import kotlin.test.Test

/**
 * Exploration only: runs when build/verification/bigger-island/profile.txt exists. Fills the first gallery island to
 * the rules v14 limits and samples the stepping thread's stack, reporting where the step spends its time.
 */
class StepProfileProbe {
    @Test
    fun profile() {
        val request = File("../build/verification/bigger-island/profile.txt")
        if (!request.exists()) return
        val terrain = IslandGenerator.generate(TerrainKey(ISLAND_SEEDS.first(), LARGE_WATERSHED_WORLDGEN_VERSION))
        val island = IslandEcology(terrain)
        val full = EcologyEngine(terrain, rulesVersion = LIVING_LAND_RULES_VERSION, island = island)
        val limits = LifeLimits.of(terrain.grid, LIVING_LAND_RULES_VERSION)
        val spread = island.reachable.filterIndexed { i, _ -> i % 37 == 0 }
        var next = 0
        for (species in Species.entries) {
            var placed = 0
            while (placed < limits.of(species) && next < spread.size) if (full.place(species, spread[next++])) placed++
            full.advance()
        }
        repeat(100) { full.advance() }
        val runner = Thread.currentThread()
        val top = HashMap<String, Int>()
        val inclusive = HashMap<String, Int>()
        val running = java.util.concurrent.atomic.AtomicBoolean(true)
        val sampler = Thread {
            while (running.get()) {
                val frames = runner.stackTrace.filter { it.className.startsWith("id.branchworld") }
                    .map { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                frames.firstOrNull()?.let { top.merge(it, 1, Int::plus) }
                frames.map { it.substringBefore(':') }.distinct().forEach { inclusive.merge(it, 1, Int::plus) }
                Thread.sleep(0, 200_000)
            }
        }
        sampler.start()
        repeat(600) { full.advance() }
        running.set(false)
        sampler.join()
        val out = StringBuilder("creatures ${full.state.creatures.size}\nTOP (self, by line)\n")
        top.entries.sortedByDescending { it.value }.take(30).forEach { out.append("  ${it.value} ${it.key}\n") }
        out.append("INCLUSIVE (by method)\n")
        inclusive.entries.sortedByDescending { it.value }.take(40).forEach { out.append("  ${it.value} ${it.key}\n") }
        File(request.parentFile, "step-profile.txt").writeText(out.toString())
    }
}
