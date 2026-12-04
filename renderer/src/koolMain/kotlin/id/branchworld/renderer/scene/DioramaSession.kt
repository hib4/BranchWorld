package id.branchworld.renderer.scene

import de.fabmax.kool.KoolContext
import de.fabmax.kool.math.Vec3f
import de.fabmax.kool.math.Vec4f
import de.fabmax.kool.pipeline.backend.stats.BackendStats
import de.fabmax.kool.scene.Node
import de.fabmax.kool.scene.Scene
import de.fabmax.kool.util.Time
import de.fabmax.kool.util.releaseDelayed
import id.branchworld.game.platform.DevLog
import id.branchworld.game.platform.viewport.ViewportMessage
import id.branchworld.renderer.camera.FocusFraming
import id.branchworld.renderer.camera.PreviewController
import id.branchworld.renderer.camera.ViewportStatus
import id.branchworld.renderer.camera.eye
import id.branchworld.renderer.diagnostics.DioramaOutput
import id.branchworld.renderer.diagnostics.FrameTiming
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.placeSigns
import id.branchworld.renderer.lighting.CoastalLight
import id.branchworld.renderer.lighting.coastalLight
import id.branchworld.renderer.scene.effects.FireDetails
import id.branchworld.renderer.scene.effects.ShapingDetails
import id.branchworld.renderer.scene.life.CreatureModels
import id.branchworld.renderer.scene.life.ForageMeshes
import id.branchworld.renderer.scene.life.HerdTrail
import id.branchworld.renderer.scene.life.LifeDetails
import id.branchworld.renderer.scene.life.LivingEcho
import id.branchworld.renderer.scene.life.LocalDetails
import id.branchworld.renderer.scene.life.ThoughtSignMeshes
import id.branchworld.renderer.scene.life.VillageModels
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.projection.ClimatePose
import id.branchworld.simulation.projection.FirePose
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.projection.WorldRenderSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Draws the world the [controller] shows, every frame on Kool's render thread: builds the island scene when a world
 * opens, moves the camera toward its focus, lights it for the weather, and hands each frame's poses to the scene's
 * details. Asset loading runs in the scene's own coroutine scope and is dropped if the world changes meanwhile.
 */
