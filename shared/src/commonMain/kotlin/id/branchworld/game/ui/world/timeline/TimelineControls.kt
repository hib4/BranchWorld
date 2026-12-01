package id.branchworld.game.ui.world.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.comparison_needs_fork
import branchworld.shared.generated.resources.comparison_open
import branchworld.shared.generated.resources.echo_branch_start
import branchworld.shared.generated.resources.echo_past_fork
import branchworld.shared.generated.resources.grove_applied
import branchworld.shared.generated.resources.history_branch_mark
import branchworld.shared.generated.resources.history_fire_out_mark
import branchworld.shared.generated.resources.history_fire_start_mark
import branchworld.shared.generated.resources.history_keeper_mark
import branchworld.shared.generated.resources.history_next_mark
import branchworld.shared.generated.resources.history_previous_mark
import branchworld.shared.generated.resources.history_turning_mark
import branchworld.shared.generated.resources.plan_marker
import branchworld.shared.generated.resources.plants_applied
import branchworld.shared.generated.resources.return_turning_point
import branchworld.shared.generated.resources.save_cancel
import branchworld.shared.generated.resources.settlement_inspector
import branchworld.shared.generated.resources.shape_did_not_apply
import branchworld.shared.generated.resources.shape_fork_here
import branchworld.shared.generated.resources.shape_grove_marker
import branchworld.shared.generated.resources.shape_next_harvest
import branchworld.shared.generated.resources.shape_rain_arrived
import branchworld.shared.generated.resources.shape_rain_marker
import branchworld.shared.generated.resources.shape_refuge_applied
import branchworld.shared.generated.resources.shape_refuge_marker
import branchworld.shared.generated.resources.shape_return_warning
import branchworld.shared.generated.resources.shape_timeline_position_percent
import branchworld.shared.generated.resources.shape_watch_recovery
import branchworld.shared.generated.resources.shape_watch_warning
import branchworld.shared.generated.resources.supplement_applied
import branchworld.shared.generated.resources.timeline_branch
import branchworld.shared.generated.resources.timeline_branch_limit
import branchworld.shared.generated.resources.timeline_command_limit
import branchworld.shared.generated.resources.timeline_create
import branchworld.shared.generated.resources.timeline_default_name
import branchworld.shared.generated.resources.timeline_earlier_events
import branchworld.shared.generated.resources.timeline_firebreak_applied
import branchworld.shared.generated.resources.timeline_firebreak_marker
import branchworld.shared.generated.resources.timeline_fork
import branchworld.shared.generated.resources.timeline_fork_at
import branchworld.shared.generated.resources.timeline_forked_at
import branchworld.shared.generated.resources.timeline_name
import branchworld.shared.generated.resources.timeline_past
import branchworld.shared.generated.resources.timeline_play_to
import branchworld.shared.generated.resources.timeline_queued_event
import branchworld.shared.generated.resources.timeline_range
import branchworld.shared.generated.resources.timeline_reforest_event
import branchworld.shared.generated.resources.timeline_rename
import branchworld.shared.generated.resources.timeline_rename_title
import branchworld.shared.generated.resources.timeline_scrubber
import branchworld.shared.generated.resources.timeline_seek
import branchworld.shared.generated.resources.timeline_seek_failed
import branchworld.shared.generated.resources.timeline_seeking
import branchworld.shared.generated.resources.timeline_supplement_event
import branchworld.shared.generated.resources.timeline_tick_entry
import branchworld.shared.generated.resources.timeline_watch_half_day
import branchworld.shared.generated.resources.world_tick
import id.branchworld.game.data.Bookmark
import id.branchworld.game.domain.onboarding.TourTarget
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.domain.session.TimelineView
import id.branchworld.game.platform.keepFromSystemGestures
import id.branchworld.game.ui.components.Block
import id.branchworld.game.ui.components.BlockSize
import id.branchworld.game.ui.legacy.title
import id.branchworld.game.ui.legacy.warningMoment
import id.branchworld.game.ui.theme.Wood
import id.branchworld.game.ui.world.echo.echoDay
import id.branchworld.game.ui.world.inspector.label
import id.branchworld.game.ui.world.inspector.regionName
import id.branchworld.game.ui.world.onboarding.tourAnchor
import id.branchworld.game.ui.world.title
import id.branchworld.simulation.core.SHAPING_RULES_VERSION
import id.branchworld.simulation.ecology.Intervention
import id.branchworld.simulation.ecology.InterventionResult
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.settlement.SETTLEMENT_TURN
import id.branchworld.simulation.ecology.settlement.SettlementEvent
import id.branchworld.simulation.ecology.settlement.VillageEventKind
import id.branchworld.simulation.projection.BranchTreeEntry
import id.branchworld.simulation.projection.InterventionMarker
import id.branchworld.simulation.projection.RECENT_INTERVENTIONS
import id.branchworld.simulation.projection.fractionAt
import id.branchworld.simulation.projection.inTreeOrder
import id.branchworld.simulation.projection.tickAt
import id.branchworld.simulation.timeline.BranchSummary
import id.branchworld.simulation.timeline.FADING_GROVE_RECOVERY
import id.branchworld.simulation.timeline.HistoryEntry
import id.branchworld.simulation.timeline.MAX_BRANCH_NAME_LENGTH
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

