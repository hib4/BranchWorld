package id.branchworld.game.ui.world

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import id.branchworld.game.domain.HandResult
import id.branchworld.game.domain.MusicPolicy
import id.branchworld.game.domain.onboarding.OpeningBeat
import id.branchworld.game.domain.playMusic
import id.branchworld.game.domain.session.ComparisonView
import id.branchworld.game.domain.session.InterventionFeedback
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.domain.useHand
import id.branchworld.game.domain.worldAmbience
import id.branchworld.game.platform.sound.WorldAmbience
import id.branchworld.game.platform.sound.WorldSound
import id.branchworld.game.platform.sound.WorldSoundPlayer
import id.branchworld.game.ui.world.hud.HandMessages
import id.branchworld.simulation.core.SHAPING_RULES_VERSION
import id.branchworld.simulation.ecology.Intervention
import id.branchworld.simulation.ecology.InterventionResult
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.projection.ThoughtKind
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldRenderProjection
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * What an open world does on its own while the interface shows it: run its clock, answer taps of the player's hand,
 * sound its weather and fire, and let notes and camera focus lapse.
 */
@Composable
internal fun WorldEffects(
    session: IslandLoad.Ready?,
    ui: WorldScreenState,
    isWorld: Boolean,
    pose: WorldRenderProjection?,
    comparison: ComparisonView?,
    interventions: InterventionFeedback?,
    sound: WorldSoundState,
    lifecycle: Lifecycle,
    foreground: Boolean,
    playbackState: Lifecycle.State,
    /** Whether this world is still the one on screen; read each tick by the running clock. */
    stillShowing: () -> Boolean,
    messages: HandMessages,
    onComparisonClose: () -> Unit,
    /** The title's showcase island lives on behind the menus: its clock runs though no world is open. */
    livesOnTitle: Boolean = false,
    /** The opening film's beat, which the soundscape follows while the film tells it. */
    opening: OpeningBeat? = null,
) {
    val currentStillShowing by rememberUpdatedState(stillShowing)
    val currentOnComparisonClose by rememberUpdatedState(onComparisonClose)
    val living = session?.key?.living == true
    val clock = session?.clock
    val planting = interventions?.applied?.firstOrNull { it.kind == Intervention.Reforest && it.amount > 0 }
    PlantingNotice(session, ui, planting, sound)
    val shower = pose?.shaping?.shower
    val liveRain = interventions?.applied?.firstOrNull { it.kind == Intervention.Rain && it.amount > 0 }
    LaunchedEffect(session, liveRain) {
        if (comparison == null && liveRain != null) sound.play(WorldSound.RainChime)
    }
    AutoStart(session, ui, isWorld)
    ThunderCue(session, pose, sound, isWorld && comparison == null)
    val animalsHeard = living && sound.active && isWorld && comparison == null
    if (animalsHeard && pose?.interpolateCreatures == true) AnimalCues(checkNotNull(session), pose, sound)
    sound.sounds?.let { WorldSoundscape(it, sound, pose, isWorld, opening) }
    val running = isWorld || livesOnTitle
    LaunchedEffect(clock, lifecycle, running, foreground, playbackState) {
        if (clock != null && running && foreground) {
            // The showcase island begins wild and simply lives; nothing the player did set it going.
            if (!isWorld && !clock.playback.value.playing) clock.togglePlaying()
            lifecycle.repeatOnLifecycle(playbackState) {
                clock.run(isActive = { currentStillShowing() && lifecycle.currentState.isAtLeast(playbackState) })
            }
        }
    }
    HandTaps(session, ui, living && isWorld, comparison != null, sound, messages)
    LaunchedEffect(session, pose?.branchId?.takeIf { comparison == null }, comparison != null) {
        ui.focus = null
        if (comparison == null) currentOnComparisonClose()
    }
    val creatureFocus = ui.focus as? WorldCamera.Focus.Creature
    if (creatureFocus != null && pose?.creatures?.none { it.id == creatureFocus.id } == true) {
        LaunchedEffect(creatureFocus) { ui.focus = null }
    }
    val noteText = ui.handNote
    LaunchedEffect(noteText, ui.handNoteAt) {
        if (noteText != null) {
            delay(2_600)
            ui.clearNote()
        }
    }
}

