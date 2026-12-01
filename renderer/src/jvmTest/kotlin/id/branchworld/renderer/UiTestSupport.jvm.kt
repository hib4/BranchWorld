package id.branchworld.renderer

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import id.branchworld.simulation.core.WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.projection.WorldRenderSource

/** Taps a control by its visible label, or by its spoken label when a compact layout shows only its icon. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.tap(label: String) {
    val byText = onAllNodesWithText(label)
    val node = if (byText.fetchSemanticsNodes().isNotEmpty()) byText[0] else onAllNodesWithContentDescription(label)[0]
    runCatching { node.performScrollTo() }
    node.performClick()
}

/**
 * Living worlds are the front door; the crafted stories and the earlier sandbox are kept behind developer mode.
 * Turns it on from the title screen's Settings so those menus appear.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.developerMode() {
    waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Settings").fetchSemanticsNodes().isNotEmpty() }
    if (onAllNodesWithText("Stories").fetchSemanticsNodes().isNotEmpty()) return
    tap("Settings")
    unlockDeveloperOptions()
    tap("Show earlier content")
    tap("Close")
    waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Stories").fetchSemanticsNodes().isNotEmpty() }
}

/** In Settings: seven taps on the footnote show the developer options, as a developer would. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.unlockDeveloperOptions() {
    if (onAllNodesWithText("Show earlier content").fetchSemanticsNodes().isNotEmpty()) return
    repeat(7) { tap("Settings are kept on this device.") }
    waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Show earlier content").fetchSemanticsNodes().isNotEmpty() }
}

/** From the title screen in developer mode: Stories, then Begin on the first chapter. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.beginFadingGrove() {
    developerMode()
    tap("Stories")
    tap("Begin")
}

/** From the world: the pause menu's way back to the title screen. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.returnToTitle() {
    tap("Menu")
    tap("Return to home")
}

/** The earlier stories run on the classic island (world generator 2); the title now shows a large living world. */
internal fun WorldRenderSource?.isStoryIsland() = this?.terrain?.key?.worldgenVersion == WATERSHED_WORLDGEN_VERSION