@Composable
internal fun ColumnScope.TimelineControls(
    island: IslandLoad.Ready,
    diagnostics: Boolean,
    bookmarks: List<Bookmark>,
    onFork: () -> Unit,
) {
    val view by island.timelineView.collectAsStateWithLifecycle()
    TimelinePanel(island, view, diagnostics || island.key.rules < SHAPING_RULES_VERSION, bookmarks, onFork)
}

@Composable
private fun ColumnScope.TimelinePanel(
    island: IslandLoad.Ready,
    view: TimelineView,
    showTicks: Boolean,
    bookmarks: List<Bookmark>,
    onFork: () -> Unit,
) {
    val operations = rememberCoroutineScope()
    val input = rememberSaveable(view.branchId) { mutableStateOf("") }
    var forkDialog by remember { mutableStateOf(false) }
    var renameDialog by remember { mutableStateOf(false) }
    val branch = view.active
    val entry = TickEntry(island, view, input.value, LocalFocusManager.current, operations)
    val feedback by island.interventions.collectAsStateWithLifecycle()
    val markers = remember(island, branch.id, branch.interventionCount, feedback.queued) { island.markers(branch.id) }
    val executed = remember(markers) { markers.filterNot { it.queued } }
    val milestones = remember(island, branch.id, branch.milestoneCount) { island.settlementEvents(branch.id) }
    val warning = island.warningTick
    val marks = rememberScrubMarks(island, branch, executed, milestones, bookmarks)
    val tree = remember(view.branches) { view.branches.inTreeOrder() }

    Text(stringResource(Res.string.timeline_branch, branch.title()), style = MaterialTheme.typography.titleMedium)
    BranchTree(island, view, tree, showTicks, operations)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { renameDialog = true }, enabled = !view.seeking) {
            Text(stringResource(Res.string.timeline_rename))
        }
        Block(
            stringResource(Res.string.comparison_open),
            island::openComparison,
            enabled = !view.seeking && tree.size > 1,
            paint = Wood.WOAD,
            size = BlockSize.Small,
        )
    }
    if (tree.size == 1) Text(stringResource(Res.string.comparison_needs_fork))
    if (showTicks) Text(stringResource(Res.string.timeline_range, branch.start.toString(), branch.head.toString()))
    if (warning != null) ReturnToWarning(island, operations)
    TimelineScrubberRow(island, view, marks, executed, showTicks, operations)
    if (showTicks) {
        OutlinedTextField(
            value = input.value,
            onValueChange = { if (it.length <= 19 && it.all { char -> char in '0'..'9' }) input.value = it },
            modifier = Modifier.widthIn(max = 220.dp).submitTickOnEnter(entry::submit),
            label = { Text(stringResource(Res.string.timeline_tick_entry)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { entry.submit() }),
            enabled = !view.seeking,
            singleLine = true,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showTicks) {
            OutlinedButton(onClick = entry::seek, enabled = entry.canSeek) {
                Text(stringResource(Res.string.timeline_seek))
            }
            OutlinedButton(onClick = entry::playTo, enabled = entry.canPlay) {
                Text(stringResource(Res.string.timeline_play_to))
            }
        } else if (view.tick < Long.MAX_VALUE - SETTLEMENT_TURN) {
            WatchOnButtons(island, view)
        }
        OutlinedButton(
            onClick = {
                island.clock.pause()
                forkDialog = true
            },
            modifier = Modifier.tourAnchor(TourTarget.Fork),
            enabled = !view.seeking && view.canFork,
        ) { Text(stringResource(Res.string.timeline_fork)) }
    }
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    TimelineStatus(view, showTicks)
    EventShortcuts(island, view, executed, markers, showTicks, operations)
    for (result in feedback.applied) Text(result.label(showTicks), live)
    if (milestones.isNotEmpty()) SettlementMilestones(island, view, milestones, showTicks, operations)
    if (forkDialog) {
        BranchNameDialog(
            title = if (showTicks) {
                stringResource(Res.string.timeline_fork_at, view.tick.toString())
            } else {
                stringResource(Res.string.shape_fork_here)
            },
            action = stringResource(Res.string.timeline_create),
            suggestedName = stringResource(Res.string.timeline_default_name, view.branches.size + 1),
            onDismiss = { forkDialog = false },
            onFork = {
                if (island.fork(it)) {
                    forkDialog = false
                    onFork()
                }
            },
        )
    }
    if (renameDialog) {
        BranchNameDialog(
            title = stringResource(Res.string.timeline_rename_title, branch.title()),
            action = stringResource(Res.string.timeline_rename),
            suggestedName = branch.title(),
            onDismiss = { renameDialog = false },
            onFork = { if (island.renameActive(it)) renameDialog = false },
        )
    }
}

