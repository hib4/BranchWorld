package id.branchworld.game.ui.world.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.population_graph_counting
import branchworld.shared.generated.resources.population_graph_description
import id.branchworld.game.domain.session.PopulationTrace
import id.branchworld.game.ui.components.BlockChoice
import id.branchworld.game.ui.theme.Wood
import id.branchworld.game.ui.world.inspector.plural
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.projection.PopulationSample
import org.jetbrains.compose.resources.stringResource
import kotlin.math.max

/**
 * How many of one kind of animal lived through each history, drawn as lines over the same days: [lines] share the
 * x axis from [fromTick] to the latest head. [forkTick] marks where the histories parted and [markTick] the
 * moment on view. The player picks which animals to follow; only kinds that ever lived in a history are offered.
 */
@Composable
internal fun PopulationGraph(
    lines: List<PopulationLine>,
    modifier: Modifier = Modifier,
    forkTick: Long? = null,
    markTick: Long? = null,
    fromTick: Long = 0L,
) {
    val present = Species.entries.filter { species ->
        lines.any { line ->
            line.trace?.samples?.any { it[species] > 0 } ==
                true
        }
    }
    var chosenName by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = present.firstOrNull { it.name == chosenName } ?: present.firstOrNull() ?: Species.Rabbit
    val counting = lines.any { it.trace?.complete != true }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (present.size > 1) {
            BlockChoice(present.map { it.plural() to (it == chosen) }) { chosenName = present[it].name }
        }
        val description = lines.mapNotNull { line ->
            val samples = line.trace?.samples ?: return@mapNotNull null
            if (samples.isEmpty()) return@mapNotNull null
            stringResource(
                Res.string.population_graph_description,
                line.name,
                chosen.plural(),
                samples.first()[chosen],
                samples.maxOf { it[chosen] },
                samples.last()[chosen],
            )
        }.joinToString(" ")
        Box(
            Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(10.dp)).background(Wood.PALE_INK)
                .semantics { contentDescription = description },
        ) {
            PopulationCanvas(
                lines,
                chosen,
                forkTick,
                markTick,
                fromTick,
                Modifier.fillMaxWidth().height(132.dp).padding(10.dp),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (line in lines) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.size(
                            width = 18.dp,
                            height = 4.dp,
                        ).clip(RoundedCornerShape(2.dp)).background(line.color),
                    )
                    Text(line.name, style = MaterialTheme.typography.labelMedium, color = Wood.WALNUT, maxLines = 1)
                }
            }
            if (counting) {
                Text(
                    stringResource(Res.string.population_graph_counting),
                    style = MaterialTheme.typography.labelMedium,
                    color = Wood.WALNUT_SOFT,
                )
            }
        }
    }
}

@Composable
private fun PopulationCanvas(
    lines: List<PopulationLine>,
    species: Species,
    forkTick: Long?,
    markTick: Long?,
    fromTick: Long,
    modifier: Modifier = Modifier,
) {
    val traces = lines.mapNotNull { line ->
        line.trace?.samples?.filter { it.tick >= fromTick }?.takeIf { it.isNotEmpty() }?.let { line to it }
    }
    val lastTick = max(
        traces.maxOfOrNull { (_, samples) ->
            samples.last().tick
        } ?: 1L,
        markTick ?: 0L,
    ).coerceAtLeast(fromTick + 1)
    val peak = (traces.maxOfOrNull { (_, samples) -> samples.maxOf { it[species] } } ?: 0).coerceAtLeast(4)
    Canvas(modifier) {
        fun x(tick: Long) = size.width * (tick - fromTick) / (lastTick - fromTick)
        fun y(count: Int) = size.height - size.height * count / (peak * 1.1f)
        // Faint day rules: a stroke at each dawn, so lengths of time read at a glance.
        val day = DAY_LENGTH
        val dayStep = if ((lastTick - fromTick) / day > 24) day * 5 else day
        var dawn = (fromTick / dayStep + 1) * dayStep
        while (dawn < lastTick) {
            drawLine(
                Wood.BEECH_EDGE.copy(alpha = 0.35f),
                Offset(x(dawn), 0f),
                Offset(x(dawn), size.height),
                strokeWidth = 1f,
            )
            dawn += dayStep
        }
        drawLine(Wood.BEECH_EDGE, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
        forkTick?.let {
            drawLine(
                Wood.WALNUT_SOFT,
                Offset(x(it), 0f),
                Offset(x(it), size.height),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
        }
        for ((index, entry) in traces.withIndex()) {
            val (line, samples) = entry
            drawPath(
                samples.path(species, ::x, ::y),
                line.color,
                style = Stroke(width = if (index == 0) 5f else 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        markTick?.let {
            drawLine(Wood.WALNUT, Offset(x(it), 0f), Offset(x(it), size.height), strokeWidth = 2.5f)
            for ((line, samples) in traces) {
                val at = samples.lastOrNull { sample -> sample.tick <= it } ?: continue
                drawCircle(Wood.PALE_INK, radius = 7f, center = Offset(x(it), y(at[species])))
                drawCircle(line.color, radius = 5f, center = Offset(x(it), y(at[species])))
            }
        }
    }
}

private fun List<PopulationSample>.path(species: Species, x: (Long) -> Float, y: (Int) -> Float) = Path().apply {
    for ((index, sample) in withIndex()) {
        if (index == 0) moveTo(x(sample.tick), y(sample[species])) else lineTo(x(sample.tick), y(sample[species]))
    }
}

/** The sample on view at [tick]: the latest one at or before it. */
internal fun PopulationTrace.at(tick: Long): PopulationSample? = samples.lastOrNull { it.tick <= tick }
