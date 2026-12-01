package id.branchworld.game.platform

/**
 * The development log. Routine lines (timings, hashes, sounds started) print only when [verbose] is on: developer mode
 * in Settings, or a development launch ([forced]). Problems always print, as one line; the stack trace only when verbose.
 */
object DevLog {
    /** Set by a development launch, such as the desktop app with -Dbranchworld.dev=true. */
    var forced: Boolean = false

    /** Follows the player's developer mode. */
    var developer: Boolean = false
    val verbose: Boolean get() = forced || developer

    fun info(message: () -> String) {
        if (verbose) println(message())
    }

    fun warn(message: String, error: Throwable? = null) {
        val cause = error?.let {
            if (verbose) {
                "\n${it.stackTraceToString()}"
            } else {
                ": ${it::class.simpleName} ${it.message.orEmpty()}".trimEnd()
            }
        }
        println(message + cause.orEmpty())
    }
}