@Composable
private fun BranchNameDialog(
    title: String,
    action: String,
    suggestedName: String,
    onDismiss: () -> Unit,
    onFork: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(suggestedName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= MAX_BRANCH_NAME_LENGTH) name = it },
                label = { Text(stringResource(Res.string.timeline_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onFork(name) }, enabled = name.isNotBlank()) {
                Text(action)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.save_cancel)) }
        },
    )
}

@Composable
internal fun TimelineScrubber(
    range: LongRange,
    tick: Long,
    enabled: Boolean,
    markers: List<Long> = emptyList(),
    onStart: () -> Unit = {},
    showTicks: Boolean = true,
    snapToMarkers: Boolean = false,
    previewLabel: (@Composable (Long) -> String)? = null,
    scrubMarks: List<ScrubMark> = emptyList(),
    onSeek: (Long) -> Unit,
) {
    var drag by remember(range.first, range.last) { mutableStateOf<Float?>(null) }
    val value = drag ?: range.fractionAt(tick)
    val label = stringResource(Res.string.timeline_scrubber)
    val marks = remember(range, markers, scrubMarks) {
        (scrubMarks + markers.map { ScrubMark(it, ScrubMarkKind.TurningPoint) }).filter { it.tick in range }
            .sortedBy { it.kind }.distinctBy { it.tick }.sortedBy { it.tick }
    }
    fun target(fraction: Float) = range.snappedTick(fraction, marks.takeIf { snapToMarkers }.orEmpty())
    val position = if (showTicks) {
        stringResource(Res.string.world_tick, range.tickAt(value).toString())
    } else {
        stringResource(Res.string.shape_timeline_position_percent, (value * 100).toInt())
    }
    val preview = previewLabel?.invoke(drag?.let(::target) ?: tick)
    val previousLabel = stringResource(Res.string.history_previous_mark)
    val nextLabel = stringResource(Res.string.history_next_mark)
    val scrubColors = SliderDefaults.colors(activeTrackColor = Wood.WOAD, inactiveTrackColor = Wood.BEECH_EDGE)
    val seekMark by rememberUpdatedState<(Long) -> Unit> { target ->
        onStart()
        onSeek(target)
    }
    // One column: callers may wrap the scrubber in a Box (the tour anchor), which would stack the label on the track.
    Column(Modifier.fillMaxWidth()) {
        if (preview != null) Text(preview, style = MaterialTheme.typography.labelLarge)
        Slider(
            value = value,
            onValueChange = {
                if (drag == null) onStart()
                drag = it
            },
            onValueChangeFinished = {
                val released = drag
                drag = null
                if (released != null) onSeek(target(released))
            },
            modifier = Modifier.fillMaxWidth().keepFromSystemGestures().semantics {
                contentDescription = label
                stateDescription = preview ?: position
                if (enabled &&
                    marks.isNotEmpty()
                ) {
                    customActions = markActions(marks, tick, previousLabel, nextLabel, seekMark)
                }
            },
            enabled = enabled && range.first < range.last,
            colors = scrubColors,
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier.height(6.dp),
                    enabled = enabled && range.first < range.last,
                    colors = scrubColors,
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp,
                )
            },
            thumb = {
                Box(
                    Modifier.size(22.dp).background(if (enabled) Wood.WELD else Wood.BEECH_EDGE, CircleShape)
                        .border(2.dp, Wood.edgeOf(Wood.WELD), CircleShape),
                )
            },
        )
        if (marks.isNotEmpty()) {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            fun position(mark: ScrubMark, width: Float): Float {
                val fraction = range.fractionAt(mark.tick)
                return width * if (rtl) 1f - fraction else fraction
            }
            Canvas(
                Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 11.dp)
                    .pointerInput(marks, range, rtl, enabled) {
                        if (enabled) {
                            detectTapGestures { tap ->
                                val width = size.width.toFloat()
                                marks.minByOrNull { kotlin.math.abs(position(it, width) - tap.x) }
                                    ?.takeIf { kotlin.math.abs(position(it, width) - tap.x) <= 20.dp.toPx() }
                                    ?.let { seekMark(it.tick) }
                            }
                        }
                    },
            ) {
                for (mark in marks) {
                    val center = Offset(position(mark, size.width), 8.dp.toPx())
                    when (mark.kind) {
                        ScrubMarkKind.Bookmark -> {
                            drawLine(
                                Wood.WOAD,
                                center.copy(y = 2.dp.toPx()),
                                center.copy(y = 17.dp.toPx()),
                                1.5.dp.toPx(),
                            )
                            val x = center.x - if (center.x > size.width - 7.dp.toPx()) 7.dp.toPx() else 0f
                            drawRect(Wood.WOAD, Offset(x, 2.dp.toPx()), Size(7.dp.toPx(), 6.dp.toPx()))
                        }

                        ScrubMarkKind.FireStart, ScrubMarkKind.FireOut -> drawCircle(Wood.MADDER, 3.5.dp.toPx(), center)

                        ScrubMarkKind.TurningPoint -> drawCircle(Wood.UMBER, 3.5.dp.toPx(), center)

                        ScrubMarkKind.Keeper -> drawCircle(Wood.WOAD, 2.5.dp.toPx(), center)
                    }
                }
            }
        }
    }
}

