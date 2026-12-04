package id.branchworld.renderer.camera

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import id.branchworld.game.platform.viewport.ViewportMessage
import id.branchworld.renderer.lighting.CoastalLight
import id.branchworld.simulation.projection.CameraInput
import id.branchworld.simulation.projection.OpeningShot
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldPick
import id.branchworld.simulation.projection.WorldRenderSource
import id.branchworld.simulation.terrain.TerrainMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal class PreviewController {
    private val world = MutableStateFlow<WorldRenderSource?>(null)
    val renderWorld: WorldRenderSource? get() = world.value
    val active: Boolean get() = world.value != null
    val camera = MutableStateFlow(PreviewCamera())
    val presentation = MutableStateFlow(WorldCamera())
    val aspect = MutableStateFlow(1f)
    val manualOrbit = MutableStateFlow(0L)
    private val _tracking = MutableStateFlow(false)
    val tracking: Boolean get() = _tracking.value

    fun resize(width: Int, height: Int) {
        if (width < 2 || height < 2) return
        val ratio = width.toFloat() / height
        val opening = presentation.value.opening
        val before = heroCamera(aspect.value, opening, renderWorld?.terrain)
        val after = heroCamera(ratio, opening, renderWorld?.terrain)
        aspect.value = ratio
        camera.update { pose ->
            pose.copy(
                distance = (pose.distance + after.distance - before.distance).coerceIn(NEAREST_VIEW, pose.farthest),
                targetX = (pose.targetX + after.targetX - before.targetX).coerceIn(-pose.bound, pose.bound),
                targetZ = (pose.targetZ + after.targetZ - before.targetZ).coerceIn(-pose.bound, pose.bound),
            )
        }
    }

    fun present(request: WorldCamera) {
        val previous = presentation.value
        if (previous == request) return
        presentation.value = request
        if (previous.opening != request.opening) {
            val target = heroCamera(aspect.value, request.opening, renderWorld?.terrain)
            if (previous.opening) {
                // Carry the player's orbit and zoom through entering the chapter.
                val before = heroCamera(aspect.value, true, renderWorld?.terrain)
                camera.update {
                    it.copy(
                        targetX = it.targetX + target.targetX - before.targetX,
                        targetZ = it.targetZ + target.targetZ - before.targetZ,
                    )
                }
            } else {
                camera.value = target
            }
        }
        if (previous.focus != request.focus || previous.focusRequest != request.focusRequest) {
            focusAnimation?.cancel()
            _tracking.value = request.focus != null
        }
    }

    val status = MutableStateFlow<ViewportStatus>(ViewportStatus.Starting)
    val enteredAt = MutableStateFlow<TimeMark?>(null)
    val foreground = MutableStateFlow(true)

    /** A world is shown, in front of the player, and its island is fully drawn: a photo would show what they see. */
    val readyForPhoto: Boolean get() = active && foreground.value && status.value == ViewportStatus.Ready

    fun showWorld(projection: WorldRenderSource?) {
        if (projection != null && projection !== world.value) {
            camera.value = heroCamera(aspect.value, presentation.value.opening, projection.terrain)
            enteredAt.value = TimeSource.Monotonic.markNow()
            status.update { current ->
                // Assets can be retried on a new world. A failed graphics backend needs the app to restart.
                if (current is ViewportStatus.Failed && current.message != ViewportMessage.AssetsFailed) {
                    current
                } else {
                    ViewportStatus.Loading
                }
            }
        }
        world.value = projection
    }

    private var focusAnimation: Job? = null

    /** The opening film holds the camera while it runs; the player's hand takes it back afterwards. */
    val filming: Boolean get() = presentation.value.openingShot != null

    private var openingTake: OpeningShot? = null
    private var openingElapsed = 0f
    private var openingFrom = PreviewCamera()
    private var openingFromLight = TITLE_DAY

    /** The light the opening film asks for this frame, or null when the world's own sky should show. */
    var openingLight: CoastalLight? = null
        private set

    /**
     * Moves the camera [deltaSeconds] further through the opening film's current shot, easing out of wherever it was
     * when the shot began. [framed] is how the creature the film follows would be framed. Returns false when no film
     * is running, so the caller frames the interface's focus as usual. Reduce Motion holds each shot's last frame.
     */
    fun advanceOpening(deltaSeconds: Float, terrain: TerrainMap?, framed: PreviewCamera?): Boolean {
        val request = presentation.value
        val shot = request.openingShot
        if (shot == null) {
            openingTake = null
            openingLight = null
            return false
        }
        if (shot != openingTake) {
            openingTake = shot
            openingElapsed = 0f
            openingFrom = camera.value
            openingFromLight = openingLight ?: TITLE_DAY
        } else {
            openingElapsed += deltaSeconds.coerceIn(0f, MAX_FILM_STEP)
        }
        val still = request.reducedMotion
        val progress = if (still || shot.seconds <= 0f) 1f else openingElapsed / shot.seconds
        val blendSeconds = openingBlendSeconds(shot)
        val blend = if (still || blendSeconds <= 0f) 1f else smoothstep(openingElapsed / blendSeconds)
        val path = openingPose(shot.shot, progress, aspect.value, terrain, framed)
        camera.value = openingBlend(openingFrom, path, blend)
        openingLight = openingFromLight.blend(shotLight(shot.shot, progress), if (still) 1f else blend)
        return true
    }

    /** Turns the camera by [dx], [dy] fractions of the view; the player's own hand, so it is reported as travel. */
    fun orbit(dx: Float, dy: Float, input: CameraInput = CameraInput.Pointer) {
        if (filming) return
        focusAnimation?.cancel()
        manualOrbit.update { it + 1 }
        camera.update { it.orbit(dx, dy) }
        renderWorld?.pointer?.travelled(input, orbit = abs(dx * ORBIT_YAW) + abs(dy * ORBIT_PITCH))
    }

    fun pan(dx: Float, dy: Float, input: CameraInput = CameraInput.Pointer) {
        if (filming) return
        focusAnimation?.cancel()
        _tracking.value = false
        camera.update { it.pan(dx, dy) }
        renderWorld?.pointer?.travelled(input, pan = hypot(dx, dy))
    }

    fun zoom(factor: Float, input: CameraInput = CameraInput.Pointer) {
        if (filming) return
        focusAnimation?.cancel()
        _tracking.value = false
        camera.update { it.zoom(factor) }
        if (factor.isFinite() && factor > 0f) renderWorld?.pointer?.travelled(input, zoom = ln(factor))
    }

    /** What lies under a pixel of a [width]×[height] view of the island. */
    fun pick(x: Float, y: Float, width: Float, height: Float, radius: Float): WorldPick? {
        val world = renderWorld ?: return null
        if (width < 2f || height < 2f) return null
        return pickWorld(camera.value, width, height, x, y, world.terrain, world.poses.value.creatures, radius)
    }

    /** A tap or click that did not turn into a drag. The interface decides what it means. */
    fun tap(x: Float, y: Float, width: Float, height: Float, radius: Float) {
        if (filming) return
        val world = renderWorld ?: return
        pick(x, y, width, height, radius)?.let(world.pointer::tap)
    }

    /** The pointer resting over the island, or null when it leaves. */
    fun hover(x: Float?, y: Float?, width: Float, height: Float, radius: Float) {
        val world = renderWorld ?: return
        world.pointer.hover(if (x == null || y == null) null else pick(x, y, width, height, radius))
    }

    fun focus(scope: CoroutineScope): Job {
        focusAnimation?.cancel()
        val start = camera.value
        _tracking.value = false
        val target = heroCamera(aspect.value, presentation.value.opening, renderWorld?.terrain)
        return scope.launch {
            if (presentation.value.reducedMotion) {
                camera.value = target
                return@launch
            }
            animate(0f, 1f, animationSpec = tween(180, easing = FastOutSlowInEasing)) { progress, _ ->
                camera.value = start.toward(target, progress)
            }
            camera.value = target
        }.also { focusAnimation = it }
    }
}

/** The longest step the film's clock takes in one frame, so a stalled frame never jumps a shot ahead. */
private const val MAX_FILM_STEP = 0.1f
