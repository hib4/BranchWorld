package id.branchworld.renderer

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.branchworld.game.platform.AppServices
import id.branchworld.game.platform.storage.WorldSaveStore
import id.branchworld.game.platform.viewport.worldViewport
import id.branchworld.game.ui.app.App
import id.branchworld.renderer.camera.PreviewController
import id.branchworld.renderer.camera.screenPoint
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.renderer.input.pointerCameraInput
import id.branchworld.renderer.scene.cellPosition
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.ForageKind
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldRenderSource
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The first essential experience through ordinary mouse input: make an empty world, click rabbits and wolves onto the
 * island and let them be. Clicks go through the real Desktop input adapter and picking; no GPU is needed.
 */
@OptIn(ExperimentalTestApi::class)
class DesktopLivingSandboxUiTest {
    private class MemoryStore : WorldSaveStore {
        val files = mutableMapOf<String, ByteArray>()
        override suspend fun read(maxBytes: Int): ByteArray? = null
        override suspend fun write(bytes: ByteArray, replace: Boolean) = false
        override suspend fun readFile(name: String, maxBytes: Int) = files[name]
        override suspend fun writeFile(name: String, bytes: ByteArray): Boolean {
            files[name] = bytes
            return true
        }
    }

    @Test
    fun aPlayerSetsDownRabbitsAndWolvesAndTheyLiveOnTheirOwn() = runDesktopComposeUiTest(width = 1280, height = 800) {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
        }
        val controller = PreviewController()
        var world: WorldRenderSource? = null
        var camera = WorldCamera()
        var width = 1f
        var height = 1f
        val store = MemoryStore()
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                App(
                    AppServices(
                        viewport = worldViewport(present = {
                            camera = it
                            controller.present(it)
                        }) { modifier, projection ->
                            SideEffect {
                                controller.showWorld(projection)
                                world = projection
                            }
                            Box(
                                modifier.onSizeChanged {
                                    width = it.width.toFloat()
                                    height = it.height.toFloat()
                                    controller.resize(it.width, it.height)
                                }.testTag("viewport").pointerCameraInput(controller),
                            )
                        },
                        saveStore = store,
                    ),
                )
            }
        }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("New world").fetchSemanticsNodes().isNotEmpty() }
        // The stories are kept out of a player's way.
        assertTrue(onAllNodesWithText("Stories").fetchSemanticsNodes().isEmpty())
        // The title shows a living island too; the new world is the next one shown.
        waitUntil(timeoutMillis = 10_000) { world != null }
        val title = world
        tap("New world")
        tap("Empty land")
        tap("Create world")
        waitUntil(timeoutMillis = 20_000) { world !== title && world?.poses?.value?.life != null }
        val source = checkNotNull(world)
        assertTrue(source.poses.value.creatures.isEmpty())
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Rabbit").fetchSemanticsNodes().isNotEmpty() }

        /** A real click on the viewport where [x], [z] is drawn. */
        fun clickCell(x: Int, z: Int) {
            val terrain = source.terrain
            val center = cellPosition(x, z, terrain.cellAt(x, z)!!.elevationTwice)
            val (px, py) = controller.camera.value.screenPoint(
                Point3(center.x, terrain.heightAt(center.x, center.z), center.z),
                width,
                height,
            )!!
            onNodeWithTag("viewport").performMouseInput {
                moveTo(Offset(px, py))
                press(MouseButton.Primary)
                release(MouseButton.Primary)
            }
            waitForIdle()
        }

        // Open meadow near the middle of the view, whatever the island: rabbits close together, wolves a little way off.
        val island = IslandEcology(source.terrain)
        val pose = controller.camera.value

        // A little left of and below the middle of the view, clear of the panels at the edges.
        fun screen(cell: GridCell): Pair<Float, Float>? {
            val center = cellPosition(cell.x, cell.z, source.terrain.cellAt(cell.x, cell.z)!!.elevationTwice)
            return pose.screenPoint(
                Point3(center.x, source.terrain.heightAt(center.x, center.z), center.z),
                width,
                height,
            )
        }
        val aim = width * 0.40f to height * 0.60f
        val open = island.roamCells(Species.Rabbit).filter { source.terrain.cellAt(it.x, it.z)!!.walkable }
            .mapNotNull { cell -> screen(cell)?.let { cell to hypot(it.first - aim.first, it.second - aim.second) } }
            .filter { it.second < width * 0.2f }.sortedBy { it.second }.map { it.first }
        fun spaced(cells: List<GridCell>, count: Int, gap: Int) = cells.fold(emptyList<GridCell>()) { chosen, cell ->
            if (chosen.size < count &&
                chosen.all { abs(it.x - cell.x) + abs(it.z - cell.z) >= gap }
            ) {
                chosen + cell
            } else {
                chosen
            }
        }
        val warren = spaced(open, 4, 2)
        val den = spaced(open.filter { cell -> warren.minOf { abs(it.x - cell.x) + abs(it.z - cell.z) } in 5..9 }, 2, 2)
        assertEquals(4, warren.size)
        assertEquals(2, den.size)

        // Hovering shows where the rabbit would go.
        val first = source.terrain.cellAt(warren[0].x, warren[0].z)!!
        assertTrue(first.walkable)
        run {
            val center = cellPosition(warren[0].x, warren[0].z, first.elevationTwice)
            val (px, py) = controller.camera.value.screenPoint(
                Point3(center.x, source.terrain.heightAt(center.x, center.z), center.z),
                width,
                height,
            )!!
            onNodeWithTag("viewport").performMouseInput { moveTo(Offset(px, py)) }
            waitForIdle()
            assertEquals(warren[0].x, source.pointer.hover.value?.ground?.x, "hover pick")
            waitUntil(timeoutMillis = 3_000) { camera.placement != null }
            assertEquals(true, camera.placement?.valid)
        }
        tap("Pause")
        for (cell in warren) clickCell(cell.x, cell.z)
        waitUntil(timeoutMillis = 5_000) { source.poses.value.creatures.count { it.species == Species.Rabbit } == 4 }
        // A drag turns the camera and sets nothing down.
        onNodeWithTag("viewport").performMouseInput {
            moveTo(center)
            press(MouseButton.Primary)
            moveBy(Offset(120f, 30f))
            release(MouseButton.Primary)
        }
        waitForIdle()
        assertEquals(4, source.poses.value.creatures.size)

        tap("Wolf")
        for (cell in den) clickCell(cell.x, cell.z)
        waitUntil(timeoutMillis = 5_000) { source.poses.value.creatures.count { it.species == Species.Wolf } == 2 }
        assertTrue(onAllNodesWithText("You set down", substring = true).fetchSemanticsNodes().isEmpty())

        // Then nothing more from the player: let them be, fast.
        tap("Play")
        tap("8×")
        var chased = false
        var fled = false
        waitUntil(timeoutMillis = 60_000) {
            val creatures = source.poses.value.creatures
            if (creatures.any { it.action == CreatureAction.Chasing }) chased = true
            if (creatures.any { it.action == CreatureAction.Fleeing }) fled = true
            chased && fled
        }

        // Look at a wolf while time runs: its card says what it is doing.
        tap("Look")
        waitForIdle()
        tap("Pause")
        val wolf = source.poses.value.creatures.firstOrNull { it.species == Species.Wolf }
        if (wolf != null) {
            clickCell(wolf.ground.x, wolf.ground.z)
            waitUntil(timeoutMillis = 5_000) { camera.selected == wolf.id }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Follow").fetchSemanticsNodes().isNotEmpty() ||
                    onAllNodesWithText("Following").fetchSemanticsNodes().isNotEmpty()
            }
        }
        // Grass is sown as grass, not as a tree (the Grass tool once drew a sapling). Time stays paused.
        tap("Grass")
        val taken = (source.poses.value.forage.map { it.ground } + source.poses.value.creatures.map { it.ground })
        val meadow = open.first { cell -> taken.none { it.x == cell.x && it.z == cell.z } }
        clickCell(meadow.x, meadow.z)
        waitUntil(timeoutMillis = 5_000) { source.poses.value.forage.any { it.planted } }
        val sown = source.poses.value.forage.single { it.planted }
        assertEquals(ForageKind.Meadow to (meadow.x to meadow.z), sown.kind to (sown.ground.x to sown.ground.z))

        // The world was saved to its own slot.
        tap("Menu")
        waitUntil(timeoutMillis = 5_000) { store.files.keys.any { it.startsWith("world-") } }
    }
}