internal data class ScrubMark(val tick: Long, val kind: ScrubMarkKind)

internal enum class ScrubMarkKind {
    Bookmark,
    FireStart,
    FireOut,
    TurningPoint,
    Keeper,
    ;

    fun caption() = when (this) {
        Bookmark -> Res.string.history_branch_mark
        FireStart -> Res.string.history_fire_start_mark
        FireOut -> Res.string.history_fire_out_mark
        TurningPoint -> Res.string.history_turning_mark
        Keeper -> Res.string.history_keeper_mark
    }
}

private fun id.branchworld.simulation.timeline.HistoryBrowser.entriesTurningPoints(branchId: Int): List<ScrubMark> =
    entries.filter { it.branchId == branchId }.mapNotNull { entry ->
        val kind = when (entry) {
            is HistoryEntry.World -> when (entry.event.kind) {
                WorldEventKind.FireStarted -> ScrubMarkKind.FireStart
                WorldEventKind.FireOut -> ScrubMarkKind.FireOut
                WorldEventKind.HouseholdLeft -> ScrubMarkKind.TurningPoint
                else -> null
            }

            is HistoryEntry.Village -> when (entry.event.kind) {
                VillageEventKind.PetitionRaised, VillageEventKind.HouseholdLeft -> ScrubMarkKind.TurningPoint
                else -> null
            }

            else -> null
        }
        kind?.let { ScrubMark(entry.tick, it) }
    }

