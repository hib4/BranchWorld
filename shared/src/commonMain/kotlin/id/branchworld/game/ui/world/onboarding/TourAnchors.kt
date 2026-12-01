package id.branchworld.game.ui.world.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import id.branchworld.game.domain.onboarding.TourTarget

/**
 * Where the interface drew each piece the tour may point at, in root coordinates, as the pieces report themselves.
 * Nothing is placed by hand-written coordinates: a piece that is not on screen simply has no entry.
 */
@Stable
internal class TourAnchors {
    private val bounds = mutableStateMapOf<TourTarget, Rect>()

    operator fun get(target: TourTarget): Rect? = bounds[target]

    fun report(target: TourTarget, rect: Rect) {
        if (bounds[target] != rect) bounds[target] = rect
    }

    fun forget(target: TourTarget) {
        bounds.remove(target)
    }
}

internal val LocalTourAnchors = staticCompositionLocalOf<TourAnchors?> { null }

/** Reports where this piece is drawn, so the tour can light it; forgets it when the piece leaves the screen. */
@Composable
internal fun Modifier.tourAnchor(target: TourTarget): Modifier {
    val anchors = LocalTourAnchors.current ?: return this
    DisposableEffect(anchors, target) { onDispose { anchors.forget(target) } }
    return onGloballyPositioned { anchors.report(target, it.boundsInRoot()) }
}
