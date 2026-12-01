package id.branchworld.game.ui.world.onboarding

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.branchworld.game.data.PlayerProfile
import id.branchworld.game.domain.onboarding.FirstWorldTour
import id.branchworld.game.domain.onboarding.PickedCreature
import id.branchworld.game.domain.onboarding.TourStatus
import id.branchworld.game.domain.onboarding.TourTarget
import id.branchworld.game.domain.onboarding.WorldTourFacts
import id.branchworld.game.domain.session.ComparisonView
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.domain.session.TimelineView
import id.branchworld.game.platform.getPlatform
import id.branchworld.game.ui.app.ShellLayout
import id.branchworld.game.ui.theme.LocalSpacing
import id.branchworld.game.ui.world.WorldPanel
import id.branchworld.game.ui.world.WorldScreenState
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.projection.CameraInput
import id.branchworld.simulation.projection.ThoughtKind
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldRenderProjection
import kotlinx.coroutines.delay

/** How long a step may go without progress before its note offers a further hint. */
private const val STRUGGLE_MILLIS = 15_000L

/** How long the closing note stays if the player does not dismiss it. */
private const val FINALE_MILLIS = 12_000L

private val ENCOUNTERS =
    setOf(WorldEventKind.Hunted, WorldEventKind.Escaped, WorldEventKind.PackFormed, WorldEventKind.AnimalsFled)
private val FRIGHT = setOf(ThoughtKind.Alarmed, ThoughtKind.Fleeing, ThoughtKind.Hiding)

/**
 * Reads one moment of the open world into the facts the tour judges by. Everything comes from real state: the render
 * projection, the clock, the timeline, the chronicle and the camera the player moved by hand.
 */
internal fun worldTourFacts(
    slot: String,
    pose: WorldRenderProjection?,
    state: EcologyState?,
    ui: WorldScreenState,
    timeline: TimelineView?,
    comparing: Boolean,
    playing: Boolean,
    speed: Int,
    travel: id.branchworld.simulation.projection.CameraTravel,
): WorldTourFacts {
    val creatures = pose?.creatures.orEmpty()
    val picked = ui.selectedId?.let { id -> creatures.firstOrNull { it.id == id } }
    return WorldTourFacts(
        slot = slot,
        ready = pose != null && !comparing && ui.overlay == null && timeline?.seeking != true,
        tick = pose?.tick ?: 0,
        camera = travel,
        tool = ui.tool,
        placedRabbits = creatures.count { it.species == Species.Rabbit && it.life?.setDown == true },
        placedWolves = creatures.count { it.species == Species.Wolf && it.life?.setDown == true },
        rabbits = creatures.count { it.species == Species.Rabbit },
        wolves = creatures.count { it.species == Species.Wolf },
        planted = pose?.forage.orEmpty().count { it.planted },
        picked = picked?.let { PickedCreature(it.id, it.species, it.thought?.kind, it.ground.x, it.ground.z) },
        following = picked != null && (ui.focus as? WorldCamera.Focus.Creature)?.id == picked.id,
        playing = playing,
        speed = speed,
        frightenedRabbits = creatures.count { it.species == Species.Rabbit && it.thought?.kind in FRIGHT },
        newestEncounter =
        state?.chronicle?.events?.filter { it.kind in ENCOUNTERS }?.maxOfOrNull { it.id }?.toLong() ?: 0L,
        momentsOpen = ui.panel == WorldPanel.Moments,
        timelineOpen = ui.panel == WorldPanel.Timeline,
        viewingPast = timeline != null && timeline.tick < timeline.active.head,
        branches = timeline?.branches?.size ?: 1,
    )
}

/**
 * The first-world tour over an open living world: it begins on a new player's first world, reads the world each
 * moment, moves on only when the player or the world really did the thing asked, keeps its progress in the profile,
 * and draws its notes and the light on the piece to use. It never acts on the world.
 */
