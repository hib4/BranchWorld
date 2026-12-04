package id.branchworld.renderer

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.fabmax.kool.KoolConfigJvm
import de.fabmax.kool.createContext
import de.fabmax.kool.platform.swing.SwingWindowSubsystem
import id.branchworld.game.platform.AppServices
import id.branchworld.game.platform.DevLog
import id.branchworld.game.platform.photo.PhotoMeta
import id.branchworld.game.platform.photo.PhotoResult
import id.branchworld.game.platform.storage.WorldSaveStore
import id.branchworld.game.platform.viewport.worldViewport
import id.branchworld.game.ui.app.App
import id.branchworld.renderer.camera.PreviewController
import id.branchworld.renderer.camera.screenPoint
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.renderer.hud.settled
import id.branchworld.renderer.scene.DioramaSession
import id.branchworld.renderer.scene.cellPosition
import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.IslandEcology
import id.branchworld.simulation.ecology.Species
import kotlinx.coroutines.runBlocking
import java.awt.Canvas
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test

/**
 * Captures the real game at Desktop size: the Kool renderer draws the island offscreen and the actual App composes
 * its menus and HUD over those frames. Runs only when build/verification/<phase>/capture.txt names a fixture folder,
 * because it opens a tiny window and needs a GPU.
 */
@OptIn(ExperimentalTestApi::class)
class DesktopAtlasCapture {
    private class FolderStore(private val folder: File) : WorldSaveStore {
        override suspend fun read(maxBytes: Int): ByteArray? =
            File(folder, "island-v3.json").takeIf { it.exists() }?.readBytes()
        override suspend fun write(bytes: ByteArray, replace: Boolean) = false
        override suspend fun readFile(name: String, maxBytes: Int): ByteArray? =
            File(folder, "worlds/$name").takeIf { it.exists() }?.readBytes()
        override suspend fun writeFile(name: String, bytes: ByteArray): Boolean {
            File(folder, "worlds").mkdirs()
            File(folder, "worlds/$name").writeBytes(bytes)
            return true
        }
    }

