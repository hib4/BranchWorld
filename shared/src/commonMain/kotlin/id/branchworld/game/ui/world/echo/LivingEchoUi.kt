package id.branchworld.game.ui.world.echo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import branchworld.shared.generated.resources.*
import id.branchworld.game.domain.session.ComparisonView
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.domain.session.TimelineView
import id.branchworld.game.ui.components.Block
import id.branchworld.game.ui.components.BlockSize
import id.branchworld.game.ui.components.Board
import id.branchworld.game.ui.components.PegButton
import id.branchworld.game.ui.legacy.describe
import id.branchworld.game.ui.legacy.label
import id.branchworld.game.ui.legacy.warningMoment
import id.branchworld.game.ui.theme.GameIcons
import id.branchworld.game.ui.theme.Wood
import id.branchworld.game.ui.world.comparison.BranchPicker
import id.branchworld.game.ui.world.comparison.ComparisonTable
import id.branchworld.game.ui.world.dayLabel
import id.branchworld.game.ui.world.history.PopulationGraph
import id.branchworld.game.ui.world.history.PopulationLine
import id.branchworld.game.ui.world.history.at
import id.branchworld.game.ui.world.hud.label
import id.branchworld.game.ui.world.inspector.description
import id.branchworld.game.ui.world.inspector.label
import id.branchworld.game.ui.world.inspector.plural
import id.branchworld.game.ui.world.timeline.TimelineScrubber
import id.branchworld.game.ui.world.timeline.label
import id.branchworld.game.ui.world.title
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.ecology.fire.Succession
import id.branchworld.simulation.ecology.settlement.SettlementEvent
import id.branchworld.simulation.ecology.settlement.StructureKind
import id.branchworld.simulation.ecology.settlement.VillageEvent
import id.branchworld.simulation.ecology.settlement.VillageState
import id.branchworld.simulation.projection.ComparedBranch
import id.branchworld.simulation.projection.EchoKind
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.projection.HistoryMoment
import id.branchworld.simulation.projection.OwnedIntervention
import id.branchworld.simulation.projection.WildlifeMoment
import id.branchworld.simulation.projection.inTreeOrder
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

@Composable
internal fun ColumnScope.LivingEchoDock(
    island: IslandLoad.Ready,
    view: ComparisonView,
    timeline: TimelineView,
    details: Boolean,
    onDetails: (Boolean) -> Unit,
) {
    val target = view.target
    val event = view.event
    val operations = rememberCoroutineScope()
    LaunchedEffect(island, target) { target?.let { island.loadComparison(it) } }
    LaunchedEffect(island, event) { event?.let { island.loadComparisonEvent(it) } }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(Res.string.echo_title),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        Block(
            stringResource(if (details) Res.string.echo_close_details else Res.string.echo_details),
            { onDetails(!details) },
            size = BlockSize.Compact,
            paint = Wood.BEECH_LIGHT,
        )
        PegButton(GameIcons.CLOSE, stringResource(Res.string.echo_close), island::closeComparison)
    }

    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val enabled = !timeline.seeking && view.pair != null
        Block(
            view.left.title(),
            { island.showComparisonSide(false) },
            Modifier.weight(1f),
            enabled = enabled,
            paint = if (!view.showRight) Wood.WOAD else Wood.BEECH_LIGHT,
            selected = !view.showRight,
            size = BlockSize.Compact,
        )
        Block(
            view.right.title(),
            { island.showComparisonSide(true) },
            Modifier.weight(1f),
            enabled = enabled,
            paint = if (view.showRight) Wood.WOAD else Wood.BEECH_LIGHT,
            selected = view.showRight,
            size = BlockSize.Compact,
        )
    }

    if (island.key.sandbox) TwoHistoriesPopulation(island, view)

    if (view.failed) OutlinedButton(onClick = island::retryComparison) { Text(stringResource(Res.string.echo_retry)) }
    if (timeline.failed && view.pair != null) {
        Text(stringResource(Res.string.echo_failed_continue), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    val pair = view.pair
    val tick = view.tick
    val chapter = island.chapter
    if (tick != null) {
        val named = view.moments.sortedBy { it.rank() }
        val shortcuts = named.asSequence().filter { it.kind != HistoryMoment.Kind.Intervention }
            .filter { details || it.kind != HistoryMoment.Kind.Recovery }
            .distinctBy { it.tick }.take(4).sortedBy { it.tick }.toList()
        TimelineScrubber(
            view.range,
            tick,
            enabled = !timeline.seeking,
            markers = named.map { it.tick }.distinct(),
            showTicks = false,
            snapToMarkers = true,
            previewLabel = { at ->
                val moment = named.firstOrNull { it.tick == at }
                if (moment == null) echoDay(at) else momentLabel(moment, chapter)
            },
            onSeek = island::compareAt,
        )
        if (shortcuts.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (moment in shortcuts) {
                    TextButton(
                        onClick = { island.compareAt(moment.tick) },
                        enabled =
                        tick != moment.tick && !timeline.seeking,
                    ) {
                        Text(if (details) momentLabel(moment, chapter) else shortMomentLabel(moment, chapter))
                    }
                }
            }
        }
    }

    if (details) {
        val branches = remember(timeline.branches) { timeline.branches.inTreeOrder().map { it.branch } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BranchPicker(
                stringResource(Res.string.comparison_left, view.left.title()),
                branches,
                view.left.id,
                view.right.id,
                showTicks = false,
            ) { island.selectComparison(it, view.right.id) }
            BranchPicker(
                stringResource(Res.string.comparison_right, view.right.title()),
                branches,
                view.right.id,
                view.left.id,
                showTicks = false,
            ) { island.selectComparison(view.left.id, it) }
        }
        if (view.sharedPast?.tick?.let { it !in view.range } == true) {
            TextButton(onClick = { operations.launch { island.revisitSharedPast() } }, enabled = !timeline.seeking) {
                Text(stringResource(Res.string.echo_revisit_shared))
            }
        }
        if (pair != null) {
            TextButton(onClick = { operations.launch { island.continueComparison() } }, enabled = !timeline.seeking) {
                Text(stringResource(Res.string.echo_continue))
            }
            EchoChronicle(island, view)
            HorizontalDivider()
            ComparisonTable(view, pair.left, pair.right)
        }
    }
}