@Composable
internal fun InterventionMarker.label(showTicks: Boolean = true): String {
    plan?.let { return stringResource(Res.string.plan_marker, stringResource(it.title())) }
    if (kind == Intervention.Rain) return stringResource(Res.string.shape_rain_marker, regionName(region))
    if (kind == Intervention.Protect) return stringResource(Res.string.shape_refuge_marker, regionName(region))
    if (kind == Intervention.Firebreak) return stringResource(Res.string.timeline_firebreak_marker, regionName(region))
    if (!showTicks && kind == Intervention.Reforest) {
        return stringResource(Res.string.shape_grove_marker, regionName(region))
    }
    val resource = if (kind == Intervention.Reforest) {
        Res.string.timeline_reforest_event
    } else {
        Res.string.timeline_supplement_event
    }
    return stringResource(resource, regionName(region), tick.toString())
}

@Composable
internal fun InterventionResult.label(showTicks: Boolean = false): String {
    if (amount == 0 && (!showTicks || kind == Intervention.Rain)) return stringResource(Res.string.shape_did_not_apply)
    if (kind == Intervention.Rain) return stringResource(Res.string.shape_rain_arrived)
    if (kind == Intervention.Protect) return stringResource(Res.string.shape_refuge_applied, regionName(region))
    if (kind == Intervention.Firebreak) return stringResource(Res.string.timeline_firebreak_applied, regionName(region))
    if (!showTicks && kind == Intervention.Reforest) {
        return stringResource(branchworld.shared.generated.resources.Res.string.grove_applied, amount)
    }
    val resource = if (kind == Intervention.Reforest) Res.string.plants_applied else Res.string.supplement_applied
    return stringResource(resource, tick.toString(), regionName(region), amount)
}

internal fun Modifier.submitTickOnEnter(submit: () -> Boolean): Modifier = onPreviewKeyEvent {
    it.type == KeyEventType.KeyDown && (it.key == Key.Enter || it.key == Key.NumPadEnter) && submit()
}

private const val HALF_DAY = id.branchworld.simulation.ecology.environment.DAY_LENGTH / 2

/** Every history in tree order, the shown one selected; a tap switches to another. */
@Composable
private fun BranchTree(
    island: IslandLoad.Ready,
    view: TimelineView,
    tree: List<BranchTreeEntry>,
    showTicks: Boolean,
    operations: CoroutineScope,
) {
    val branch = view.active
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((entry, depth) in tree) {
            val active = entry.id == branch.id
            val detail = if (!showTicks) {
                null
            } else {
                stringResource(
                    if (entry.parentId == null) Res.string.timeline_range else Res.string.timeline_forked_at,
                    entry.start.toString(),
                    entry.head.toString(),
                )
            }
            Block(
                entry.title(),
                { if (!active) operations.launch { island.switchBranch(entry.id) } },
                Modifier.fillMaxWidth().padding(start = (depth.coerceAtMost(5) * 9).dp),
                selected = active,
                enabled = !view.seeking,
                detail = detail,
                paint = if (active) Wood.WOAD else Wood.BEECH_LIGHT,
                size = BlockSize.Compact,
            )
        }
    }
}

