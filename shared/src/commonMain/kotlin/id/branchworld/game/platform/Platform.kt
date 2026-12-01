package id.branchworld.game.platform

interface Platform {
    val name: String

    /** Players mostly reach this platform's world with their fingers, so guidance shows touch gestures first. */
    val touchFirst: Boolean get() = false
}

expect fun getPlatform(): Platform