/** Lets each cue through at most once per its own interval of real time. */
private class CueGate {
    private val last = mutableMapOf<WorldSound, kotlin.time.TimeSource.Monotonic.ValueTimeMark>()

    fun open(cue: WorldSound, everyMillis: Long): Boolean {
        val previous = last[cue]
        if (previous != null && previous.elapsedNow().inWholeMilliseconds < everyMillis) return false
        last[cue] = kotlin.time.TimeSource.Monotonic.markNow()
        return true
    }
}

/** Announces a grove the player planted, once per planting, then lets the note lapse. */
@Composable
private fun PlantingNotice(
    session: IslandLoad.Ready?,
    ui: WorldScreenState,
    planting: InterventionResult?,
    sound: WorldSoundState,
) {
    LaunchedEffect(session) { ui.plantingNotice = null }
    LaunchedEffect(session, planting) {
        if (session == null || planting == null) {
            ui.plantingNotice = null
            ui.announcedPlanting = null
            return@LaunchedEffect
        }
        val terrain = session.key.terrain
        val branchId = session.timelineView.value.branchId
        val event = "${terrain.worldgenVersion}/${terrain.seed}/$branchId/${planting.tick}/${planting.region}"
        if (ui.announcedPlanting == event) return@LaunchedEffect
        ui.announcedPlanting = event
        ui.plantingNotice = planting.amount
        sound.play(WorldSound.Grove)
        delay(5_000)
        ui.plantingNotice = null
    }
}

/**
 * A living world's animals are heard as well as seen: a pack's howl, a rabbit's alarm thump, the scuffle of a catch.
 * Each is read from the world as it plays live (never while seeking or comparing), and each kind is heard at most
 * once in a while, so a busy island never becomes noise.
 */
@Composable
private fun AnimalCues(session: IslandLoad.Ready, pose: WorldRenderProjection, sound: WorldSoundState) {
    val thoughts = pose.creatures.mapNotNull { it.thought?.kind }
    val howling = ThoughtKind.Howling in thoughts
    val thumping = ThoughtKind.Alarmed in thoughts
    val catches = session.clock.state.chronicle?.events?.lastOrNull { it.kind == WorldEventKind.Hunted }?.id
    val gate = remember(session) { CueGate() }
    LaunchedEffect(session, howling) {
        if (howling && gate.open(WorldSound.WolfHowl, 9_000)) sound.play(WorldSound.WolfHowl)
    }
    LaunchedEffect(session, thumping) {
        if (thumping && gate.open(WorldSound.RabbitThump, 4_000)) sound.play(WorldSound.RabbitThump)
    }
    val heardCatch = remember(session) { mutableStateOf(catches) }
    LaunchedEffect(session, catches) {
        if (catches != null && catches != heardCatch.value) {
            heardCatch.value = catches
            if (gate.open(WorldSound.CatchScuffle, 2_000)) sound.play(WorldSound.CatchScuffle)
        }
    }
}

