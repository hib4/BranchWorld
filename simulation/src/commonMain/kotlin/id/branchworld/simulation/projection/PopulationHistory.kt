package id.branchworld.simulation.projection

import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.engine.EcologyEngine
import id.branchworld.simulation.timeline.ReplayRequest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** How many animals of each kind lived at one tick of a history. Read from the real state; never estimated. */
data class PopulationSample(val tick: Long, val rabbits: Int, val deer: Int, val foxes: Int, val wolves: Int) {
    operator fun get(species: Species): Int = when (species) {
        Species.Rabbit -> rabbits
        Species.Deer -> deer
        Species.Fox -> foxes
        Species.Wolf -> wolves
    }
}

fun EcologyState.populationSample(): PopulationSample {
    var rabbits = 0
    var deer = 0
    var foxes = 0
    var wolves = 0
    for (creature in creatures) {
        when (creature.species) {
            Species.Rabbit -> rabbits++
            Species.Deer -> deer++
            Species.Fox -> foxes++
            Species.Wolf -> wolves++
        }
    }
    return PopulationSample(tick, rabbits, deer, foxes, wolves)
}

/**
 * One stretch of a history to count: from [from] (exclusive) through [through] on branch [branchId]. A history's whole
 * population is its ancestors' stretches up to each fork, then its own.
 */
data class PopulationStretch(val branchId: Int, val from: Long, val through: Long)

/**
 * Replays this request's branch from its tick through [through] and samples it on every tick that is a multiple of
 * [every], plus [through] itself. Samples fall on the same ticks in every history, so two histories line up exactly.
 * The replay runs the same rules as play, so the counts are the world's own.
 */
suspend fun ReplayRequest.samplePopulation(
    through: Long,
    every: Long,
    onProgress: (List<PopulationSample>) -> Unit = {},
): List<PopulationSample> {
    require(every > 0 && through >= tick)
    val context = currentCoroutineContext()
    val engine = EcologyEngine(terrain, start, inputs, recordHistory = false)
    while (engine.state.tick < tick) {
        context.ensureActive()
        engine.advance()
    }
    val samples = ArrayList<PopulationSample>()
    var reported = 0
    while (engine.state.tick < through) {
        context.ensureActive()
        val state = engine.advance()
        if (state.tick % every == 0L || state.tick == through) {
            samples += state.populationSample()
            if (samples.size - reported >= PROGRESS_STEP) {
                reported = samples.size
                onProgress(samples.toList())
            }
        }
    }
    return samples
}

private const val PROGRESS_STEP = 24
