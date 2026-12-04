package id.branchworld.game.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import branchworld.shared.generated.resources.*
import id.branchworld.game.data.GameSettings
import id.branchworld.game.data.PlayerProfile
import id.branchworld.game.data.WorldCodeImport
import id.branchworld.game.data.key
import id.branchworld.game.domain.AUTOSAVE_QUIET_MILLIS
import id.branchworld.game.domain.IslandSessionKey
import id.branchworld.game.domain.autosaveMoments
import id.branchworld.game.domain.names.CreatureNames
import id.branchworld.game.domain.onboarding.OpeningBeat
import id.branchworld.game.domain.onboarding.OpeningFilm
import id.branchworld.game.domain.onboarding.TourProgress
import id.branchworld.game.domain.places
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.domain.watch.WatchDirector
import id.branchworld.game.platform.AppServices
import id.branchworld.game.platform.DevLog
import id.branchworld.game.platform.viewport.WorldViewport
import id.branchworld.game.ui.app.navigation.HomeScreen
import id.branchworld.game.ui.app.navigation.ShellRoute
import id.branchworld.game.ui.app.navigation.ShellState
import id.branchworld.game.ui.brand.BRAND_SEA
import id.branchworld.game.ui.brand.StartupBrand
import id.branchworld.game.ui.components.PlaceholderIsland
import id.branchworld.game.ui.home.HomeActions
import id.branchworld.game.ui.home.HomeRoute
import id.branchworld.game.ui.home.opening.OpeningFilmHost
import id.branchworld.game.ui.home.opening.OpeningFilmPlayer
import id.branchworld.game.ui.theme.GameTheme
import id.branchworld.game.ui.theme.LocalSpacing
import id.branchworld.game.ui.theme.LocalUi
import id.branchworld.game.ui.theme.Spacing
import id.branchworld.game.ui.theme.UiPreferences
import id.branchworld.game.ui.world.WorldActions
import id.branchworld.game.ui.world.WorldEffects
import id.branchworld.game.ui.world.WorldOverlay
import id.branchworld.game.ui.world.WorldScreen
import id.branchworld.game.ui.world.WorldScreenState
import id.branchworld.game.ui.world.WorldSoundState
import id.branchworld.game.ui.world.hud.HandMessages
import id.branchworld.game.ui.world.inspector.LocalCreatureNames
import id.branchworld.game.ui.world.onboarding.LocalTourAnchors
import id.branchworld.game.ui.world.onboarding.TourAnchors
import id.branchworld.simulation.ecology.life.PlacementCheck
import id.branchworld.simulation.ecology.life.WorldStart
import id.branchworld.simulation.projection.PlaceTool
import id.branchworld.simulation.projection.PlacementPreview
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.projection.WorldRenderSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * BranchWorld's interface on every platform: the title and its menus, or an open world over the 3D view. The host
 * lends its viewport, storage, sound and photos through [services]; [foreground] is false while the window is hidden.
 */