    @Test
    fun captureTheJourney() {
        val root = File(System.getProperty("user.dir")).parentFile
        // The newest phase's request wins; captures land beside the request that asked for them.
        val phases =
            listOf(
                "brand",
                "opening",
                "studio-art",
                "onboarding",
                "bigger-island",
                "living-sandbox-10",
                "living-worlds-09",
                "atlas-08",
            )
        val request =
            phases.map { File(root, "build/verification/$it/capture.txt") }.firstOrNull { it.exists() } ?: return
        // A capture is a development run: frame timings and draw counts go to the test's output.
        DevLog.forced = true
        val (fixture, outName, size) = request.readText().trim().split(" ")
        val (width, height) = size.split("x").map { it.toInt() }
        val run = CaptureRun(File(request.parentFile, outName).also { it.mkdirs() }, FolderStore(File(fixture)))
        val steps = File(fixture, "steps.txt").readLines().filter { it.isNotBlank() }
        val canvas = Canvas()
        lateinit var frame: JFrame
        SwingUtilities.invokeAndWait {
            frame = JFrame("BranchWorld capture")
            frame.add(canvas)
            frame.setSize(64, 64)
            frame.isVisible = true
        }
        run.startRenderer(canvas)
        try {
            runDesktopComposeUiTest(width = width, height = height) {
                val owner = object : LifecycleOwner {
                    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                        currentState = Lifecycle.State.RESUMED
                    }
                }
                setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { run.Content() } }
                for (step in steps) {
                    val (verb, argument) = step.split(" ", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
                    with(run) { step(verb, argument) }
                }
            }
        } finally {
            SwingUtilities.invokeAndWait { frame.dispose() }
        }
    }

    /** The real game drawn by the Kool renderer offscreen, driven step by step as a player would. */
    private class CaptureRun(val evidence: File, val store: WorldSaveStore) {
        val controller = PreviewController()
        val output = DesktopFrameOutput(controller)
        var openSpots: List<GridCell>? = null
        var viewportWidth = 1f
        var viewportHeight = 1f

        fun startRenderer(canvas: Canvas) {
            val window = SwingWindowSubsystem(providedCanvas = canvas, makeFocusable = false)
            thread(name = "branchworld-capture-renderer", isDaemon = true) {
                val context = runBlocking {
                    createContext(
                        KoolConfigJvm(
                            windowSubsystem = window,
                            useOpenGlFallback = false,
                            asyncSceneUpdate = false,
                            numSamples = 1,
                            maxFrameRate = 60,
                        ),
                    )
                }
                DioramaSession(context, controller, output)
                context.run()
            }
        }

        @Composable
        fun Content(modifier: Modifier = Modifier) {
            val viewport = worldViewport(
                present = controller::present,
                capturePng = { output.capturePng() },
                settled = { controller.settled() },
            ) {
                    frame,
                    projection,
                ->
                SideEffect { controller.showWorld(projection) }
                val image by output.frame.collectAsState()
                Box(
                    frame.onSizeChanged {
                        viewportWidth = it.width.toFloat()
                        viewportHeight = it.height.toFloat()
                        controller.resize(it.width, it.height)
                        output.resize(it)
                    },
                ) {
                    image?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds) }
                }
            }
            App(
                AppServices(viewport = viewport, saveStore = store, photos = { png, moment ->
                    savePhoto(png, moment)
                }),
                modifier,
            )
        }

        private fun savePhoto(png: ByteArray, moment: PhotoMeta): PhotoResult {
            val saved = File(evidence, "saved-photo-${moment.tick}.png").apply { writeBytes(png) }
            val picture = requireNotNull(ImageIO.read(saved))
            check(picture.width >= 300 && picture.height >= 300)
            println("Captured ${saved.name} ${picture.width}x${picture.height}")
            return PhotoResult.Saved("the verification folder")
        }

        /** Where a cell's ground is drawn, so a step can tap the world exactly as a player's click would land. */
        fun cellPixel(x: Int, z: Int): Pair<Float, Float> {
            val terrain = checkNotNull(controller.renderWorld).terrain
            val center = cellPosition(x, z, terrain.cellAt(x, z)?.elevationTwice ?: 0)
            val y = terrain.heightAt(center.x, center.z)
            return checkNotNull(
                controller.camera.value.screenPoint(Point3(center.x, y, center.z), viewportWidth, viewportHeight),
            )
        }

        fun ComposeUiTest.step(verb: String, argument: String) {
            if (!worldStep(verb, argument)) interfaceStep(verb, argument)
        }

        private fun ComposeUiTest.interfaceStep(verb: String, argument: String) {
            when (verb) {
                // Keep the UI thread pumping so coroutines that resume on it (island loading, frames) proceed.
                "wait" -> {
                    val end = System.nanoTime() + argument.toLong() * 1_000_000
                    while (System.nanoTime() < end) {
                        waitForIdle()
                        Thread.sleep(40)
                    }
                }

                // Live heap after collection, for comparing scenes.
                "heap" -> {
                    waitForIdle()
                    repeat(3) {
                        System.gc()
                        Thread.sleep(80)
                    }
                    val runtime = Runtime.getRuntime()
                    println(
                        "BranchWorldHeap $argument usedMB=${(runtime.totalMemory() - runtime.freeMemory()) / 1_048_576}",
                    )
                }

                "await" -> waitUntil(timeoutMillis = 60_000) {
                    onAllNodesWithText(argument, substring = true).fetchSemanticsNodes().isNotEmpty()
                }

                "click" -> onAllNodesWithText(argument)[0].apply { runCatching { performScrollTo() } }.performClick()

                "scroll" -> onAllNodesWithText(argument, substring = true).let { it[it.fetchSemanticsNodes().size - 1] }
                    .performScrollTo()

                // Only if it is there, such as another page of a list that may already be complete.
                "maybe" -> onAllNodesWithText(argument).takeIf { it.fetchSemanticsNodes().isNotEmpty() }?.get(0)
                    ?.apply { runCatching { performScrollTo() } }?.performClick()

                // The last match: the newest card on a shelf, such as a later chapter's Begin.
                "last" -> onAllNodesWithText(argument).let { it[it.fetchSemanticsNodes().size - 1] }
                    .apply { runCatching { performScrollTo() } }.performClick()

                "desc" -> onAllNodesWithContentDescription(argument)[0].performClick()

                // Drags the timeline to a fraction of the history, as the player's finger would.
                "scrub" -> onNodeWithContentDescription("Timeline position")
                    .performSemanticsAction(SemanticsActions.SetProgress) { it(argument.toFloat()) }

                "shot" -> shot(argument)

                // Plays on in step with the renderer's own clock, a frame at a time: an idle wait would run an
                // animation such as the opening film to its end at once.
                "play" -> {
                    mainClock.autoAdvance = false
                    val end = System.nanoTime() + argument.toLong() * 1_000_000
                    while (System.nanoTime() < end) {
                        val started = System.nanoTime()
                        mainClock.advanceTimeBy(FRAME_MILLIS)
                        val spent = (System.nanoTime() - started) / 1_000_000
                        if (spent < FRAME_MILLIS) Thread.sleep(FRAME_MILLIS - spent)
                    }
                }

                // Lets the clock run by itself again, for the steps after a film.
                "auto" -> mainClock.autoAdvance = true
            }
        }

        /** Steps that act on the 3D world itself, as a player's mouse would; false when [verb] is not one of them. */
        private fun ComposeUiTest.worldStep(verb: String, argument: String): Boolean {
            when (verb) {
                // A click on the 3D world at a cell, through the same picking a mouse click uses.
                "tapcell" -> pointAtCell(argument, hover = false)

                "hovercell" -> pointAtCell(argument, hover = true)

                // Camera moves a player makes with the mouse wheel and a drag.
                "zoom" -> controller.zoom(argument.toFloat())

                "orbit" -> argument.split(" ").map { it.toFloat() }.let { (dx, dy) -> controller.orbit(dx, dy) }

                "pan" -> argument.split(" ").map { it.toFloat() }.let { (dx, dy) -> controller.pan(dx, dy) }

                // A click on the [argument]th open meadow cell near the middle of the view that a click really lands
                // on (a hill in front would take it), as a player would pick a spot.
                "tapopen" -> {
                    waitForIdle()
                    val cell = (openSpots ?: findOpenSpots().also { openSpots = it })[argument.toInt()]
                    val (px, py) = cellPixel(cell.x, cell.z)
                    controller.tap(px, py, viewportWidth, viewportHeight, 16f)
                }

                // Forgets the open spots found earlier, after the camera has moved.
                "respots" -> {
                    openSpots = null
                    return true
                }

                // A click on the first creature of a species, where it is drawn.
                "tapanimal" -> {
                    waitForIdle()
                    val creatures = checkNotNull(controller.renderWorld).poses.value.creatures
                    val animal = creatures.first { it.species.name == argument }
                    val (px, py) = cellPixel(animal.ground.x, animal.ground.z)
                    controller.tap(px, py - 4f, viewportWidth, viewportHeight, 24f)
                }

                else -> return false
            }
            waitForIdle()
            return true
        }

        private fun ComposeUiTest.pointAtCell(argument: String, hover: Boolean) {
            waitForIdle()
            val (x, z) = argument.split(" ").map { it.toInt() }
            val (px, py) = cellPixel(x, z)
            if (hover) {
                controller.hover(px, py, viewportWidth, viewportHeight, 16f)
            } else {
                controller.tap(px, py, viewportWidth, viewportHeight, 16f)
            }
        }

        /** Open meadow cells near the middle of the view that a click really lands on, kept a few cells apart. */
        private fun findOpenSpots(): List<GridCell> {
            val world = checkNotNull(controller.renderWorld)
            val aim = viewportWidth * 0.58f to viewportHeight * 0.45f
            return IslandEcology(world.terrain).roamCells(Species.Rabbit)
                .filter { checkNotNull(world.terrain.cellAt(it.x, it.z)).walkable }
                .mapNotNull { cell -> runCatching { cellPixel(cell.x, cell.z) }.getOrNull()?.let { cell to it } }
                .filter { (cell, at) ->
                    controller.pick(at.first, at.second, viewportWidth, viewportHeight, 0f)?.ground
                        ?.let { it.x == cell.x && it.z == cell.z } == true
                }
                .sortedBy { (_, at) -> hypot(at.first - aim.first, at.second - aim.second) }
                .map { it.first }
                .fold(emptyList()) { chosen, cell ->
                    val apart = chosen.all { abs(it.x - cell.x) + abs(it.z - cell.z) >= 3 }
                    if (chosen.size < 8 && apart) chosen + cell else chosen
                }
        }

        /** Dialogs and popups compose in their own roots; paints each over the screen where it sits. */
        private fun ComposeUiTest.shot(name: String) {
            waitForIdle()
            val roots = onAllNodes(isRoot())
            val image = roots[0].captureToImage().toAwtImage()
            val canvas2d = image.createGraphics()
            for (index in 1..<roots.fetchSemanticsNodes().size) {
                val node = roots[index]
                val bounds = node.fetchSemanticsNode().boundsInWindow
                canvas2d.drawImage(node.captureToImage().toAwtImage(), bounds.left.toInt(), bounds.top.toInt(), null)
            }
            canvas2d.dispose()
            ImageIO.write(image, "png", File(evidence, "$name.png"))
            println("Captured $name ${image.width}x${image.height}")
        }
    }
}

/** One frame of a "play" step, in milliseconds. */
private const val FRAME_MILLIS = 16L
