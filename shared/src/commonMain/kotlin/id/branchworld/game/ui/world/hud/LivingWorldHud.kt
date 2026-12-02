package id.branchworld.game.ui.world.hud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.moments_title
import branchworld.shared.generated.resources.open_timeline
import branchworld.shared.generated.resources.skip_ahead
import branchworld.shared.generated.resources.skip_ahead_quiet
import branchworld.shared.generated.resources.skip_ahead_running
import branchworld.shared.generated.resources.skip_ahead_stop
import branchworld.shared.generated.resources.watch_note
import branchworld.shared.generated.resources.watch_start
import branchworld.shared.generated.resources.watch_stop
import branchworld.shared.generated.resources.world_menu
import id.branchworld.game.data.PlayerProfile
import id.branchworld.game.domain.journal.FieldJournal
import id.branchworld.game.domain.onboarding.TourTarget
import id.branchworld.game.domain.session.ComparisonView
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.domain.session.PlaceOutcome
import id.branchworld.game.domain.session.TimelineView
import id.branchworld.game.domain.tales.SkipAhead
import id.branchworld.game.domain.tales.Tale
import id.branchworld.game.domain.tales.TaleSifter
import id.branchworld.game.domain.tales.TaleSource
import id.branchworld.game.domain.watch.WatchDirector
import id.branchworld.game.platform.sound.WorldSound
import id.branchworld.game.ui.app.ShellLayout
import id.branchworld.game.ui.components.Board
import id.branchworld.game.ui.components.PegButton
import id.branchworld.game.ui.theme.GameIcons
import id.branchworld.game.ui.theme.LocalSpacing
import id.branchworld.game.ui.world.WorldOverlay
import id.branchworld.game.ui.world.WorldPanel
import id.branchworld.game.ui.world.WorldScreenState
import id.branchworld.game.ui.world.WorldSoundState
import id.branchworld.game.ui.world.comparison.ComparisonOverlay
import id.branchworld.game.ui.world.onboarding.tourAnchor
import id.branchworld.game.ui.world.worldTitle
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.projection.PlaceTool
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldPick
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.projection.project
import id.branchworld.simulation.runtime.WorldSpeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private val CORNER_PEG_GAP = 2.dp

/**
 * A living world's interface: its name and census, the creature card, the hand's notes, the bottom dock for time and
 * placement, and the corner pegs for the camera and menus.
 */
@Composable
internal fun BoxScope.LivingWorldHud(
    session: IslandLoad.Ready,
    pose: WorldRenderProjection?,
    comparison: ComparisonView?,
    timelineView: TimelineView?,
    ui: WorldScreenState,
    layout: ShellLayout,
    profile: PlayerProfile?,
    diagnostics: Boolean,
    sound: WorldSoundState,
    messages: HandMessages,
    hud: (@Composable () -> Unit)?,
    operations: CoroutineScope,
    updateProfile: ((PlayerProfile) -> PlayerProfile) -> Unit,
) {
    val spacing = LocalSpacing.current
    val wide = layout.wide
    // While the first-world tour runs, its notes alone say what to try next.
    val guided = profile?.onboarding?.active == true
    val tales = rememberTales(session, pose, timelineView)
    if (comparison == null && ui.overlay == null) LivingTop(session, pose, ui, layout, profile, guided, hud)
    if (comparison == null && ui.overlay == null && !guided && timelineView != null) {
        LivingMoments(session, timelineView, ui, pose, tales, wide)
    }
    SkipAheadEffect(session, pose, timelineView, tales, ui, active = comparison == null && ui.overlay == null)
    WatchCamera(session, pose, ui, active = comparison == null && ui.overlay == null)
    if (timelineView != null) JournalKeeper(session, pose, timelineView, updateProfile)
    val selected = ui.selectedId?.takeIf { id -> pose?.creatures?.any { it.id == id } == true }
    val card = selected?.let { id -> pose?.creatures?.firstOrNull { it.id == id } }
    val tool = ui.tool
    if (comparison == null && ui.overlay == null && ui.panel == null) {
        Column(
            Modifier.align(
                Alignment.BottomStart,
            ).safeDrawingPadding().padding(spacing.edge(10.dp)).tourAnchor(TourTarget.Dock),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ui.pastPick?.let { PastEdit(it, session, ui, pose, timelineView, sound, messages, operations) }
            if (card != null) SelectedCreature(card, checkNotNull(pose), session, ui, timelineView)
            if (ui.watching) HandNote(stringResource(Res.string.watch_note))
            if (ui.skipping) HandNote(stringResource(Res.string.skip_ahead_running))
            val note =
                ui.handNote
                    ?: if (!guided && pose?.life?.census?.values?.sum() == 0 && profile?.seen("living-hand") != true) {
                        ToolHint(tool)
                    } else {
                        null
                    }
            note?.let { HandNote(it) }
            LivingDock(session, ui, timelineView, layout, updateProfile)
        }
    }
    if (comparison != null) {
        ComparisonOverlay(
            comparison,
            Modifier.align(Alignment.Center).safeDrawingPadding().padding(spacing.edge(16.dp)),
            diagnostics = diagnostics,
        )
    }
}

