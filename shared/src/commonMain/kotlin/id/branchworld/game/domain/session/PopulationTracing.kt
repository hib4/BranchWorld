package id.branchworld.game.domain.session

import id.branchworld.game.platform.DevLog
import id.branchworld.simulation.projection.PopulationSample
import id.branchworld.simulation.projection.populationSample
import id.branchworld.simulation.projection.samplePopulation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** How many animals lived through one history, from its first tick to its head, sampled on shared ticks. */
internal data class PopulationTrace(
    val branchId: Int,
    val through: Long,
    val samples: List<PopulationSample>,
    val complete: Boolean,
)

/**
 * Population over time for each history. Counts come from replaying the history with the same rules as play, off the
 * main thread, so they are the world's own numbers; nothing here changes the world or its saves.
 */
internal interface PopulationTracing {
    val populations: StateFlow<Map<Int, PopulationTrace>>

    /** Brings [branchId]'s trace up to its head, publishing partial traces while it replays. */
    suspend fun tracePopulation(branchId: Int)
}

internal class PopulationTracer(private val session: WorldSessionCore) : PopulationTracing {
    private val traces = MutableStateFlow<Map<Int, PopulationTrace>>(emptyMap())
    override val populations = traces.asStateFlow()

    /** Samples already counted for one stretch of a branch, keyed by the branch and the stretch's first tick. */
    private val counted = mutableMapOf<Pair<Int, Long>, List<PopulationSample>>()
    private val busy = Mutex()

    @Suppress("TooGenericExceptionCaught") // A failed background job is reported; cancellation is rethrown first.
    override suspend fun tracePopulation(branchId: Int) = busy.withLock {
        val stretches = session.timeline.populationStretches(branchId)
        if (stretches.isEmpty()) return@withLock
        val head = stretches.last().through
        if (traces.value[branchId]?.let { it.complete && it.through == head } == true) return@withLock
        val collected = ArrayList<PopulationSample>()
        try {
            for ((index, stretch) in stretches.withIndex()) {
                val key = stretch.branchId to stretch.from
                val known = counted[key].orEmpty()
                val knownThrough = known.lastOrNull()?.tick ?: stretch.from
                collected += known.filter { it.tick <= stretch.through }
                if (knownThrough >= stretch.through) continue
                val request = session.timeline.seek(stretch.branchId, knownThrough) ?: return@withLock
                val opening = if (index == 0 && known.isEmpty() && request.start.tick == stretch.from) {
                    listOf(request.start.populationSample()).also { collected += it }
                } else {
                    emptyList()
                }
                val before = collected.toList()
                val fresh = withContext(Dispatchers.Default) {
                    request.samplePopulation(stretch.through, SAMPLE_EVERY) { partial ->
                        publish(PopulationTrace(branchId, partial.last().tick, before + partial, complete = false))
                    }
                }
                counted[key] = known + opening + fresh
                collected += fresh
            }
            publish(PopulationTrace(branchId, head, collected, complete = true))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            DevLog.warn("BranchWorldPopulation failed", error)
        }
    }

    private fun publish(trace: PopulationTrace) = traces.update { it + (trace.branchId to trace) }

    companion object {
        /** Twelve samples an in-game day. */
        const val SAMPLE_EVERY = 100L
    }
}
