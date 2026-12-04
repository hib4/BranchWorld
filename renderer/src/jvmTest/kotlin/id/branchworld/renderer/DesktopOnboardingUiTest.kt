package id.branchworld.renderer

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.CameraInput
import id.branchworld.simulation.projection.WorldRenderSource
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The first-world tour through ordinary mouse input on the real App. The player can do the activities or use Next.
 * The tour never sets anything down, and its progress survives closing the app.
 */
@OptIn(ExperimentalTestApi::class)
class DesktopOnboardingUiTest {
    private class MemoryStore : WorldSaveStore {
        val files = mutableMapOf<String, ByteArray>()
        override suspend fun read(maxBytes: Int): ByteArray? = null
        override suspend fun write(bytes: ByteArray, replace: Boolean) = false
        override suspend fun readFile(name: String, maxBytes: Int) = files[name]
        override suspend fun writeFile(name: String, bytes: ByteArray): Boolean {
            files[name] = bytes
            return true
        }

        val profile: String get() = files["profile.json"]?.decodeToString().orEmpty()
    }

    /** The app on screen, with its real camera input and picking but no GPU. */
    private class Harness {
        val controller = PreviewController()
        var world: WorldRenderSource? = null
        var width = 1f
        var height = 1f
    }

    private fun ComposeUiTest.launch(store: MemoryStore): Harness {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
        }
        val app = Harness()
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                App(
                    AppServices(
                        viewport = worldViewport(present = {
                            app.controller.present(it)
                        }) { modifier, projection ->
                            SideEffect {
                                app.controller.showWorld(projection)
                                app.world = projection
                            }
                            Box(
                                modifier.onSizeChanged {
                                    app.width = it.width.toFloat()
                                    app.height = it.height.toFloat()
                                    app.controller.resize(it.width, it.height)
                                }.testTag("viewport").pointerCameraInput(app.controller),
                            )
                        },
                        saveStore = store,
                    ),
                )
            }
        }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("New world").fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 10_000) { app.world != null }
        return app
    }

    private fun ComposeUiTest.createEmptyWorld(app: Harness): WorldRenderSource {
        val title = app.world
        tap("New world")
        tap("Empty land")
        tap("Create world")
        waitUntil(timeoutMillis = 20_000) { app.world !== title && app.world?.poses?.value?.life != null }
        return checkNotNull(app.world)
    }

    private fun ComposeUiTest.shows(text: String) =
        onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.awaitText(text: String, millis: Long = 10_000) {
        try {
            waitUntil(timeoutMillis = millis) { shows(text) }
        } catch (error: Throwable) {
            val seen = onAllNodesWithText("", substring = true).fetchSemanticsNodes()
                .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString() }
            throw AssertionError("Waited for \"$text\"; on screen: $seen", error)
        }
    }

    /** Open meadow cells drawn near the middle of the view, clear of the notes and the dock. */
    private fun openCells(app: Harness, source: WorldRenderSource, count: Int): List<GridCell> {
        val pose = app.controller.camera.value
        fun screen(cell: GridCell): Pair<Float, Float>? {
            val center = cellPosition(cell.x, cell.z, source.terrain.cellAt(cell.x, cell.z)!!.elevationTwice)
            return pose.screenPoint(
                Point3(center.x, source.terrain.heightAt(center.x, center.z), center.z),
                app.width,
                app.height,
            )
        }
        val aim = app.width * 0.58f to app.height * 0.45f
        val open = IslandEcology(source.terrain).roamCells(Species.Rabbit).filter {
            source.terrain.cellAt(it.x, it.z)!!.walkable
        }
            .mapNotNull { cell -> screen(cell)?.let { cell to it } }
            // Only cells the real picking lands on from here: a hill in front would take the click instead.
            .filter { (cell, at) ->
                app.controller.pick(at.first, at.second, app.width, app.height, 0f)?.ground?.let {
                    it.x ==
                        cell.x &&
                        it.z == cell.z
                } ==
                    true
            }
            .map { (cell, at) -> cell to hypot(at.first - aim.first, at.second - aim.second) }
            .filter { it.second < app.width * 0.2f }.sortedBy { it.second }.map { it.first }
        return open.fold(emptyList<GridCell>()) { chosen, cell ->
            if (chosen.size < count &&
                chosen.all { abs(it.x - cell.x) + abs(it.z - cell.z) >= 3 }
            ) {
                chosen + cell
            } else {
                chosen
            }
        }
    }

    /** A real click on the viewport where cell [x], [z] is drawn. */
    private fun ComposeUiTest.clickCell(app: Harness, source: WorldRenderSource, x: Int, z: Int) {
        val terrain = source.terrain
        val center = cellPosition(x, z, terrain.cellAt(x, z)!!.elevationTwice)
        val (px, py) = app.controller.camera.value.screenPoint(
            Point3(center.x, terrain.heightAt(center.x, center.z), center.z),
            app.width,
            app.height,
        )!!
        onNodeWithTag("viewport").performMouseInput {
            moveTo(Offset(px, py))
            press(MouseButton.Primary)
            release(MouseButton.Primary)
        }
        waitForIdle()
    }

    /** Turns, zooms and slides the camera with the mouse, as a player would. */
    private fun ComposeUiTest.lookAround() {
        onNodeWithTag("viewport").performMouseInput {
            moveTo(Offset(width * 0.7f, height * 0.3f))
            press(MouseButton.Primary)
            moveBy(Offset(60f, 0f))
            moveBy(Offset(60f, 0f))
            moveBy(Offset(60f, 10f))
            release(MouseButton.Primary)
        }
        waitForIdle()
        awaitText("Scroll to move closer")
        onNodeWithTag("viewport").performMouseInput {
            moveTo(Offset(width * 0.7f, height * 0.3f))
            scroll(-3f)
            scroll(3f)
        }
        waitForIdle()
        awaitText("Drag with the right button")
        onNodeWithTag("viewport").performMouseInput {
            moveTo(Offset(width * 0.7f, height * 0.3f))
            press(MouseButton.Secondary)
            moveBy(Offset(-60f, 0f))
            moveBy(Offset(-60f, 0f))
            release(MouseButton.Secondary)
        }
        waitForIdle()
    }

    @Test
    fun aNewPlayerLearnsByDoingAndTheTourEndsInTheirOwnWorld() = runDesktopComposeUiTest(width = 1280, height = 800) {
        val store = MemoryStore()
        val app = launch(store)
        assertTrue(shows("Create your first world"), "the title points a new player at New world")
        val source = createEmptyWorld(app)

        awaitText("A world of your own")
        tap("Show me around")
        awaitText("Look around")
        // Before any input the note speaks of the mouse on Desktop.
        assertTrue(shows("Drag across the island"))
        lookAround()

        awaitText("Set down rabbits")
        val cells = openCells(app, source, 4)
        assertEquals(4, cells.size)
        // Rabbit is already chosen in a new world, so the note asks for ground straight away.
        awaitText("Tap green ground")
        clickCell(app, source, cells[0].x, cells[0].z)
        awaitText("Set down another")
        clickCell(app, source, cells[1].x, cells[1].z)
        awaitText("Meet one")
        assertEquals(2, source.poses.value.creatures.count { it.species == Species.Rabbit && it.life?.setDown == true })

        awaitText("Choose Look")
        tap("Look")
        awaitText("Now tap one of your rabbits")
        tap("Pause")
        val rabbit = source.poses.value.creatures.first { it.species == Species.Rabbit }
        clickCell(app, source, rabbit.ground.x, rabbit.ground.z)
        awaitText("Its own mind")
        // Looking at an animal already follows it, so the note goes straight to the paused clock.
        awaitText("Time is paused")
        // Letting go of it brings the Follow piece back into the note.
        tap("Following")
        awaitText("Choose Follow")
        tap("Follow")
        awaitText("Time is paused")
        tap("Play")
        tap("8×")
        awaitText("Change its world", 60_000)

        tap("Tree")
        val tree = openCells(app, source, 6).last()
        tap("Pause")
        clickCell(app, source, tree.x, tree.z)
        awaitText("Bring a wolf")
        tap("Wolf")
        clickCell(app, source, cells[2].x, cells[2].z)
        awaitText("Press Play, then make time run faster")
        tap("Play")
        tap("8×")
        // The test clock runs fast, so the world may answer before "Watch what follows" can be read.
        awaitText("keeps its own record", 120_000)
        // The tour set down nothing itself: one placement per click that the rules accepted, and no more.
        assertEquals(3L, source.poses.value.life?.placed)

        // Compose never settles while the world runs at 8× without a GPU, so pause before using the panels.
        tap("Pause")
        onAllNodesWithContentDescription("What happened")[0].performClick()
        awaitText("Rewind")
        tap("Close")
        tap("Timeline")
        awaitText("Drag the timeline back")
        onNodeWithContentDescription("Timeline position").performMouseInput {
            moveTo(Offset(width * 0.04f, height / 2f))
            press(MouseButton.Primary)
            release(MouseButton.Primary)
        }
        awaitText("Another history", 20_000)
        tap("Close")
        awaitText("The world is yours")
        waitUntil(timeoutMillis = 5_000) { store.profile.contains(""""status":"Completed"""") }
        tap("Off you go")
        waitUntil(timeoutMillis = 5_000) { !shows("The world is yours") }
        // The view is the rewound moment, before anything was set down; the tour changed nothing on the way.
        assertEquals(0L, source.poses.value.life?.placed)
    }

    @Test
    fun nextWorksAtDesktopSize() = runDesktopComposeUiTest(width = 1280, height = 800) { readTourWithNext() }

    @Test
    fun nextWorksAtPhoneSize() = runDesktopComposeUiTest(width = 412, height = 915) { readTourWithNext() }

    @Test
    fun aPressOnNextCannotSkipAnAutomaticallyOpenedNote() = runDesktopComposeUiTest(width = 1280, height = 800) {
        val source = createEmptyWorld(launch(MemoryStore()))
        awaitText("A world of your own")
        tap("Show me around")
        awaitText("Look around")
        onNodeWithText("Next").performMouseInput {
            moveTo(center)
            press(MouseButton.Primary)
        }

        source.pointer.travelled(CameraInput.Pointer, orbit = 1f, zoom = 0.3f, pan = 0.2f)
        awaitText("Set down rabbits")
        onNodeWithTag("viewport").performMouseInput { release(MouseButton.Primary) }
        waitForIdle()
        assertTrue(shows("Set down rabbits"), "Releasing Next must leave the automatically opened note on screen")
    }

    private fun ComposeUiTest.readTourWithNext() {
        val store = MemoryStore()
        val source = createEmptyWorld(launch(store))
        awaitText("A world of your own")
        assertTrue(!shows("Next"))
        tap("Show me around")
        awaitText("Look around")
        tap("Pause")
        val tick = source.poses.value.tick
        for (step in 1..10) {
            awaitText("$step of 10")
            assertTrue(shows("Skip tour"))
            if (step == 9) {
                tap("Timeline")
                awaitText("Drag the timeline back")
            }
            if (step == 10) awaitText("Another history")
            tap("Next")
        }
        awaitText("The world is yours")
        assertTrue(!shows("Next"))
        waitUntil(timeoutMillis = 5_000) { store.profile.contains(""""status":"Completed"""") }
        assertEquals(0L, source.poses.value.life?.placed)
        assertEquals(tick, source.poses.value.tick)
    }

    @Test
    fun skippingIsRememberedAfterTheAppIsClosed() {
        val store = MemoryStore()
        runDesktopComposeUiTest(width = 1280, height = 800) {
            val app = launch(store)
            createEmptyWorld(app)
            awaitText("A world of your own")
            tap("Show me around")
            awaitText("Look around")
            tap("Next")
            awaitText("Set down rabbits")
            tap("Skip tour")
            waitUntil(timeoutMillis = 5_000) { !shows("Set down rabbits") }
            waitUntil(timeoutMillis = 5_000) { store.profile.contains(""""status":"Skipped"""") }
        }
        runDesktopComposeUiTest(width = 1280, height = 800) {
            launch(store)
            assertTrue(!shows("Start here"))
            tap("Continue")
            waitForIdle()
            mainClock.advanceTimeBy(1_000)
            assertTrue(!shows("A world of your own") && !shows("Set down rabbits"))
        }
    }

    @Test
    fun aTourLeftPartWayResumesAtTheSameStepInTheSameWorld() {
        val store = MemoryStore()
        var placed = 0
        runDesktopComposeUiTest(width = 1280, height = 800) {
            val app = launch(store)
            val source = createEmptyWorld(app)
            awaitText("A world of your own")
            tap("Show me around")
            lookAround()
            awaitText("Set down rabbits")
            tap("Pause")
            val cells = openCells(app, source, 2)
            for (cell in cells) clickCell(app, source, cell.x, cell.z)
            awaitText("Meet one")
            placed = source.poses.value.creatures.size
            // Leaving for the title keeps the world and the tour's place in it.
            tap("Menu")
            tap("Return to home")
            waitUntil(timeoutMillis = 5_000) { store.profile.contains(""""step":"meet"""") }
        }
        runDesktopComposeUiTest(width = 1280, height = 800) {
            val app = launch(store)
            tap("Continue")
            awaitText("Meet one")
            // Nothing was asked twice and nothing was added on the way back.
            assertEquals(placed, checkNotNull(app.world).poses.value.creatures.size)
            assertTrue(!shows("Set down rabbits"))
        }
    }

    @Test
    fun theTourCanBeShownAgainFromSettingsInsideAWorld() = runDesktopComposeUiTest(width = 1280, height = 800) {
        val store = MemoryStore()
        val app = launch(store)
        createEmptyWorld(app)
        awaitText("A world of your own")
        tap("I’ll explore on my own")
        waitUntil(timeoutMillis = 5_000) { !shows("A world of your own") }
        tap("Menu")
        tap("Settings")
        tap("Show the tour again")
        awaitText("A world of your own")
        tap("Show me around")
        awaitText("Look around")
    }
}