@Composable
internal fun LivingEchoPlaces(
    island: IslandLoad.Ready,
    view: ComparisonView,
    onFocus: (List<GroundPoint>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selection by remember(island) { mutableStateOf<EchoKind?>(null) }
    val pair = view.pair ?: return
    val pose = if (view.showRight) pair.right.projection else pair.left.projection
    val groups = pose.livingEcho?.sites.orEmpty().groupBy { it.kind }
    val kinds = groups.keys.sortedBy { if (it in FIRE_ECHO_KINDS) 0 else 1 }
    val leftFire = pair.left.projection.fire
    val rightFire = pair.right.projection.fire
    val a = pair.left.projection.shaping
    val b = pair.right.projection.shaping
    val context = when (selection?.takeIf { it in groups } ?: kinds.firstOrNull()) {
        EchoKind.Bank -> echoOutcome(Res.string.echo_water_outcome, a?.welfare?.water, b?.welfare?.water, view)

        EchoKind.Field -> echoOutcome(Res.string.echo_field_outcome, a?.welfare?.harvest, b?.welfare?.harvest, view)

        EchoKind.Grove -> echoOutcome(Res.string.echo_grove_outcome, a?.rootedGroves, b?.rootedGroves, view)
            ?: echoOutcome(
                Res.string.echo_sapling_outcome,
                pair.left.metrics.saplings.toInt(),
                pair.right.metrics.saplings.toInt(),
                view,
            )

        EchoKind.Homes -> echoOutcome(
            Res.string.echo_homes_outcome,
            pair.left.settlement?.homes?.toInt(),
            pair.right.settlement?.homes?.toInt(),
            view,
        )

        EchoKind.Household -> echoOutcome(
            Res.string.echo_families_outcome,
            pair.left.settlement?.residents?.toInt(),
            pair.right.settlement?.residents?.toInt(),
            view,
        )

        EchoKind.Well -> echoOutcome(
            Res.string.echo_well_outcome,
            pair.left.village.wells(),
            pair.right.village.wells(),
            view,
        )

        EchoKind.Clearing -> echoOutcome(
            Res.string.echo_clearing_outcome,
            pair.left.village?.cleared?.size,
            pair.right.village?.cleared?.size,
            view,
        )

        EchoKind.Burned -> echoOutcome(
            Res.string.echo_burned_ground_outcome,
            leftFire?.scars?.count { !it.felled },
            rightFire?.scars?.count { !it.felled },
            view,
        )

        EchoKind.Stand -> echoOutcome(
            Res.string.echo_stands_outcome,
            leftFire?.stands?.values?.count { it == Succession.Ash || it == Succession.Meadow },
            rightFire?.stands?.values?.count { it == Succession.Ash || it == Succession.Meadow },
            view,
        )

        else -> null
    }
    Board(modifier, padding = 8.dp) {
        if (groups.isEmpty()) {
            Text(
                stringResource(
                    if (pair.left.hash == pair.right.hash) {
                        Res.string.echo_no_difference
                    } else {
                        Res.string.echo_no_marked_difference
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (kind in kinds) {
                    if (kind == EchoKind.WetGround && EchoKind.Bank in groups) continue
                    Block(stringResource(kind.label()), {
                        selection = kind
                        onFocus(groups.getValue(kind).map { it.ground })
                    }, paint = if (selection == kind) Wood.WOAD else Wood.BEECH_LIGHT, size = BlockSize.Compact)
                }
                Block(
                    stringResource(if (view.echoEnabled) Res.string.echo_hide else Res.string.echo_show),
                    island::toggleEcho,
                    paint = Wood.BEECH_LIGHT,
                    size = BlockSize.Compact,
                )
            }
            if (context != null) Text(context, style = MaterialTheme.typography.bodySmall)
            val legend = when {
                kinds.any { it in FIRE_ECHO_KINDS } -> Res.string.echo_fire_legend
                kinds.any { it in VILLAGE_ECHO_KINDS } -> Res.string.echo_village_legend
                else -> Res.string.echo_legend
            }
            if (view.echoEnabled) {
                Text(
                    stringResource(legend),
                    style = MaterialTheme.typography.labelSmall,
                    color = Wood.WALNUT_SOFT,
                )
            }
        }
    }
}

private val VILLAGE_ECHO_KINDS = setOf(EchoKind.Homes, EchoKind.Well, EchoKind.Clearing, EchoKind.Household)
private val FIRE_ECHO_KINDS = setOf(EchoKind.Burned, EchoKind.Stand)

private fun VillageState?.wells() = this?.structures?.count { it.kind == StructureKind.Well && it.complete } ?: 0

@Composable
private fun echoOutcome(label: StringResource, left: Int?, right: Int?, view: ComparisonView): String? =
    if (left == null || right == null || left == right) {
        null
    } else {
        stringResource(label, if (left > right) view.left.title() else view.right.title())
    }

@Composable
private fun shortMomentLabel(moment: HistoryMoment, chapter: Chapter?): String {
    val label: StringResource = when (moment.kind) {
        HistoryMoment.Kind.Warning -> Res.string.echo_warning_short

        HistoryMoment.Kind.Fork -> Res.string.echo_fork_short

        HistoryMoment.Kind.Shortage -> if (chapter == Chapter.FadingGrove) {
            Res.string.echo_harvest_short
        } else {
            Res.string.echo_scarcity
        }

        HistoryMoment.Kind.AfterRain -> Res.string.echo_rains_short

        HistoryMoment.Kind.Petition -> Res.string.echo_petition_short

        HistoryMoment.Kind.Departure -> Res.string.echo_departure_short

        else -> return momentLabel(moment, chapter)
    }
    return stringResource(label)
}

@Composable
internal fun echoDay(tick: Long): String = dayLabel(tick, null)

internal fun HistoryMoment.rank() = when (kind) {
    HistoryMoment.Kind.Warning -> 0
    HistoryMoment.Kind.Fork -> 1
    HistoryMoment.Kind.Shortage -> 2
    HistoryMoment.Kind.Recovery -> 3
    HistoryMoment.Kind.AfterRain -> 4
    HistoryMoment.Kind.Petition -> 2
    HistoryMoment.Kind.Departure -> 3
    HistoryMoment.Kind.Intervention -> 5
}

@Composable
internal fun momentLabel(moment: HistoryMoment, chapter: Chapter?): String = when (moment.kind) {
    HistoryMoment.Kind.Warning -> stringResource(warningMoment(chapter))

    HistoryMoment.Kind.Fork -> stringResource(Res.string.echo_common_moment)

    HistoryMoment.Kind.Shortage -> stringResource(
        if (chapter == Chapter.FadingGrove) {
            Res.string.echo_shortage
        } else {
            Res.string.echo_scarcity
        },
    )

    HistoryMoment.Kind.Recovery -> stringResource(Res.string.echo_recovery)

    HistoryMoment.Kind.AfterRain -> stringResource(Res.string.echo_after_rain)

    HistoryMoment.Kind.Petition -> stringResource(Res.string.echo_petition)

    HistoryMoment.Kind.Departure -> stringResource(Res.string.echo_departure)

    HistoryMoment.Kind.Intervention -> checkNotNull(moment.intervention).marker.label(showTicks = false)
}

private fun EchoKind.label() = when (this) {
    EchoKind.Bank -> Res.string.echo_bank
    EchoKind.Field -> Res.string.echo_field
    EchoKind.Grove -> Res.string.echo_grove
    EchoKind.Homes -> Res.string.echo_homes
    EchoKind.WetGround -> Res.string.echo_wet_ground
    EchoKind.Well -> Res.string.echo_well
    EchoKind.Clearing -> Res.string.echo_clearing
    EchoKind.Household -> Res.string.echo_household
    EchoKind.Burned -> Res.string.echo_burned_ground
    EchoKind.Stand -> Res.string.echo_stands
}

private sealed interface ChronicleEntry {
    val tick: Long
    data class Command(val event: OwnedIntervention) : ChronicleEntry {
        override val tick get() = event.marker.tick
    }
    data class Wildlife(val event: WildlifeMoment) : ChronicleEntry {
        override val tick get() = event.tick
    }
    data class Village(val event: SettlementEvent) : ChronicleEntry {
        override val tick get() = event.tick
    }
    data class Household(val event: VillageEvent, val village: VillageState) : ChronicleEntry {
        override val tick get() = event.tick
        override fun equals(other: Any?) = other is Household && other.event == event
        override fun hashCode() = event.hashCode()
    }
    data class Moment(val event: HistoryMoment) : ChronicleEntry {
        override val tick get() = event.tick
    }
}

private fun ComparedBranch.chronicle(commands: List<OwnedIntervention>): List<ChronicleEntry> = buildList {
    commands.mapTo(this, ChronicleEntry::Command)
    projection.wildlife?.moments.orEmpty().mapTo(this, ChronicleEntry::Wildlife)
    settlementEvents.mapTo(this, ChronicleEntry::Village)
    village?.let { state -> state.chronicle.mapTo(this) { ChronicleEntry.Household(it, state) } }
    projection.shaping?.warningAt?.let { add(ChronicleEntry.Moment(HistoryMoment(it, HistoryMoment.Kind.Warning))) }
    projection.shaping?.welfare?.firstShortage?.let {
        add(ChronicleEntry.Moment(HistoryMoment(it, HistoryMoment.Kind.Shortage)))
    }
    projection.shaping?.welfare?.firstRecovery?.let {
        add(ChronicleEntry.Moment(HistoryMoment(it, HistoryMoment.Kind.Recovery)))
    }
}

@Composable
private fun ColumnScope.EchoChronicle(island: IslandLoad.Ready, view: ComparisonView) {
    val pair = view.pair ?: return
    val past = view.sharedPast?.tick
    val trails = remember(pair, past) {
        val left = pair.left.chronicle(pair.leftTrail + pair.sharedTrail)
        val right = pair.right.chronicle(pair.rightTrail + pair.sharedTrail)
        val shared = left.intersect(right.toSet()).filter { past != null && it.tick <= past }.toSet()
        Triple(shared.toList(), left.filterNot { it in shared }, right.filterNot { it in shared })
    }
    Text(
        stringResource(Res.string.echo_chronicle),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    if (trails.first.isNotEmpty()) {
        ChronicleTrail(stringResource(Res.string.echo_shared_past), trails.first, island, view)
    }
    ChronicleTrail(view.left.title(), trails.second, island, view)
    ChronicleTrail(view.right.title(), trails.third, island, view)
}

@Composable
private fun ColumnScope.ChronicleTrail(
    name: String,
    entries: List<ChronicleEntry>,
    island: IslandLoad.Ready,
    view: ComparisonView,
) {
    var limit by remember(name, view.target) { mutableIntStateOf(8) }
    val ordered = remember(entries) { entries.sortedByDescending { it.tick } }
    val chapter = island.chapter
    Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
    if (entries.isEmpty()) {
        Text(
            stringResource(Res.string.comparison_no_events),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    for (entry in ordered.take(limit)) {
        val label = when (entry) {
            is ChronicleEntry.Command -> entry.event.marker.label(showTicks = false)

            is ChronicleEntry.Moment -> when (entry.event.kind) {
                HistoryMoment.Kind.Shortage -> stringResource(Res.string.shape_shortage_event)
                HistoryMoment.Kind.Recovery -> stringResource(Res.string.shape_recovered_event)
                else -> momentLabel(entry.event, chapter)
            }

            is ChronicleEntry.Village -> entry.event.label(showTick = false)

            is ChronicleEntry.Household -> entry.event.describe(entry.village, chapter)

            is ChronicleEntry.Wildlife -> entry.event.description()
        }
        if (entry is ChronicleEntry.Command) {
            val source = entry.event
            OutlinedButton(onClick = { island.inspectComparisonEvent(source.branchId, source.marker) }) { Text(label) }
            val selected = view.event
            if (selected?.branchId == source.branchId && selected.tick == source.marker.tick &&
                selected.sequence == source.marker.sequence
            ) {
                val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                when {
                    view.outcomeFailed -> Text(stringResource(Res.string.timeline_seek_failed), live)
                    view.outcomes == null -> Text(stringResource(Res.string.comparison_event_loading), live)
                    else -> for (result in view.outcomes) Text(result.label(), live)
                }
            }
        } else {
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
        Text(echoDay(entry.tick), style = MaterialTheme.typography.labelSmall)
    }
    if (ordered.size > limit) {
        TextButton(onClick = { limit += 8 }) {
            Text(stringResource(Res.string.echo_more_events))
        }
    }
}

/**
 * The two histories' animals over time, on one graph, and in words at the moment on view: the kind whose numbers
 * differ most, counted in each history. Both come from replaying each history with the play rules.
 */
@Composable
private fun ColumnScope.TwoHistoriesPopulation(island: IslandLoad.Ready, view: ComparisonView) {
    val populations by island.populations.collectAsStateWithLifecycle()
    LaunchedEffect(island, view.left.id, view.right.id, view.left.head, view.right.head) { island.matchHistories() }
    view.livingOn?.let { behind ->
        Text(
            stringResource(
                Res.string.population_living_on,
                behind.title(),
                dayLabel(maxOf(view.left.head, view.right.head), null),
            ),
            Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Wood.WALNUT_SOFT,
        )
    }
    LaunchedEffect(island, view.left.id, view.left.head) { island.tracePopulation(view.left.id) }
    LaunchedEffect(island, view.right.id, view.right.head) { island.tracePopulation(view.right.id) }
    val left = populations[view.left.id]
    val right = populations[view.right.id]
    PopulationGraph(
        listOf(
            PopulationLine(view.left.title(), Wood.WOAD, left),
            PopulationLine(view.right.title(), Wood.MADDER, right),
        ),
        forkTick = view.sharedPast?.tick,
        markTick = view.tick,
        // Open on the parting: a little of the shared past, then both futures across the graph.
        fromTick = view.sharedPast?.tick?.let { fork ->
            (fork - maxOf(DAY_LENGTH / 2, (maxOf(view.left.head, view.right.head) - fork) / 2)).coerceAtLeast(0L)
        } ?: 0L,
    )
    if (view.echoEnabled && view.pair != null) {
        Text(
            stringResource(Res.string.echo_ghosts, if (view.showRight) view.left.title() else view.right.title()),
            style = MaterialTheme.typography.bodySmall,
            color = Wood.WALNUT_SOFT,
        )
    }
    val tick = view.tick ?: return
    val here = left?.at(tick) ?: return
    val there = right?.at(tick) ?: return
    val species = Species.entries.maxBy { abs(here[it] - there[it]) }
    val text = if (here[species] == there[species]) {
        stringResource(Res.string.population_same, dayLabel(tick, null))
    } else {
        stringResource(
            Res.string.population_difference,
            dayLabel(tick, null),
            species.plural(),
            here[species],
            view.left.title(),
            there[species],
            view.right.title(),
        )
    }
    Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
}