internal class DioramaSession(
    private val context: KoolContext,
    private val controller: PreviewController,
    private val output: DioramaOutput? = null,
    private val onIdle: (() -> Unit)? = null,
) {
    private var island: IslandScene? = null
    private var renderedWorld: WorldRenderSource? = null
    private var load: Job? = null
    private var creatures: CreatureModels? = null
    private var forage: ForageMeshes? = null
    private var previousRegion: WorldCamera.Focus.Region? = null
    private var highlight: Node? = null
    private var shapingDetails: ShapingDetails? = null
    private var fireDetails: FireDetails? = null
    private var livingEcho: LivingEcho? = null
    private var herdTrail: HerdTrail? = null
    private var localDetails: LocalDetails? = null
    private var lifeDetails: LifeDetails? = null
    private var thoughtSigns: ThoughtSignMeshes? = null
    private var previousClimate: ClimatePose? = null
    private var previousOpening = false
    private var previousTitleDay = false
    private var filmLit = false
    private val framing = FocusFraming()
    private var pines: PineForest? = null
    private var settlements: VillageModels? = null
    private var assetFrame = -1
    private var idleAfterFrame: Int? = null
    private val timing = FrameTiming("renderer", measureDraws = true)
    private var timingMode: String? = null

    init {
        context.onRender += { update() }
        context.onShutdown += { dispose(delay = false) }
    }

    private fun update() {
        // Scene creation, mutation, and removal run on Kool's frontend render thread.
        val world = controller.renderWorld
        if (world == null) {
            dispose(delay = true)
            if (idleAfterFrame?.let { Time.frameCount >= it } == true) {
                idleAfterFrame = null
                onIdle?.invoke()
            }
            return
        }
        if (renderedWorld !== world) dispose(delay = true)
        idleAfterFrame = null
        val parts = island ?: open(world)
        val current = parts.scene
        current.isVisible = controller.foreground.value
        if (!current.isVisible) return
        val request = controller.presentation.value
        val snapshot = world.poses.value
        if (request.focus !is WorldCamera.Focus.Creature) framing.release()
        showRegion(current, world, request, snapshot.shaping != null)
        val filming = controller.advanceOpening(Time.deltaT, world.terrain, filmFraming(world, request, snapshot))
        if (!filming && controller.tracking) followFocus(world, request, snapshot)
        val pose = controller.camera.value
        val eye = pose.eye()
        parts.look(Vec3f(eye.x, eye.y, eye.z), Vec3f(pose.targetX, pose.targetY, pose.targetZ), pose.distance)

        val wildlife = creatures
        val time = if (request.reducedMotion) 0f else Time.gameTime.toFloat()
        val fire = snapshot.fire
        val dryStorm = !fire?.storm.isNullOrEmpty() && snapshot.climate?.weather == Weather.Dry
        relight(parts, request, snapshot, dryStorm)
        val light = parts.light
        livingEcho?.show(snapshot.livingEcho)
        herdTrail?.show(snapshot.ranges, snapshot.settlements.orEmpty())
        val mode = timingMode(snapshot, dryStorm)
        if (mode != timingMode) {
            timingMode = mode
            timing.reset()
        }
        val shower = shapingDetails?.show(snapshot.shaping, request.targetSites, time, request.reducedMotion)
        fireDetails?.show(fire, time, request.reducedMotion, light.sun, targeting = request.targetSites.isNotEmpty())
        animateWeather(parts, light, time, request.reducedMotion, snapshot, shower)
        // The fine blades are subpixel at survey height on a smaller render budget.
        parts.fineGrass.isVisible = output != null || pose.distance < 12.4f
        showLife(world, snapshot, request, time, Point3(eye.x, eye.y, eye.z), light)
        output?.update()
        if (wildlife != null && wildlife.ready && settlements?.ready != false) {
            reportReady(world, mode)
        }
    }

    /** Which kind of scene a frame draws, so frame timings are compared like with like. */
    private fun timingMode(snapshot: WorldRenderProjection, dryStorm: Boolean): String {
        val fire = snapshot.fire
        return when {
            snapshot.livingEcho?.isEmpty == false -> "echo-on"
            !fire?.burning.isNullOrEmpty() -> "fire-active"
            dryStorm -> "dry-storm"
            fire != null -> "fire-quiet"
            else -> "echo-off"
        }
    }

    /** The sky's flash in the first ticks after a lightning strike. */
    private fun strikeFlash(fire: FirePose?): Float {
        val age = fire?.takeIf { it.lightning != null }?.lightningAge ?: return 0f
        return 0.22f * (1f - age / 5f).coerceIn(0f, 1f)
    }

    /**
     * Lights [parts] for the world's sky and weather, re-lit only when they change; while the opening film plays, its
     * own grade lights it instead, and the world's sky comes back afresh once the film ends.
     */
    private fun relight(parts: IslandScene, request: WorldCamera, snapshot: WorldRenderProjection, dryStorm: Boolean) {
        val filmLight = controller.openingLight
        if (filmLight != null) {
            if (parts.light != filmLight) parts.show(filmLight)
            filmLit = true
            return
        }
        val strikeFlash = if (request.reducedMotion) 0f else strikeFlash(snapshot.fire)
        val skyChanged = snapshot.climate != previousClimate || request.opening != previousOpening ||
            request.titleDay != previousTitleDay
        val stormChanged = dryStorm != parts.light.dryStorm || strikeFlash != parts.light.flash
        if (!skyChanged && assetFrame >= 0 && !stormChanged && !filmLit) return
        filmLit = false
        val nextLight = coastalLight(snapshot.climate, request.opening, dryStorm, strikeFlash, request.titleDay)
        if (parts.light != nextLight) parts.show(nextLight)
        previousClimate = snapshot.climate
        previousOpening = request.opening
        previousTitleDay = request.titleDay
    }

    /** How the creature the opening film follows would be framed, while it follows one. */
    private fun filmFraming(world: WorldRenderSource, request: WorldCamera, snapshot: WorldRenderProjection) =
        if (request.openingShot != null && request.focus is WorldCamera.Focus.Creature) {
            framing.target(
                request,
                snapshot,
                world.terrain,
                controller.camera.value,
                narrow = controller.aspect.value < 0.8f,
                manualOrbit = controller.manualOrbit.value,
            )
        } else {
            null
        }

    /** Eases the camera toward whatever the interface is framing, or jumps there when motion is reduced. */
    private fun followFocus(world: WorldRenderSource, request: WorldCamera, snapshot: WorldRenderProjection) {
        val previous = controller.camera.value
        val target = framing.target(
            request,
            snapshot,
            world.terrain,
            previous,
            narrow =
            controller.aspect.value < 0.8f,
            manualOrbit = controller.manualOrbit.value,
        )
        if (target != null) {
            controller.camera.compareAndSet(
                previous,
                if (request.reducedMotion) {
                    target
                } else {
                    previous.toward(target, (Time.deltaT * 5.5f).coerceIn(0f, 1f))
                },
            )
        }
    }

    /** Water, inland pools, wind in the grass and pines, and rain, all moving with [time]. */
    private fun animateWeather(
        parts: IslandScene,
        light: CoastalLight,
        time: Float,
        reducedMotion: Boolean,
        snapshot: WorldRenderProjection,
        shower: Vec4f?,
    ) {
        parts.water.time = time
        parts.inland?.apply {
            this.time = time
            recharge = (snapshot.climate?.watershed?.recharge ?: 64) / 255f
            localShower = shower ?: Vec4f.ZERO
        }
        val bladeWind = if (reducedMotion) {
            0f
        } else if (light.storm || light.dryStorm) {
            0.077f
        } else if (light.rain) {
            0.057f
        } else {
            0.026f
        }
        val crownWind = if (reducedMotion) {
            0f
        } else if (light.rain || light.dryStorm) {
            0.045f
        } else {
            0.019f
        }
        parts.clay.wind(time, crownWind, bladeWind)
        parts.rain.apply {
            isVisible = light.rain && !reducedMotion
            if (isVisible) transform.setIdentity().translate(0f, -(time * if (light.storm) 5.6f else 3.6f) % 1.7f, 0f)
        }
    }

    /** The animals, their thoughts and the player's hand, then the woods, villages, forage and local details. */
    private fun showLife(
        world: WorldRenderSource,
        snapshot: WorldRenderProjection,
        request: WorldCamera,
        time: Float,
        eye: Point3,
        light: CoastalLight,
    ) {
        val wildlife = creatures
        wildlife?.show(snapshot, request.reducedMotion)
        lifeDetails?.show(
            request.placement,
            request.selected?.let {
                wildlife?.shownAt(it)
            },
            snapshot.life,
            time,
            request.reducedMotion,
        )
        thoughtSigns?.show(
            if (!request.signs) {
                emptyList()
            } else {
                placeSigns(
                    snapshot.creatures,
                    { id ->
                        wildlife?.shownAt(id)?.let { Point3(it.x, it.y, it.z) }
                    },
                    eye,
                    time,
                    request.reducedMotion,
                )
            },
        )
        pines?.show(snapshot.settlements.orEmpty(), snapshot.fire?.stands.orEmpty())
        settlements?.show(
            snapshot.settlements.orEmpty(),
            snapshot.tick,
            snapshot.climate?.dayPhase ?: 0.2f,
            world.terrain,
            request.reducedMotion,
            time,
        )
        forage?.show(snapshot, time, request.reducedMotion)
        localDetails?.show(snapshot, light, time, request.reducedMotion)
    }

    /** Logs the first frame with every asset loaded, then reports the view ready and times each frame. */
    private fun reportReady(world: WorldRenderSource, mode: String) {
        if (assetFrame < 0) assetFrame = Time.frameCount
        if (Time.frameCount == assetFrame + 1) {
            val size = context.window.framebufferSize
            val elapsed = controller.enteredAt.value?.elapsedNow()?.inWholeMilliseconds
            DevLog.info {
                "BranchWorldRenderer seed=${world.terrain.key.seed} firstAssetFrameMs=$elapsed backend=${context.backend.name} gpu=${context.backend.deviceName} nativeSurface=${size.x}x${size.y}"
            }
            DevLog.info {
                "BranchWorldRenderer activeBytes buffers=${BackendStats.totalBufferSize} textures=${BackendStats.totalTextureSize}"
            }
        }
        if (Time.frameCount > assetFrame) controller.status.value = ViewportStatus.Ready
        timing.frame(mode)
    }

    /** Builds the scene for a newly shown world and starts loading its models. */
    private fun open(world: WorldRenderSource): IslandScene {
        val parts = IslandScene(world.terrain, compact = output == null)
        val scene = parts.scene
        island = parts
        renderedWorld = world
        val opening = world.poses.value
        pines = PineForest(scene, world.terrain, parts.clay)
        forage = ForageMeshes(
            scene,
            world.terrain,
            opening.springs,
            opening.wildlife != null,
            opening.shaping != null,
            parts.clay,
        )
        localDetails = LocalDetails(scene, world.terrain)
        livingEcho = LivingEcho(scene, world.terrain)
        herdTrail = HerdTrail(scene, world.terrain, world.herdRoute)
        if (opening.shaping !=
            null
        ) {
            shapingDetails = ShapingDetails(scene, world.terrain, compact = output == null, clay = parts.clay)
        }
        if (opening.fire != null) fireDetails = FireDetails(scene, world.terrain, compact = output == null, parts.clay)
        if (opening.life != null) {
            lifeDetails = LifeDetails(scene, world.terrain, parts.clay)
            thoughtSigns = ThoughtSignMeshes(scene)
        }
        controller.status.value = ViewportStatus.Loading
        output?.attach(scene)
        context.addScene(scene)
        load = scene.coroutineScope.launch { loadModels(parts, world) }
        return parts
    }

    /** Outlines the region the interface is shaping (earlier chapters), replacing the previous outline. */
    private fun showRegion(scene: Scene, world: WorldRenderSource, request: WorldCamera, subtle: Boolean) {
        val region = (request.focus as? WorldCamera.Focus.Region)?.takeIf { it.index in 0..15 }
        if (region == previousRegion) return
        highlight?.let {
            scene.removeNode(it)
            it.releaseDelayed(2)
        }
        highlight = region?.let { scene.addRegionHighlight(world.terrain, it.index, rain = it.rain, subtle = subtle) }
        previousRegion = region
    }

    private fun dispose(delay: Boolean) {
        val previous = island?.scene ?: return
        island = null
        renderedWorld = null
        load?.cancel()
        load = null
        creatures = null
        forage = null
        previousClimate = null
        framing.release()
        previousRegion = null
        highlight = null
        shapingDetails = null
        fireDetails = null
        livingEcho = null
        herdTrail = null
        timingMode = null
        localDetails = null
        lifeDetails = null
        thoughtSigns = null
        pines = null
        settlements = null
        assetFrame = -1
        timing.reset()
        output?.detach()
        context.removeScene(previous)
        if (onIdle != null) {
            previous.onRelease {
                // Scene release schedules more GPU work, including texture disposal.
                idleAfterFrame = Time.frameCount + 3
            }
        }
        // Releasing the scene releases every node the details added to it.
        if (delay) previous.releaseDelayed(2) else previous.release()
    }

    @Suppress("TooGenericExceptionCaught") // A 3D start-up failure is shown to the player, never a crash.
    private suspend fun loadModels(target: IslandScene, world: WorldRenderSource) {
        val isCurrent = { island === target }
        try {
            val towns = if (world.poses.value.settlements != null) VillageModels.load(target.scene) else null
            if (!isCurrent() || !currentCoroutineContext().isActive) {
                throw CancellationException("The island scene was replaced while loading wildlife")
            }
            settlements = towns
            creatures = CreatureModels(target.scene, world.terrain, target.clay).also {
                it.show(world.poses.value, controller.presentation.value.reducedMotion)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (isCurrent()) controller.status.value = ViewportStatus.Failed(ViewportMessage.AssetsFailed)
            DevLog.warn("BranchWorldRenderer assetsFailed", error)
        }
    }
}