/**
 * Watch mode: every second, the camera follows the animal most worth seeing ([WatchDirector]), held long enough to see
 * it happen. Moving the camera by hand hands it back to the player. Presentation only.
 */
@Composable
private fun WatchCamera(
    session: IslandLoad.Ready,
    pose: WorldRenderProjection?,
    ui: WorldScreenState,
    active: Boolean,
) {
    val travel by session.world.pointer.travel.collectAsStateWithLifecycle()
    val latest by rememberUpdatedState(pose)
    // The player's own camera move ends watching; the first value is where things stood when it began.
    val startTravel = remember(ui.watching) { travel }
    LaunchedEffect(travel) {
        if (ui.watching && travel != startTravel) {
            ui.watching = false
            ui.focus = null
        }
    }
    LaunchedEffect(ui.watching, active) {
        if (!ui.watching || !active) return@LaunchedEffect
        var subject: Long? = null
        var held = 0f
        while (true) {
            val creatures = latest?.creatures.orEmpty()
            val next = WatchDirector.choose(creatures, subject, held)
            if (next != subject) {
                subject = next
                held = 0f
                if (next != null) ui.requestFocus(WorldCamera.Focus.Creature(next))
            }
            delay(1_000)
            held += 1f
        }
    }
}

/**
 * Writes the field journal from what this history really does while it is played live: only events newer than when the
 * world opened, never while looking into the past or comparing histories. Each discovery is kept once per player.
 */
@Composable
private fun JournalKeeper(
    session: IslandLoad.Ready,
    pose: WorldRenderProjection?,
    view: TimelineView,
    updateProfile: ((PlayerProfile) -> PlayerProfile) -> Unit,
) {
    val currentUpdateProfile by rememberUpdatedState(updateProfile)
    val events = session.clock.state.chronicle?.events.orEmpty()
    var seen by remember(view.branchId) { mutableIntStateOf(events.maxOfOrNull { it.id } ?: 0) }
    val live = view.tick == view.active.head && !view.seeking
    val largestPack = pose?.life?.packs?.maxOfOrNull { it.members.size } ?: 0
    LaunchedEffect(events.lastOrNull()?.id, largestPack, live) {
        if (!live) return@LaunchedEffect
        val fresh = events.filter { it.id > seen }
        seen = maxOf(seen, events.maxOfOrNull { it.id } ?: 0)
        val found = FieldJournal.discoveries(fresh, largestPack, view.tick)
        if (found.isEmpty()) return@LaunchedEffect
        val slot = session.key.slot
        currentUpdateProfile { profile ->
            val journal = FieldJournal.record(profile.journal, found, slot, view.branchId)
            if (journal === profile.journal) profile else profile.copy(journal = journal)
        }
    }
}

