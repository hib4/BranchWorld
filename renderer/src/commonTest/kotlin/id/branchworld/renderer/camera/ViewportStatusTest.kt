package id.branchworld.renderer.camera

import id.branchworld.game.platform.viewport.ViewportMessage
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.projection.WorldRenderSource
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

class ViewportStatusTest {
    private val world = WorldRenderSource(
        IslandGenerator.generate(TerrainKey(271828L, 2)),
        MutableStateFlow(WorldRenderProjection(tick = 0, creatures = emptyList())),
    )

    @Test
    fun aWorldArrivingLateKeepsTheUnsupportedRendererMessage() {
        val controller = PreviewController()
        val failure = ViewportStatus.Failed(ViewportMessage.BrowserUnsupported)
        controller.status.value = failure

        controller.showWorld(world)

        assertEquals(failure, controller.status.value)
    }

    @Test
    fun anotherWorldCanLoadAfterAnAssetFailure() {
        val controller = PreviewController()
        controller.status.value = ViewportStatus.Failed(ViewportMessage.AssetsFailed)

        controller.showWorld(world)

        assertEquals(ViewportStatus.Loading, controller.status.value)
    }
}
