package id.branchworld.game.platform.viewport

import androidx.compose.runtime.Composable
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.viewport_assets_failed
import branchworld.shared.generated.resources.viewport_browser_unsupported
import branchworld.shared.generated.resources.viewport_display_failed
import branchworld.shared.generated.resources.viewport_loading
import branchworld.shared.generated.resources.viewport_reload_page
import branchworld.shared.generated.resources.viewport_reopen_app
import branchworld.shared.generated.resources.viewport_starting
import org.jetbrains.compose.resources.stringResource

/** What a renderer can say over the 3D view, worded by the interface so every platform shows the same text. */
enum class ViewportMessage { Starting, Loading, AssetsFailed, DisplayFailed, ReopenApp, ReloadPage, BrowserUnsupported }

/** The words for [message], from the game's string resources. */
@Composable
fun viewportText(message: ViewportMessage): String = stringResource(
    when (message) {
        ViewportMessage.Starting -> Res.string.viewport_starting
        ViewportMessage.Loading -> Res.string.viewport_loading
        ViewportMessage.AssetsFailed -> Res.string.viewport_assets_failed
        ViewportMessage.DisplayFailed -> Res.string.viewport_display_failed
        ViewportMessage.ReopenApp -> Res.string.viewport_reopen_app
        ViewportMessage.ReloadPage -> Res.string.viewport_reload_page
        ViewportMessage.BrowserUnsupported -> Res.string.viewport_browser_unsupported
    },
)
