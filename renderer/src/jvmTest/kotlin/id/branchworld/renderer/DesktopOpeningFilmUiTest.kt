package id.branchworld.renderer

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.branchworld.game.platform.AppServices
import id.branchworld.game.platform.HostShell
import id.branchworld.game.platform.storage.WorldSaveStore
import id.branchworld.game.platform.viewport.worldViewport
import id.branchworld.game.ui.app.App
import id.branchworld.simulation.projection.OpeningShot
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.WorldRenderSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The opening film on the real App: a new player sees it once over the living showcase island, can go on or skip at
 * any moment, and lands on the title with New world pointed out. Returning players are never made to watch it.
 */
@OptIn(ExperimentalTestApi::class)
class DesktopOpeningFilmUiTest {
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

    private class Harness {
        var back: (() -> Unit)? = null
        var world: WorldRenderSource? = null
        val requests = mutableListOf<WorldCamera>()
        val shots: List<OpeningShot.Shot> get() = requests.mapNotNull { it.openingShot?.shot }.distinct()
    }

    private fun ComposeUiTest.launch(store: MemoryStore, rendererFailed: Boolean = false): Harness {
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
                        viewport = worldViewport(
                            present = { app.requests += it },
                            failed = { rendererFailed },
                        ) { modifier, projection ->
                            SideEffect { app.world = projection }
                            Box(modifier)
                        },
                        saveStore = store,
                        shell = HostShell(backHandler = { enabled, onBack ->
                            SideEffect { app.back = onBack.takeIf { enabled } }
                        }),
                    ),
                )
            }
        }
        return app
    }

    private fun ComposeUiTest.shows(text: String) =
        onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    /**
     * Steps the test clock a tenth of a second at a time until [done]. The film's clock runs every frame, so an idle
     * wait would play the whole film at once; stepping sees each beat as a player would.
     */
    private fun ComposeUiTest.stepUntil(what: String, seconds: Int = 40, done: () -> Boolean) {
        mainClock.autoAdvance = false
        val deadline = System.nanoTime() + 30_000_000_000L
        var stepped = 0
        while (!done()) {
            if (System.nanoTime() > deadline || stepped > seconds * 10) {
                val seen = onAllNodesWithText("", substring = true).fetchSemanticsNodes()
                    .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString() }
                throw AssertionError("Waited for $what; on screen: $seen")
            }
            mainClock.advanceTimeBy(100)
            stepped++
            Thread.sleep(2)
        }
    }

    private fun ComposeUiTest.awaitText(text: String, seconds: Int = 40) =
        stepUntil("\"$text\"", seconds) { shows(text) }

    private fun ComposeUiTest.awaitSeen(store: MemoryStore) =
        stepUntil("the film marked seen") { "\"opening\"" in store.profile }

    private fun ComposeUiTest.awaitTitle() = awaitText("New world")

    @Test
    fun aNewPlayerSeesTheWholeFilmOverTheLivingIslandAndLandsOnNewWorld() =
        runDesktopComposeUiTest(width = 1280, height = 800) {
            val store = MemoryStore()
            val app = launch(store)
            awaitText("Every world has a beginning.")
            assertFalse(shows("New world"), "the menu waits for the film")
            awaitText("And slowly, life found its way.")
            awaitText("But not every world follows the same story.")
            awaitText("Your world awaits.")
            assertTrue(
                onAllNodesWithContentDescription("BranchWorld").fetchSemanticsNodes().isNotEmpty(),
                "the last beat ends on the logo",
            )
            awaitTitle()
            assertTrue(shows("Create your first world"))
            assertFalse(shows("Every world has a beginning."))
            assertNotNull(app.requests.last().openingShot, "the menu sets down as the last shot settles")
            stepUntil("the film to end") { app.requests.last().openingShot == null }
            assertEquals(OpeningShot.Shot.entries, app.shots, "every shot was filmed, in order")
            assertNull(app.requests.last().openingShot, "the camera is the player's again")
            assertTrue(app.requests.last().titleDay)
            onNodeWithContentDescription(
                "BranchWorld",
            ).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))

            // The island behind it all is the living showcase, alive and never written anywhere.
            val world = checkNotNull(app.world)
            assertTrue(world.poses.value.creatures.isNotEmpty())
            stepUntil("the showcase to live") { world.poses.value.tick > 0 }
            assertTrue(store.files.keys.none { it.startsWith("showcase") }, "${store.files.keys}")
            awaitSeen(store)
        }

    @Test
    fun aRendererFailureOpensTheMenusWithoutPlayingTheFilm() = runDesktopComposeUiTest(width = 412, height = 915) {
        val store = MemoryStore()
        val app = launch(store, rendererFailed = true)
        awaitTitle()
        stepUntil("the startup logo to fade") { !shows("Setting the island down") }
        assertFalse(shows("Every world has a beginning."))
        assertTrue(app.shots.isEmpty())
        tap("Settings")
        awaitText("Watch the opening again")
        runOnIdle { checkNotNull(app.back).invoke() }
        awaitTitle()
        assertFalse(shows("Watch the opening again"))
        assertFalse("\"opening\"" in store.profile)
    }

    @Test
    fun tappingGoesOnBeatByBeatAndSkipGoesStraightToTheTitle() = runDesktopComposeUiTest(width = 1280, height = 800) {
        val store = MemoryStore()
        launch(store)
        awaitText("Every world has a beginning.")
        onAllNodesWithContentDescription("Continue")[0].performClick()
        awaitText("And slowly, life found its way.", seconds = 1)
        onRoot().performKeyInput { pressKey(Key.Spacebar) }
        awaitText("But not every world follows the same story.", seconds = 1)
        assertFalse("\"opening\"" in store.profile, "not seen until the last beat")
        tap("Skip")
        awaitTitle()
        assertFalse(shows("But not every world"))
        assertTrue(shows("Create your first world"))
        awaitSeen(store)
    }

    @Test
    fun escapeSkipsAndTheFilmIsNeverShownAgainAfterARestart() {
        val store = MemoryStore()
        runDesktopComposeUiTest(width = 1280, height = 800) {
            launch(store)
            awaitText("Every world has a beginning.")
            onRoot().performKeyInput { pressKey(Key.Escape) }
            awaitTitle()
            awaitSeen(store)
        }
        runDesktopComposeUiTest(width = 1280, height = 800) {
            val app = launch(store)
            awaitTitle()
            assertFalse(shows("Every world has a beginning."))
            assertTrue(app.requests.none { it.openingShot != null })
        }
    }

    @Test
    fun aFilmInterruptedBeforeItsLastBeatPlaysAgainFromTheStart() {
        val store = MemoryStore()
        runDesktopComposeUiTest(width = 1280, height = 800) {
            launch(store)
            awaitText("Every world has a beginning.")
            awaitText("And slowly, life found its way.")
            // The app is closed here, part way through.
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            launch(store)
            awaitText("Every world has a beginning.")
            tap("Skip")
            awaitTitle()
        }
    }

    @Test
    fun aPlayerWithAWorldGoesStraightToTheirTitleAndCanWatchItFromSettings() {
        val store = MemoryStore()
        runDesktopComposeUiTest(width = 1280, height = 800) {
            launch(store)
            awaitText("Every world has a beginning.")
            tap("Skip")
            awaitTitle()
            // The film is over: the clock can run by itself again for the ordinary way into a world.
            mainClock.autoAdvance = true
            tap("New world")
            tap("Empty land")
            tap("Create world")
            // The first-world tour takes over in the player's own world; the film said nothing it repeats.
            waitUntil(timeoutMillis = 20_000) { shows("A world of your own") }
            assertFalse(shows("Every world has a beginning."))
        }
        runDesktopComposeUiTest(width = 1280, height = 800) {
            val app = launch(store)
            waitUntil(timeoutMillis = 20_000) { shows("New world") }
            assertTrue(shows("Continue"))
            assertTrue(app.requests.none { it.openingShot != null })
            tap("Settings")
            waitUntil(timeoutMillis = 5_000) { shows("Watch the opening again") }
            mainClock.autoAdvance = false
            tap("Watch the opening again")
            awaitText("Every world has a beginning.")
            tap("Skip")
            awaitTitle()
        }
    }
}
