package id.branchworld.renderer

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.branchworld.game.platform.AppServices
import id.branchworld.game.ui.app.App
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The New world page: a page taller than a short phone window scrolls its last board fully into view, and the page
 * opens ready to make a Wild world on The Fading Grove.
 */
@OptIn(ExperimentalTestApi::class)
class DesktopMenuScrollUiTest {
    @Test
    fun newWorldPageScrollsItsCreateButtonFullyIntoView() = runDesktopComposeUiTest(width = 390, height = 560) {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
        }
        setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { App(AppServices()) } }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("New world").fetchSemanticsNodes().isNotEmpty() }
        tap("New world")
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Create world").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Create world").performScrollTo()
        waitForIdle()
        val bounds = onNodeWithText("Create world").fetchSemanticsNode().boundsInRoot
        val bottom = bounds.bottom / density.density
        assertTrue(
            bounds.top >= 0f && bottom <= 560f,
            "Create world sits at ${bounds.top / density.density}..$bottom dp in a 560 dp window",
        )
    }

    @Test
    fun newWorldPageStartsOnTheFadingGroveWithWildLifeFirst() = runDesktopComposeUiTest(width = 1280, height = 900) {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
        }
        setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { App(AppServices()) } }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("New world").fetchSemanticsNodes().isNotEmpty() }
        tap("New world")
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Create world").fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNode(hasText("The Fading Grove") and isSelectable()).assertIsSelected()
        onNode(hasText("Cairnwater") and isSelectable()).assertIsNotSelected()
        val wild = onNode(hasText("Wild") and isSelectable()).assertIsSelected().fetchSemanticsNode().boundsInRoot
        val empty = onNode(hasText("Empty land") and isSelectable()).assertIsNotSelected().fetchSemanticsNode()
            .boundsInRoot
        assertTrue(wild.right <= empty.left, "Wild sits left of Empty land: $wild, $empty")
        val evidence = File("../build/verification/new-world-defaults").apply { mkdirs() }
        ImageIO.write(onNode(isRoot()).captureToImage().toAwtImage(), "png", File(evidence, "new-world-1280.png"))
    }
}