/** How many ticks pass between two readings of a world's tales: a quarter of a second at normal speed. */
private const val TALE_READING_TICKS = 5L

/**
 * The tales the world in view tells now, most telling first ([TaleSifter]). Read again every few ticks rather than
 * every frame; the same moment always tells the same tales.
 */
@Composable
private fun rememberTales(
    session: IslandLoad.Ready,
    pose: WorldRenderProjection?,
    timelineView: TimelineView?,
): List<Tale> {
    val reading = (pose?.tick ?: 0L) / TALE_READING_TICKS
    return remember(session, timelineView?.branchId, reading, session.clock.state.chronicle?.nextId) {
        TaleSifter.sift(TaleSource.of(session.clock.state))
    }
}

/**
 * "Watch until something happens" ([SkipAhead]): runs the world at its fastest until it tells a new tale or turns,
 * then returns to normal speed and shows the moment. Any change of speed, pausing, looking into the past or comparing
 * histories ends it. Presentation only: the world runs exactly as it would at that speed by hand.
 */
@Composable
private fun SkipAheadEffect(
    session: IslandLoad.Ready,
    pose: WorldRenderProjection?,
    timelineView: TimelineView?,
    tales: List<Tale>,
    ui: WorldScreenState,
    active: Boolean,
) {
    val playback by session.clock.playback.collectAsStateWithLifecycle()
    val live = timelineView != null && timelineView.tick == timelineView.active.head && !timelineView.seeking
    val latestPose by rememberUpdatedState(pose)
    val latestTales by rememberUpdatedState(tales)
    val quiet = stringResource(Res.string.skip_ahead_quiet)
    val skipping = ui.skipping && active && live
    LaunchedEffect(skipping) {
        if (!skipping) {
            ui.skipping = false
            return@LaunchedEffect
        }
        val clock = session.clock
        val skip = SkipAhead.from(clock.state.tick, clock.state.chronicle?.events.orEmpty(), latestTales)
        ui.watching = false
        clock.setSpeed(WorldSpeed.Octuple)
        if (!clock.playback.value.playing) clock.togglePlaying()
        val stop = snapshotFlow {
            latestPose?.tick
            skip.check(clock.state.tick, clock.state.chronicle?.events.orEmpty(), latestTales)
        }.filterNotNull().first()
        clock.setSpeed(WorldSpeed.Normal)
        ui.skipping = false
        val living = latestPose?.creatures.orEmpty().mapTo(HashSet()) { it.id }
        when (stop) {
            is SkipAhead.Stop.Told -> ui.requestFocus(taleFocus(stop.tale, living, session.world.terrain))
            is SkipAhead.Stop.Turned -> ui.requestFocus(eventFocus(stop.event, living, session.world.terrain))
            SkipAhead.Stop.Quiet -> ui.note(quiet)
        }
    }
    // The player taking time back into their own hands ends skipping.
    LaunchedEffect(playback.speed, playback.playing) {
        if (ui.skipping && (playback.speed != WorldSpeed.Octuple || !playback.playing)) ui.skipping = false
    }
}

/** The pieces of the one-row dock, side by side. */
@Composable
private fun DockRow(content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        content()
    }
}

/**
 * Shows the first of [options] whose natural width fits the space, measured as laid out (so larger text sizes move to
 * a tighter option sooner); the last option is shown when none fits.
 */
@Composable
private fun FirstThatFits(vararg options: @Composable () -> Unit) {
    SubcomposeLayout { constraints ->
        val loose = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        var chosen = options.lastIndex
        for (index in options.indices) {
            if (index == options.lastIndex) break
            val width =
                subcompose("measure-$index", options[index]).maxOfOrNull { it.maxIntrinsicWidth(constraints.maxHeight) }
                    ?: 0
            if (width <= constraints.maxWidth) {
                chosen = index
                break
            }
        }
        val placeables = subcompose("shown-$chosen", options[chosen]).map { it.measure(constraints.copy(minWidth = 0)) }
        val width = placeables.maxOfOrNull { it.width } ?: 0
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) { placeables.forEach { it.place(0, 0) } }
    }
}