@OptIn(FlowPreview::class)
@Composable
fun App(services: AppServices, modifier: Modifier = Modifier, foreground: Boolean = true) {
    val viewport = services.viewport
    val sounds = services.sounds
    val shell = services.shell
    var state by rememberSaveable(stateSaver = ShellState.saver) { mutableStateOf(ShellState()) }
    val ui = rememberSaveable(saver = WorldScreenState.saver) { WorldScreenState() }
    val isWorld = state.route == ShellRoute.World
    val owner = LocalViewModelStoreOwner.current
    val retained = owner?.let { viewModel(viewModelStoreOwner = it) { AppViewModel(services.saveStore) } }
    val fallbackScope = rememberCoroutineScope()
    val model = retained ?: remember(services.saveStore) { AppViewModel(services.saveStore) }
    val islands = model.worlds
    val profiles = model.profiles
    val operations = retained?.viewModelScope ?: fallbackScope
    val profile by profiles.profile.collectAsState()
    val settings = profile?.settings ?: GameSettings()
    SideEffect { DevLog.developer = settings.developer }
    val storage by islands.saveStatus.collectAsStateWithLifecycle()
    val autosavedAt by islands.lastAutosave.collectAsStateWithLifecycle()
    val load by islands.state.collectAsStateWithLifecycle()
    val islandKey = state.island
    var comparisonDetailsOpen by rememberSaveable(state.terrain) { mutableStateOf(false) }
    val session = (load as? IslandLoad.Ready)?.takeIf { it.key == islandKey }
    val comparison = session?.comparison?.collectAsStateWithLifecycle()?.value
    val pose = session?.world?.poses?.collectAsStateWithLifecycle()?.value
    val interventions = session?.interventions?.collectAsStateWithLifecycle()?.value
    val timelineView = session?.timelineView?.collectAsStateWithLifecycle()?.value

    // The profile: settings, chapters, atlas and marks. The original single save is imported once, never rewritten.
    // A player with no island yet sees the living showcase behind the title, and a new player its opening film.
    val opening = rememberSaveable(saver = OpeningFilmPlayer.saver) { OpeningFilmPlayer() }
    LaunchedEffect(profiles) {
        profiles.load { loaded -> if (state.route == ShellRoute.Home) state = titleOpened(state, loaded, opening) }
    }
    LaunchedEffect(profiles) { profiles.keepWritten() }
    val profileReady = profile != null
    val failed = (load as? IslandLoad.Failed)?.key == islandKey
    val settled = viewport?.settled() != false
    val starting = titleStarting(viewport, isWorld, profileReady, failed, session != null && settled)
    val titleFilm = opening.takeIf { titleCanPlayFilm(isWorld, failed, viewport) }
    LaunchedEffect(islands, islandKey, profileReady) { if (profileReady) model.open(islandKey) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    AutosaveEffects(model, session, isWorld, lifecycle, operations)

    val playbackState = if (shell.playInUnfocusedWindow) Lifecycle.State.STARTED else Lifecycle.State.RESUMED
    val lifecycleState by lifecycle.currentStateAsState()
    val awake = foreground && lifecycleState.isAtLeast(playbackState)
    val sound = WorldSoundState(sounds, settings.worldSounds, awake, settings.music)
    val messages = HandMessages.current()
    val showcase = !isWorld && islandKey.isShowcase
    WorldEffects(
        session, ui, isWorld, pose, comparison, interventions, sound, lifecycle, foreground, playbackState,
        stillShowing = { state.stillShows(islandKey) },
        messages,
        onComparisonClose = { comparisonDetailsOpen = false },
        livesOnTitle = showcase,
        opening = titleFilm?.beat,
    )
    val filmSubject = openingSubject(opening, session, pose, titleFilm == null)

    // The camera follows what the interface is looking at, and previews where the hand would set something down.
    val placement = placementPreview(session, ui, isWorld, pose)
    val selected = ui.selectedId?.takeIf { id -> pose?.creatures?.any { it.id == id } == true }
    val cameraRequest = cameraRequest(ui, settings, isWorld, titleFilm, filmSubject, placement, selected, showcase)
    SideEffect { viewport?.present(cameraRequest) }

    val actions = ShellActions({ state }, { state = it }, ui, model, operations, session, islandKey, opening)
    val telling = actions.filmTelling(titleFilm == null || starting)
    val canGoBack = actions.canGoBack(isWorld, telling)
    val goBack: () -> Unit = {
        actions.back(isWorld, telling, comparing = comparison != null, comparisonDetailsOpen) {
            comparisonDetailsOpen = false
        }
    }
    shell.backHandler(canGoBack, goBack)

    val preferences =
        UiPreferences(settings.interfaceSounds && sounds != null, settings.reducedMotion) { sounds?.play(it) }
    GameTheme(settings.textScale, preferences) {
        BoxWithConstraints(
            modifier.fillMaxSize().background(
                if (shell.viewportUnderneath) Color.Transparent else BRAND_SEA,
            ).escapeGoesBack(canGoBack, goBack),
        ) {
            val layout = ShellLayout.of(this)
            val tourAnchors = remember { TourAnchors() }
            val names =
                remember(islandKey) { CreatureNames(CreatureNames.seedOf(islandKey.terrain.seed, islandKey.slot)) }
            CompositionLocalProvider(
                LocalSpacing provides Spacing(compact = layout.compact),
                LocalTourAnchors provides tourAnchors,
                LocalCreatureNames provides names,
            ) {
                ShellViewport(viewport, session?.world)
                if (!isWorld) {
                    TitleSide(
                        opening,
                        profileReady && !starting,
                        showFilm = !starting && titleFilm != null,
                        filmRunning = settled && awake && session != null,
                        onSeeFilm = { profiles.update(OpeningFilm::watched) },
                    ) {
                        HomeRoute(
                            state.screen, profile, canContinue = profileReady && !failed, failed = failed,
                            worldSounds = sounds != null, layout = layout, importCode = model.importCode,
                            actions = actions,
                            hud = viewport?.takeIf { session != null }?.let { { it.Hud() } },
                        )
                    }
                    StartupBrand(starting)
                } else {
                    WorldScreen(
                        session, failed, islandKey, ui, layout, profile, pose, comparison, timelineView, storage,
                        autosavedAt, viewport, services.photos, keepsWorlds = model.keepsWorlds, sound, messages,
                        comparisonDetailsOpen,
                        onComparisonDetails = {
                            comparisonDetailsOpen = it
                        }, operations = operations, photoScope = fallbackScope,
                        actions = actions,
                    )
                }
            }
        }
    }
}

/** Whether [key] is still the island on screen: the open world, or the living showcase behind the title. */
private fun ShellState.stillShows(key: IslandSessionKey) =
    island == key && (route == ShellRoute.World || island.isShowcase)

/**
 * The title once the [profile] has loaded: the island last played, or for a player with none yet the living showcase,
 * whose opening film begins here for a new player.
 */
private fun titleOpened(state: ShellState, profile: PlayerProfile, opening: OpeningFilmPlayer): ShellState {
    if (opening.film == null && OpeningFilm.shouldPlay(profile)) opening.play(take = 1)
    return state.selectIsland(profile.lastPlayed?.key() ?: IslandSessionKey.showcase())
}

/**
 * What the viewport shows: the film's shot and its subject while the opening plays, otherwise what the interface is
 * looking at. The living [showcase] behind the title keeps its clear day.
 */
private fun cameraRequest(
    ui: WorldScreenState,
    settings: GameSettings,
    isWorld: Boolean,
    opening: OpeningFilmPlayer?,
    filmSubject: Long?,
    placement: PlacementPreview?,
    selected: Long?,
    showcase: Boolean,
): WorldCamera {
    val filming = opening?.playing == true
    return WorldCamera(
        if (filming) filmSubject?.let(WorldCamera.Focus::Creature) else ui.focus,
        settings.reducedMotion,
        opening = !isWorld,
        focusRequest = ui.focusRequest,
        targetSites = ui.shapeSites,
        placement = placement,
        selected = selected,
        // The film shows the island as it is, without the inspector's little signs over the animals.
        signs = settings.behaviourSigns && !filming,
        openingShot = opening?.shot,
        titleDay = showcase,
    )
}

/**
 * The title's side of the shell: its menus, held back until the profile says whether a film comes first so they never
 * flash before one, and set down as the film's last shot settles; over them, the opening film while it plays.
 */
@Composable
private fun BoxScope.TitleSide(
    opening: OpeningFilmPlayer,
    profileReady: Boolean,
    showFilm: Boolean,
    filmRunning: Boolean,
    onSeeFilm: () -> Unit,
    menus: @Composable BoxScope.() -> Unit,
) {
    TitleMenus(profileReady && (!showFilm || opening.menuShown), menus)
    if (showFilm && opening.playing) OpeningFilmHost(opening, filmRunning, onSeeFilm)
}

/** The boot logo is shown only for the initial title, including after a settings or world round trip. */
@Composable
private fun titleStarting(
    viewport: WorldViewport?,
    isWorld: Boolean,
    profileReady: Boolean,
    failed: Boolean,
    sceneReady: Boolean,
): Boolean {
    val ready = isWorld || (profileReady && (failed || sceneReady))
    var starting by remember(viewport) { mutableStateOf(!ready) }
    LaunchedEffect(ready) { if (ready) starting = false }
    return starting && !ready
}

@Composable
private fun titleCanPlayFilm(isWorld: Boolean, islandFailed: Boolean, viewport: WorldViewport?) =
    !isWorld && !islandFailed && viewport?.failed() != true

@Composable
private fun BoxScope.ShellViewport(viewport: WorldViewport?, world: WorldRenderSource?) {
    if (viewport == null && world != null) {
        PlaceholderIsland(Modifier.matchParentSize())
    } else {
        viewport?.Viewport(Modifier.matchParentSize(), world)
    }
}

/** Keeps the open world whenever something worth keeping happens, and whenever the app stops. */
@Composable
private fun AutosaveEffects(
    model: AppViewModel,
    session: IslandLoad.Ready?,
    isWorld: Boolean,
    lifecycle: Lifecycle,
    operations: CoroutineScope,
) {
    LaunchedEffect(session, isWorld) {
        val island = session ?: return@LaunchedEffect
        if (!isWorld) return@LaunchedEffect
        model.autosave()
        island.autosaveMoments().drop(1).debounce(AUTOSAVE_QUIET_MILLIS).collect { model.autosave() }
    }
    DisposableEffect(lifecycle, session) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && session != null) operations.launch { model.autosave() }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

/** Where the player's hand would set something down, and whether it may, while a placing tool hovers the world. */
@Composable
private fun placementPreview(
    session: IslandLoad.Ready?,
    ui: WorldScreenState,
    isWorld: Boolean,
    pose: WorldRenderProjection?,
): PlacementPreview? {
    val living = session?.key?.living == true
    val tool = ui.tool
    val hover = session?.world?.pointer?.hover?.collectAsStateWithLifecycle()?.value
    return if (living && isWorld && tool.places && ui.overlay == null) {
        hover?.ground?.let { ground ->
            PlacementPreview(
                ground,
                tool,
                remember(ground, tool, pose?.tick) { session.placementCheck(tool, ground) } == PlacementCheck.Ok,
            )
        }
    } else {
        null
    }
}

/**
 * One step back inside an open world: a closing note, then an overlay, then a comparison, then a panel; with nothing
 * open, the world pauses under its menu.
 */
private fun WorldScreenState.stepBack(session: IslandLoad.Ready?, comparing: Boolean) {
    when {
        closed != null -> closed = null

        overlay != null -> overlay = null

        comparing -> session?.closeComparison()

        panel != null -> showPanel(null)

        else -> {
            session?.clock?.pause()
            overlay = WorldOverlay.Pause
        }
    }
}

/** Escape, released, takes the same step back as the system back gesture when there is somewhere to go. */
private fun Modifier.escapeGoesBack(canGoBack: Boolean, goBack: () -> Unit) = onPreviewKeyEvent {
    val escapeReleased = it.key == Key.Escape && it.type == KeyEventType.KeyUp
    if (escapeReleased && canGoBack) goBack()
    escapeReleased && canGoBack
}

/** What the title side and an open world can ask of the shell: open, leave, settings, saves and the profile. */
private class ShellActions(
    private val state: () -> ShellState,
    private val setState: (ShellState) -> Unit,
    private val ui: WorldScreenState,
    private val model: AppViewModel,
    private val operations: CoroutineScope,
    private val session: IslandLoad.Ready?,
    private val islandKey: IslandSessionKey,
    private val opening: OpeningFilmPlayer,
) : HomeActions,
    WorldActions {
    private val profiles = model.profiles

    override fun enter(key: IslandSessionKey, start: Boolean) {
        ui.showPanel(null)
        ui.overlay = null
        setState(state().selectIsland(key).openWorld())
        ui.autoStart = start
    }

    override fun createWorld(seed: Long, start: WorldStart, name: String) {
        ui.selectedId = null
        ui.tool = PlaceTool.Rabbit
        enter(profiles.createWorld(seed, start, name), start = true)
    }

    override fun show(screen: HomeScreen) = setState(state().show(screen))

    override fun openCode(result: WorldCodeImport.Open) {
        profiles.update { it.visit(result.entry) }
        enter(result.entry.key(), start = false)
    }

    override fun retry() {
        operations.launch { model.open(islandKey) }
    }

    override fun changeSettings(next: GameSettings) = profiles.update { it.copy(settings = next) }

    override fun replayTour() = profiles.update { it.copy(onboarding = TourProgress()) }

    override fun replayOpening() {
        profiles.update(OpeningFilm::replay)
        setState(state().show(HomeScreen.Title))
        opening.play(take = (opening.film?.take ?: 0) + 1)
    }

    override fun leave() {
        session?.clock?.pause()
        operations.launch { model.autosave() }
        ui.showPanel(null)
        ui.overlay = null
        setState(state().back())
    }

    override fun leaveTo(screen: HomeScreen) {
        leave()
        setState(state().show(screen))
    }

    override fun autosave() {
        operations.launch { model.autosave() }
    }

    override fun updateProfile(change: (PlayerProfile) -> PlayerProfile) = profiles.update(change)

    /** Whether the opening film is telling its beats over the title, so that back or Escape skips it. */
    fun filmTelling(hidden: Boolean) = !hidden && opening.playing && opening.film?.telling == true

    fun canGoBack(isWorld: Boolean, telling: Boolean) =
        telling || isWorld || ui.panel != null || state().screen != HomeScreen.Title

    /** The back gesture or Escape: skip the film, close what is open in the world, pause it, or return to the title. */
    fun back(isWorld: Boolean, telling: Boolean, comparing: Boolean, detailsOpen: Boolean, closeDetails: () -> Unit) {
        val worldOpen = ui.closed != null || ui.overlay != null || comparing || ui.panel != null
        when {
            telling -> opening.skip()
            detailsOpen && ui.closed == null && ui.overlay == null -> closeDetails()
            isWorld || worldOpen -> ui.stepBack(session, comparing)
            state().screen != HomeScreen.Title -> setState(state().show(HomeScreen.Title))
        }
    }
}

/** The title's menus, which set down as the opening film hands over to them, and at once when there is no film. */
@Composable
private fun BoxScope.TitleMenus(shown: Boolean, content: @Composable BoxScope.() -> Unit) {
    val reduced = LocalUi.current.reducedMotion
    AnimatedVisibility(
        shown,
        Modifier.matchParentSize(),
        enter = if (reduced) EnterTransition.None else fadeIn(tween(MENU_FADE_MILLIS)),
        exit = ExitTransition.None,
    ) {
        Box(Modifier.fillMaxSize(), content = content)
    }
}

/**
 * The creature the opening film's life shot settles on, chosen once as that shot begins from the animals near the
 * river's basin and kept while the film lasts.
 */
@Composable
private fun openingSubject(
    opening: OpeningFilmPlayer,
    session: IslandLoad.Ready?,
    pose: WorldRenderProjection?,
    isWorld: Boolean,
): Long? {
    var subject by remember { mutableStateOf<Long?>(null) }
    val latest by rememberUpdatedState(pose)
    val life = !isWorld && opening.beat == OpeningBeat.Life
    LaunchedEffect(life, session) {
        if (life) {
            subject = OpeningFilm.subject(
                latest?.creatures.orEmpty(),
                session?.world?.terrain,
                WatchDirector::interest,
            )
        }
    }
    LaunchedEffect(opening.playing) { if (!opening.playing) subject = null }
    // Once the creature has gone (eaten, or lifted), the film simply keeps to the river.
    return subject?.takeIf { id -> pose?.creatures?.any { it.id == id } == true }
}

private const val MENU_FADE_MILLIS = 600
