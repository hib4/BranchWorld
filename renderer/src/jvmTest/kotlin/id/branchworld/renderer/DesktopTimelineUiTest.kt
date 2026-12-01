package id.branchworld.renderer

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.branchworld.game.platform.AppServices
import id.branchworld.game.platform.viewport.worldViewport
import id.branchworld.game.ui.app.App
import id.branchworld.simulation.projection.WorldRenderSource
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DesktopTimelineUiTest {
    @Test
    fun seekForkAndSwitchAtTheSameTick() = runDesktopComposeUiTest(width = 1000, height = 1400) {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
        }
        var viewport: WorldRenderSource? = null
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                App(AppServices(viewport = worldViewport { _, world -> SideEffect { viewport = world } }))
            }
        }
        waitUntil(timeoutMillis = 5_000) { viewport != null }
        beginFadingGrove()
        awaitControl("Pause")
        tap("Pause")
        tap("Menu")
        tap("Settings")
        click("Timeline tick tools")
        tap("Close")
        tap("Timeline")
        enterTick("60")
        onNodeWithText("Play to tick").performClick()
        waitUntil(timeoutMillis = 8_000) { viewport?.poses?.value?.tick == 60L }
        enterTick("20")
        onNodeWithText("Go to tick").performClick()
        waitUntil(timeoutMillis = 5_000) { viewport?.poses?.value?.tick == 20L }
        onNodeWithText("Start another history here").performClick()
        onNodeWithText("Create a branch at tick 20").assertIsDisplayed()
        onAllNodes(hasSetTextAction())[1].performTextReplacement("Restored Forest")
        onNodeWithText("Start this history").performClick()
        awaitText("History: Restored Forest")
        enterTick("60")
        onNodeWithText("Play to tick").performClick()
        waitUntil(timeoutMillis = 8_000) { viewport?.poses?.value?.tick == 60L }
        onNodeWithText("First history").performClick()
        awaitText("History: First history")
        waitUntil(timeoutMillis = 8_000) { viewport?.poses?.value?.tick == 60L }
    }

    @Test
    fun compareScrubberAndViewportHoldTheSameTickForBothBranches() =
        runDesktopComposeUiTest(width = 720, height = 1000) {
            val owner = object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                    currentState = Lifecycle.State.RESUMED
                }
            }
            var viewport: WorldRenderSource? = null
            setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    App(AppServices(viewport = worldViewport { _, world -> SideEffect { viewport = world } }))
                }
            }
            waitUntil(timeoutMillis = 5_000) { viewport != null }
            beginFadingGrove()
            awaitControl("Pause")
            tap("Pause")
            tap("Menu")
            tap("Settings")
            click("Timeline tick tools")
            tap("Close")
            tap("Timeline")
            enterTick("60")
            click("Play to tick")
            waitUntil(timeoutMillis = 8_000) { viewport?.poses?.value?.tick == 60L }
            enterTick("20")
            click("Go to tick")
            waitUntil(timeoutMillis = 5_000) { viewport?.poses?.value?.tick == 20L }
            click("Start another history here")
            onNodeWithText("Start this history").performClick()
            awaitText("History: History 2")
            enterTick("60")
            click("Play to tick")
            waitUntil(timeoutMillis = 8_000) { viewport?.poses?.value?.tick == 60L }
            val stableViewport = checkNotNull(viewport)
            click("Compare histories")
            awaitText("Viewing History 2 at tick 60")
            click("Compare details")
            onNodeWithContentDescription("Timeline position").performScrollTo()
                .performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
            awaitText("Viewing History 2 at tick 20")
            click("Show left")
            awaitText("Viewing First history at tick 20")
            assertEquals(1, stableViewport.poses.value.branchId)
            assertEquals(20L, stableViewport.poses.value.tick)
            assertEquals(stableViewport, viewport)
            click("Close comparison")
            waitUntil(timeoutMillis = 8_000) { viewport?.poses?.value?.tick == 60L }
            assertEquals(60L, stableViewport.poses.value.tick)
        }

    private fun ComposeUiTest.click(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
    }

    private fun ComposeUiTest.enterTick(tick: String) {
        onNode(hasSetTextAction()).performScrollTo().performTextReplacement(tick)
    }

    /** Waits for the world to open: a control shown by its label (wide) or its description (narrow). */
    private fun ComposeUiTest.awaitControl(label: String) {
        waitUntil(timeoutMillis = 20_000) {
            onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() ||
                onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeUiTest.awaitText(text: String) {
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