/** The player changed something in the past: start another history from here, or return to the present. */
@Composable
private fun PastEdit(
    pick: WorldPick,
    session: IslandLoad.Ready,
    ui: WorldScreenState,
    pose: WorldRenderProjection?,
    timelineView: TimelineView?,
    sound: WorldSoundState,
    messages: HandMessages,
    operations: CoroutineScope,
) {
    val tool = ui.tool
    PastEditPrompt(((pose?.tick ?: 0) / DAY_LENGTH + 1).toInt(), onBranch = {
        val name = messages.experiment((timelineView?.branches?.size ?: 1))
        ui.pastPick = null
        if (session.fork(name)) {
            sound.play(WorldSound.Fork)
            if (tool == PlaceTool.Eraser) {
                session.erase(pick)
            } else {
                pick.ground?.let { ground -> session.place(tool, ground) }
            }
        }
    }, onNow = {
        ui.pastPick = null
        operations.launch { session.switchBranch(session.timelineView.value.branchId) }
    })
}

@Composable
private fun SelectedCreature(
    card: CreaturePose,
    pose: WorldRenderProjection,
    session: IslandLoad.Ready,
    ui: WorldScreenState,
    timelineView: TimelineView?,
) {
    val following = (ui.focus as? WorldCamera.Focus.Creature)?.id == card.id
    CreatureCard(
        card,
        checkNotNull(pose).tick,
        pose.life?.packs?.firstOrNull { it.id == card.life?.packId }?.members?.size ?: 1,
        following,
        canRemove = timelineView?.editsAllowed == true,
        onFollow = {
            if (following) ui.focus = null else ui.requestFocus(WorldCamera.Focus.Creature(card.id))
        },
        onRemove = {
            when (session.erase(WorldPick(card.ground, creatureId = card.id))) {
                PlaceOutcome.ViewingPast -> ui.pastPick = WorldPick(card.ground, creatureId = card.id)
                else -> ui.selectedId = null
            }
        },
        onClose = {
            ui.selectedId = null
            ui.focus = null
        },
    )
}

/** Watch, moments, timeline and the menu, stacked down the top corner beneath the platform's own HUD. */
@Composable
private fun CornerPegs(session: IslandLoad.Ready, ui: WorldScreenState) {
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(CORNER_PEG_GAP)) {
        PegButton(
            GameIcons.BINOCULARS,
            stringResource(
                if (ui.watching) Res.string.watch_stop else Res.string.watch_start,
            ),
            {
                ui.watching = !ui.watching
                if (!ui.watching) ui.focus = null
            },
        )
        PegButton(
            GameIcons.SKIP,
            stringResource(if (ui.skipping) Res.string.skip_ahead_stop else Res.string.skip_ahead),
            { ui.skipping = !ui.skipping },
        )
        PegButton(
            GameIcons.BOOK,
            stringResource(Res.string.moments_title),
            {
                ui.showPanel(WorldPanel.Moments)
            },
            modifier = Modifier.tourAnchor(TourTarget.Moments),
        )
        PegButton(
            GameIcons.BRANCHES,
            stringResource(Res.string.open_timeline),
            {
                ui.showPanel(WorldPanel.Timeline)
            },
            modifier = Modifier.tourAnchor(TourTarget.Timeline),
        )
        PegButton(GameIcons.MENU, stringResource(Res.string.world_menu), {
            session.clock.pause()
            ui.overlay = WorldOverlay.Pause
        })
    }
}