@Composable
internal fun BoxScope.FirstWorldTourHost(
    session: IslandLoad.Ready,
    pose: WorldRenderProjection?,
    ui: WorldScreenState,
    timelineView: TimelineView?,
    comparison: ComparisonView?,
    layout: ShellLayout,
    profile: PlayerProfile,
    anchors: TourAnchors,
    updateProfile: ((PlayerProfile) -> PlayerProfile) -> Unit,
) {
    val currentUpdateProfile by rememberUpdatedState(updateProfile)
    val progress = profile.onboarding

    // The closing note appears only when the tour finishes here, not when a finished profile is opened later.
    var finale by remember { mutableStateOf(false) }
    var wasActive by remember { mutableStateOf(progress.active) }
    LaunchedEffect(progress.status) {
        if (wasActive && progress.status == TourStatus.Completed) finale = true
        wasActive = progress.active
    }
    LaunchedEffect(finale) {
        if (finale) {
            delay(FINALE_MILLIS)
            finale = false
        }
    }

    // A tour that is done, skipped or only offered reads nothing from the world.
    if (!progress.active && progress.status != TourStatus.NotStarted) {
        if (finale && ui.overlay == null && comparison == null) {
            TourFinale(onClose = { finale = false }, modifier = notePlacement(anchors, layout))
        }
        return
    }

    val playback by session.clock.playback.collectAsStateWithLifecycle()
    val travel by session.world.pointer.travel.collectAsStateWithLifecycle()
    val facts = worldTourFacts(
        session.key.slot, pose, session.clock.state, ui, timelineView,
        comparing =
        comparison != null,
        playing = playback.playing, speed = playback.speed.multiplier, travel = travel,
    )

    // A new player's first world begins the tour. Activities advance it automatically as the world changes.
    val automaticProgress = if (progress.status == TourStatus.NotStarted && facts.ready) {
        FirstWorldTour.begin(progress, facts)
    } else {
        FirstWorldTour.advance(progress, facts)
    }
    LaunchedEffect(automaticProgress) {
        if (automaticProgress != progress) {
            currentUpdateProfile { if (it.onboarding == progress) it.copy(onboarding = automaticProgress) else it }
        }
    }

    val cue = FirstWorldTour.cue(progress, facts)
    var struggling by remember { mutableStateOf(false) }
    LaunchedEffect(cue?.line, progress.step, progress.marks) {
        struggling = false
        delay(STRUGGLE_MILLIS)
        struggling = true
    }

    if (!facts.ready || cue == null) return
    val noteSpot = notePlacement(anchors, layout)
    val skip = { updateProfile { it.copy(onboarding = FirstWorldTour.skip(it.onboarding)) } }
    TourSpotlight(
        cue.target?.let {
            anchors[it]
        },
        cue.dim && cue.target?.let { anchors[it] } != null,
        Modifier.fillMaxSize(),
    )
    if (progress.step == FirstWorldTour.WELCOME) {
        TourWelcome(
            onShow = { updateProfile { it.copy(onboarding = FirstWorldTour.accept(it.onboarding, facts)) } },
            onExplore = skip,
            modifier = noteSpot,
        )
    } else {
        val input = cue.input ?: if (getPlatform().touchFirst) CameraInput.Touch else CameraInput.Pointer
        TourNote(
            cue,
            input,
            FirstWorldTour.position(progress),
            struggling,
            onNext = {
                updateProfile { profile ->
                    val current = profile.onboarding
                    if (current.step == progress.step && current.slot == progress.slot) {
                        profile.copy(onboarding = FirstWorldTour.next(current, facts))
                    } else {
                        profile
                    }
                }
            },
            onSkip = skip,
            modifier = noteSpot,
        )
    }
}

/**
 * Where the tour's note sits: just above the dock and the creature card when there is room, so it is read beside the
 * pieces it talks about; otherwise in a corner the open panel leaves free. It never covers the dock, nor the column of
 * pegs in the top corner (on short windows it stands just left of them).
 */
@Composable
private fun BoxScope.notePlacement(anchors: TourAnchors, layout: ShellLayout): Modifier {
    val density = LocalDensity.current
    val spacing = LocalSpacing.current
    val dock = anchors[TourTarget.Dock]
    val name = anchors[TourTarget.NameBoard]
    with(density) {
        val roomAbove = dock?.top?.toDp()
        return when {
            dock != null && roomAbove != null && roomAbove >= 240.dp ->
                Modifier.align(Alignment.BottomStart)
                    .padding(start = dock.left.toDp(), bottom = (layout.height - roomAbove + 10.dp).coerceAtLeast(0.dp))
                    .padding(end = 12.dp)

            dock != null -> Modifier.align(
                Alignment.TopEnd,
            ).safeDrawingPadding().padding(top = 12.dp, end = spacing.edge(12.dp) + CORNER_PEGS_WIDTH)

            layout.sidePanel -> Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(spacing.edge(12.dp))

            else -> Modifier.align(Alignment.TopCenter).padding(top = (name?.bottom?.toDp() ?: 0.dp) + 10.dp)
                .padding(horizontal = spacing.edge(12.dp))
        }
    }
}

/** The width the top corner's column of pegs takes, with its gap. */
private val CORNER_PEGS_WIDTH = 64.dp
