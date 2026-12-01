package id.branchworld.renderer.camera

import id.branchworld.game.platform.viewport.ViewportMessage

/** What the 3D view is doing. Everything but [Ready] is shown over the view so the player knows why it is still. */
internal sealed interface ViewportStatus {
    /** What to say over the view, or null once the island is drawn. The interface words it. */
    val message: ViewportMessage?

    data object Starting : ViewportStatus {
        override val message = ViewportMessage.Starting
    }

    data object Loading : ViewportStatus {
        override val message = ViewportMessage.Loading
    }

    data object Ready : ViewportStatus {
        override val message: ViewportMessage? = null
    }

    data class Failed(override val message: ViewportMessage) : ViewportStatus
}