/** The ambient soundscape follows the weather and fire; music follows the same weather even with ambience off. */
@Composable
private fun WorldSoundscape(
    sounds: WorldSoundPlayer,
    sound: WorldSoundState,
    pose: WorldRenderProjection?,
    isWorld: Boolean,
    opening: OpeningBeat?,
) {
    val shower = pose?.shaping?.shower
    val fire = pose?.fire
    val sink by rememberUpdatedState(sounds)
    val mix = worldAmbience(
        sound.enabled,
        sound.active,
        pose?.climate,
        calledRain = shower != null,
        dryStorm = !fire?.storm.isNullOrEmpty(),
        burning = !fire?.burning.isNullOrEmpty(),
    )
    // The film opens on the sea at dawn: surf and wind, then the island's birds as life arrives.
    val heard = if (opening == OpeningBeat.Beginning && mix == WorldAmbience.Sunlit) WorldAmbience.Twilight else mix
    LaunchedEffect(heard) { sink.setAmbience(heard) }
    DisposableEffect(Unit) { onDispose { sink.setAmbience(WorldAmbience.Silent) } }
    // Music follows the same weather as the soundscape, even when the soundscape itself is switched off.
    val weather = worldAmbience(
        enabled = true,
        active = true,
        pose?.climate,
        calledRain = shower != null,
        dryStorm = !fire?.storm.isNullOrEmpty(),
        burning = !fire?.burning.isNullOrEmpty(),
    )
    // Music waits for life to find its way in the film; the sea at dawn is heard alone.
    val mood = MusicPolicy.mood(isWorld, weather).takeUnless { opening == OpeningBeat.Beginning }
    val moods = remember { MutableStateFlow(mood) }
    SideEffect { moods.value = mood }
    LaunchedEffect(sounds, sound.music && sound.active, isWorld) {
        if (sound.music && sound.active) playMusic(sounds, isWorld, moods)
    }
}

/** The player's hand on a living world: each tap inspects, places, lifts or explains why it cannot. */
@Composable
private fun HandTaps(
    session: IslandLoad.Ready?,
    ui: WorldScreenState,
    active: Boolean,
    comparing: Boolean,
    sound: WorldSoundState,
    messages: HandMessages,
) {
    val tool = ui.tool
    LaunchedEffect(session, active, tool) {
        val island = session ?: return@LaunchedEffect
        if (!active) return@LaunchedEffect
        island.world.pointer.taps.collect { pick ->
            if (ui.overlay != null || comparing) return@collect
            when (val result = island.useHand(tool, pick)) {
                is HandResult.Inspect -> {
                    ui.selectedId = result.creatureId
                    result.creatureId?.let { ui.requestFocus(WorldCamera.Focus.Creature(it)) }
                }

                is HandResult.Done -> sound.play(result.sound)

                is HandResult.NeedsNewHistory -> ui.pastPick = result.pick

                is HandResult.Refused -> ui.note(messages.of(result.check, tool))

                HandResult.Busy -> ui.note(messages.busy)

                HandResult.NothingToLift -> ui.note(messages.erase)

                HandResult.Ignored -> Unit
            }
        }
    }
}

/** A story or sandbox begun from the menus starts its clock once the island is ready. */
@Composable
private fun AutoStart(session: IslandLoad.Ready?, ui: WorldScreenState, isWorld: Boolean) {
    val clock = session?.clock
    LaunchedEffect(session, ui.autoStart, isWorld) {
        if (!ui.autoStart || !isWorld || clock == null) return@LaunchedEffect
        ui.autoStart = false
        if (clock.state.tick == 0L && !clock.playback.value.playing) {
            if (session.chapter == Chapter.FadingGrove && session.key.rules >= SHAPING_RULES_VERSION) {
                clock.playTo(240)
            } else {
                clock.togglePlaying()
            }
        }
    }
}

/** Thunder sounds with a lightning strike seen live; a still image after seeking shows the bolt in silence. */
@Composable
private fun ThunderCue(
    session: IslandLoad.Ready?,
    pose: WorldRenderProjection?,
    sound: WorldSoundState,
    live: Boolean,
) {
    val fire = pose?.fire
    val thunderAt = pose?.takeIf { fire?.lightning != null }?.let { it.tick - checkNotNull(fire).lightningAge }
    LaunchedEffect(session, pose?.branchId, thunderAt) {
        // A still image after seeking shows the bolt without replaying its sound.
        val heardLive = sound.active && live
        if (heardLive && pose?.interpolateCreatures == true && thunderAt != null) {
            sound.play(WorldSound.Thunder)
        }
    }
    // A living world's animals are heard as well as seen: a pack's howl, a rabbit's alarm thump, the scuffle of a
    // catch. Each is read from the world as it plays live (never while seeking or comparing), and each kind is
    // heard at most once in a while, so a busy island never becomes noise.
}