@Composable
private fun TimelineScrubberRow(
    island: IslandLoad.Ready,
    view: TimelineView,
    marks: List<ScrubMark>,
    executed: List<InterventionMarker>,
    showTicks: Boolean,
    operations: CoroutineScope,
) {
    val branch = view.active
    val warning = island.warningTick
    Box(Modifier.fillMaxWidth().tourAnchor(TourTarget.Scrubber)) {
        TimelineScrubber(
            branch.start..branch.head,
            view.tick,
            !view.seeking,
            scrubMarks = marks,
            onStart = island.clock::pause,
            showTicks = showTicks,
            snapToMarkers = !showTicks,
            previewLabel = if (showTicks) {
                null
            } else {
                { tick ->
                    when (tick) {
                        warning -> stringResource(warningMoment(island.chapter))

                        branch.start -> stringResource(Res.string.echo_branch_start)

                        else -> executed.lastOrNull { it.tick == tick }?.label(false)
                            ?: marks.firstOrNull { it.tick == tick }?.kind?.caption()?.let {
                                stringResource(it) + " · " +
                                    echoDay(tick)
                            }
                            ?: echoDay(tick)
                    }
                }
            },
        ) { requested ->
            if (requested != view.tick) operations.launch { island.seek(requested) }
        }
    }
}

/** Plays on to the next moment worth seeing: half a day in a living world, else the warning or the next harvest. */
@Composable
private fun FlowRowScope.WatchOnButtons(island: IslandLoad.Ready, view: TimelineView) {
    val warning = island.warningTick
    val chapter = island.chapter == Chapter.FadingGrove
    val watchWarning = chapter && view.tick < 240
    val nextHarvest = (view.tick / SETTLEMENT_TURN + 1) * SETTLEMENT_TURN
    // A living world has no harvests: watch on to the next half day instead.
    val living = island.key.living
    val halfDay = (view.tick / HALF_DAY + 1) * HALF_DAY
    OutlinedButton(onClick = {
        island.playTo(
            if (living) {
                halfDay
            } else if (watchWarning) {
                240L
            } else {
                nextHarvest
            },
        )
    }, enabled = !view.seeking) {
        Text(
            stringResource(
                if (living) {
                    Res.string.timeline_watch_half_day
                } else if (watchWarning) {
                    Res.string.shape_watch_warning
                } else {
                    Res.string.shape_next_harvest
                },
            ),
        )
    }
    if (chapter && warning != null && view.tick < FADING_GROVE_RECOVERY) {
        OutlinedButton(onClick = { island.playTo(FADING_GROVE_RECOVERY) }, enabled = !view.seeking) {
            Text(stringResource(Res.string.shape_watch_recovery))
        }
    }
}

/** The player's recent acts around the shown moment, and those still waiting to happen. */
@Composable
private fun ColumnScope.EventShortcuts(
    island: IslandLoad.Ready,
    view: TimelineView,
    executed: List<InterventionMarker>,
    markers: List<InterventionMarker>,
    showTicks: Boolean,
    operations: CoroutineScope,
) {
    val previousEvents = executed.indexOfLast { it.tick <= view.tick } + 1
    val nearby =
        executed.subList((previousEvents - RECENT_INTERVENTIONS).coerceAtLeast(0), previousEvents).asReversed() +
            listOfNotNull(executed.getOrNull(previousEvents))
    if (nearby.isNotEmpty() || markers.any { it.queued }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (marker in nearby) {
                OutlinedButton(
                    onClick = { operations.launch { island.seekEvent(marker.tick) } },
                    enabled = !view.seeking,
                ) { Text(marker.label(showTicks)) }
            }
        }
        for (marker in markers.asSequence().filter { it.queued }.take(RECENT_INTERVENTIONS)) {
            Text(stringResource(Res.string.timeline_queued_event, marker.label(showTicks)))
        }
        if (previousEvents > RECENT_INTERVENTIONS) {
            Text(stringResource(Res.string.timeline_earlier_events))
        }
    }
}

@Composable
private fun ColumnScope.SettlementMilestones(
    island: IslandLoad.Ready,
    view: TimelineView,
    milestones: List<SettlementEvent>,
    showTicks: Boolean,
    operations: CoroutineScope,
) {
    Text(stringResource(Res.string.settlement_inspector), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (milestone in milestones) {
            OutlinedButton(
                onClick = { operations.launch { island.seek(milestone.tick) } },
                enabled = !view.seeking && milestone.tick != view.tick,
            ) { Text(milestone.label(showTicks)) }
        }
    }
}