/** The latest notable moment, offered as a card with a way to go and watch it. */
@Composable
private fun BoxScope.LivingMoments(
    session: IslandLoad.Ready,
    timelineView: TimelineView,
    ui: WorldScreenState,
    pose: WorldRenderProjection?,
    tales: List<Tale>,
    wide: Boolean,
) {
    val clock by session.clock.playback.collectAsStateWithLifecycle()
    MomentCard(
        session.clock.state.chronicle?.events.orEmpty(),
        tales,
        pose?.creatures.orEmpty().mapTo(HashSet()) { it.id },
        pose?.tick ?: 0L,
        timelineView.branchId,
        live = timelineView.tick == timelineView.active.head && !timelineView.seeking,
        fast = clock.speed.multiplier >= 4,
        terrain = session.world.terrain,
        onWatch = ui::requestFocus,
        // On a phone the name board fills the top corner, so the card sits beneath it.
        modifier = if (wide) {
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 12.dp)
        } else {
            Modifier.align(
                Alignment.TopStart,
            ).safeDrawingPadding().padding(start = 12.dp, end = 12.dp, top = 132.dp)
        },
    )
}

/**
 * Time and the place palette: one row when wide; on a phone, play and every speed on one row and the palette on the
 * next. Watch, moments, timeline and the menu stand in the top corner on every platform ([LivingTop]).
 */
@Composable
private fun LivingDock(
    session: IslandLoad.Ready,
    ui: WorldScreenState,
    timelineView: TimelineView?,
    layout: ShellLayout,
    updateProfile: ((PlayerProfile) -> PlayerProfile) -> Unit,
) {
    val tool = ui.tool
    val playback by session.clock.playback.collectAsStateWithLifecycle()
    val time = @Composable { cycle: Boolean ->
        TimeControls(
            playback.playing,
            playback.speed,
            enabled = timelineView?.seeking != true,
            wide = layout.wide,
            onToggle = session.clock::togglePlaying,
            onSpeed = session.clock::setSpeed,
            cycle = cycle,
        )
    }
    val palette = @Composable { compact: Boolean, oneRow: Boolean ->
        PlacePalette(tool, compact = compact, oneRow = oneRow, labelChosen = compact && !oneRow) {
            ui.tool = it
            if (it != PlaceTool.Inspect) updateProfile { p -> p.see("living-hand") }
        }
    }
    if (layout.wide) {
        // One row, never wrapped: labelled pieces when they fit, then icons with the chosen tool still named,
        // then one speed block that steps through the speeds.
        Board(padding = 6.dp, depth = 4.dp) {
            FirstThatFits(
                {
                    DockRow {
                        time(false)
                        palette(false, false)
                    }
                },
                {
                    DockRow {
                        time(false)
                        palette(true, false)
                    }
                },
                {
                    DockRow {
                        time(true)
                        palette(true, false)
                    }
                },
            )
        }
    } else {
        // A phone keeps the world in view: play and all four speeds on one row, the palette on the next.
        Board(Modifier.fillMaxWidth(), padding = if (layout.tightDock) 4.dp else 6.dp, depth = 4.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                time(false)
                palette(true, true)
            }
        }
    }
}

/**
 * The world's name board in the top corner, and opposite it a column: the platform's own HUD (the compass), then the
 * watch, moments, timeline and menu pegs. The same on every platform and size.
 */
@Composable
private fun BoxScope.LivingTop(
    session: IslandLoad.Ready,
    pose: WorldRenderProjection?,
    ui: WorldScreenState,
    layout: ShellLayout,
    profile: PlayerProfile?,
    guided: Boolean,
    hud: (@Composable () -> Unit)?,
) {
    val spacing = LocalSpacing.current
    val wide = layout.wide
    LivingTopBoard(
        worldTitle(session.key, profile),
        pose,
        wide,
        Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(spacing.edge(12.dp))
            .tourAnchor(TourTarget.NameBoard),
        guided = guided,
    )
    val pegs = ui.panel == null
    if ((hud != null && (!layout.sidePanel || ui.panel == null)) || pegs) {
        Column(
            Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(spacing.edge(12.dp))
                .widthIn(max = if (wide) 265.dp else 124.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(CORNER_PEG_GAP),
        ) {
            hud?.invoke()
            if (pegs) CornerPegs(session, ui)
        }
    }
}
