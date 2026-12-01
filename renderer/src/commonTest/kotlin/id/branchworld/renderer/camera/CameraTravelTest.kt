package id.branchworld.renderer.camera

import androidx.compose.runtime.MonotonicFrameClock
import id.branchworld.renderer.input.Finger
import id.branchworld.renderer.input.TouchGestureTracker
import id.branchworld.simulation.projection.CameraInput
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.projection.WorldRenderSource
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.math.ln
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The player's own camera moves reach the interface as travel, on every input path; the interface's own moves do not. */
class CameraTravelTest {
    private val world = WorldRenderSource(
        IslandGenerator.generate(TerrainKey(271828L, 2)),
        MutableStateFlow(WorldRenderProjection(tick = 0, creatures = emptyList())),
    )
    private val controller = PreviewController().apply { showWorld(world) }

    @Test
    fun turningSlidingAndZoomingByHandAreCountedAsMagnitudes() {
        controller.orbit(0.1f, -0.05f)
        controller.orbit(-0.1f, 0f)
        controller.pan(0.03f, 0.04f, CameraInput.Keys)
        controller.zoom(0.5f)
        val travel = world.pointer.travel.value
        assertEquals(0.1f * ORBIT_YAW + 0.05f * ORBIT_PITCH + 0.1f * ORBIT_YAW, travel.orbit, 1e-5f)
        assertEquals(0.05f, travel.pan, 1e-5f)
        assertEquals(-ln(0.5f), travel.zoom, 1e-5f)
        assertEquals(CameraInput.Pointer, travel.input)
    }

    @Test
    fun aFingerIsReportedAsTouch() {
        val touch = TouchGestureTracker(controller)
        touch.press(listOf(Finger(100f, 100f)), 0)
        touch.move(listOf(Finger(200f, 100f)), 400, 400, slop = 8f)
        assertEquals(CameraInput.Touch, world.pointer.travel.value.input)
        assertTrue(world.pointer.travel.value.orbit > 0f)
    }

    @Test
    fun movesTheInterfaceMakesAreNotThePlayers() = runTest {
        val frames = object : MonotonicFrameClock {
            private var time = 0L

            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                time += 16_666_667L
                return onFrame(time)
            }
        }
        controller.resize(800, 600)
        withContext(frames) { controller.focus(this).join() }
        assertEquals(
            0f,
            world.pointer.travel.value.orbit + world.pointer.travel.value.pan + world.pointer.travel.value.zoom,
        )
        // A zoom that cannot mean anything is ignored rather than poisoning the total.
        controller.zoom(Float.NaN)
        assertEquals(0f, world.pointer.travel.value.zoom)
    }
}