/** The tick at [fraction] of the range, drawn to the nearest of [marks] within reach; the ends never snap. */
private fun LongRange.snappedTick(fraction: Float, marks: List<ScrubMark>): Long {
    val unsnapped = tickAt(fraction)
    if (marks.isEmpty() || fraction <= 0f || fraction >= 1f) return unsnapped
    val closest = marks.minByOrNull { abs(fractionAt(it.tick) - fraction) }?.tick
    return closest?.takeIf { abs(fractionAt(it) - fraction) <= 0.022f } ?: unsnapped
}

/** Accessibility actions that jump to the mark before and after [tick]. */
private fun markActions(
    marks: List<ScrubMark>,
    tick: Long,
    previousLabel: String,
    nextLabel: String,
    seek: (Long) -> Unit,
): List<CustomAccessibilityAction> = buildList {
    marks.lastOrNull { it.tick < tick }?.let { mark ->
        add(
            CustomAccessibilityAction(previousLabel) {
                seek(mark.tick)
                true
            },
        )
    }
    marks.firstOrNull { it.tick > tick }?.let { mark ->
        add(
            CustomAccessibilityAction(nextLabel) {
                seek(mark.tick)
                true
            },
        )
    }
}

/** Every moment the scrubber marks: the player's bookmarks and acts, turning points, the warning and milestones. */
@Composable
private fun rememberScrubMarks(
    island: IslandLoad.Ready,
    branch: BranchSummary,
    executed: List<InterventionMarker>,
    milestones: List<SettlementEvent>,
    bookmarks: List<Bookmark>,
): List<ScrubMark> {
    val warning = island.warningTick
    val turns = remember(island, branch.id, branch.head) { island.history(branch.id).entriesTurningPoints(branch.id) }
    return remember(executed, milestones, warning, turns, bookmarks, branch.id) {
        bookmarks.filter { it.branchId == branch.id }.map { ScrubMark(it.tick, ScrubMarkKind.Bookmark) } +
            turns + listOfNotNull(warning?.let { ScrubMark(it, ScrubMarkKind.TurningPoint) }) +
            milestones.map { ScrubMark(it.tick, ScrubMarkKind.TurningPoint) } +
            executed.map { ScrubMark(it.tick, ScrubMarkKind.Keeper) }
    }
}

@Composable
private fun ReturnToWarning(island: IslandLoad.Ready, operations: CoroutineScope) {
    val label = if (island.chapter ==
        Chapter.FadingGrove
    ) {
        Res.string.shape_return_warning
    } else {
        Res.string.return_turning_point
    }
    OutlinedButton(onClick = { operations.launch { island.returnToWarning() } }, enabled = island.canReturnToWarning) {
        Text(stringResource(label))
    }
}

/** Seeking, a failed seek, a past moment, and the limits on histories and commands. */
@Composable
private fun ColumnScope.TimelineStatus(view: TimelineView, showTicks: Boolean) {
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (view.seeking) Text(stringResource(Res.string.timeline_seeking), live)
    if (view.failed) Text(stringResource(Res.string.timeline_seek_failed), live)
    if (view.tick < view.active.head) {
        Text(stringResource(if (showTicks) Res.string.timeline_past else Res.string.echo_past_fork))
    }
    if (!view.canFork) Text(stringResource(Res.string.timeline_branch_limit))
    if (view.commandLimitReached) Text(stringResource(Res.string.timeline_command_limit))
}

/** A typed tick: seek to it within the shown history, or play on to it when it lies ahead. */
private class TickEntry(
    private val island: IslandLoad.Ready,
    view: TimelineView,
    input: String,
    private val focus: FocusManager,
    private val operations: CoroutineScope,
) {
    private val target = input.toLongOrNull()
    val canSeek =
        !view.seeking && target != null && target in view.active.start..view.active.head && target != view.tick
    val canPlay = !view.seeking && target != null && target > view.tick

    fun seek() {
        focus.clearFocus()
        target?.let { operations.launch { island.seek(it) } }
    }

    fun playTo() {
        focus.clearFocus()
        target?.let(island::playTo)
    }

    /** Seeks or plays on as the tick allows; false when it allows neither. */
    fun submit(): Boolean {
        when {
            canSeek -> seek()
            canPlay -> playTo()
            else -> return false
        }
        return true
    }
}
