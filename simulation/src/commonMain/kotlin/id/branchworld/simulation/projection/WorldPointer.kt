package id.branchworld.simulation.projection

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/** What lies under the player's finger or pointer in the 3D world. Presentation only until the interface turns it into a command. */
data class WorldPick(
    /** The ground cell hit, or null when the ray left the island. */
    val ground: GroundPoint?,
    /** The hit was on open water. */
    val water: Boolean = false,
    /** The creature drawn nearest the pointer, if one was close enough to mean it. */
    val creatureId: Long? = null,
)

/** The player's hand in a living world. */
enum class PlaceTool { Inspect, Rabbit, Wolf, Deer, Fox, Tree, Meadow, Eraser }

/** The ghost the renderer draws where a tool would act, and whether it can. */
data class PlacementPreview(val ground: GroundPoint, val tool: PlaceTool, val valid: Boolean)

/** Which hand moved the camera last: a mouse or trackpad, a finger on a touchscreen, or the keyboard. */
enum class CameraInput { Pointer, Touch, Keys }

/**
 * How far the player has turned, slid and zoomed the camera by hand since this world was shown, summed as magnitudes:
 * [orbit] in radians, [pan] in fractions of the view's short side, [zoom] in natural-log units of the zoom factor.
 * Presentation only: the interface reads it to notice that the player has learned to look around.
 */
data class CameraTravel(
    val orbit: Float = 0f,
    val pan: Float = 0f,
    val zoom: Float = 0f,
    val input: CameraInput? = null,
)

/**
 * Taps and hovers on the 3D world, from the renderer's input adapters to the interface. The renderer only reports
 * where the pointer is; the interface decides what that means.
 */
class WorldPointer {
    private val hovering = MutableStateFlow<WorldPick?>(null)
    private val tapped = MutableSharedFlow<WorldPick>(extraBufferCapacity = 16)
    private val travelling = MutableStateFlow(CameraTravel())
    val hover: StateFlow<WorldPick?> = hovering.asStateFlow()
    val taps: SharedFlow<WorldPick> = tapped.asSharedFlow()

    /** Camera moves made by the player's own hand; moves the interface asks for (focus, follow) are not counted. */
    val travel: StateFlow<CameraTravel> = travelling.asStateFlow()

    fun hover(pick: WorldPick?) {
        hovering.value = pick
    }

    fun tap(pick: WorldPick): Boolean = tapped.tryEmit(pick)

    /** The player moved the camera by hand: [orbit], [pan] and [zoom] are this move's magnitudes (see [CameraTravel]). */
    fun travelled(input: CameraInput, orbit: Float = 0f, pan: Float = 0f, zoom: Float = 0f) {
        if (!(orbit.isFinite() && pan.isFinite() && zoom.isFinite())) return
        val before = travelling.value
        travelling.value =
            CameraTravel(before.orbit + abs(orbit), before.pan + abs(pan), before.zoom + abs(zoom), input)
    }
}
