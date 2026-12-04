package id.branchworld.game.ui.home

import id.branchworld.game.data.GameSettings
import id.branchworld.game.data.WorldCodeImport
import id.branchworld.game.data.key
import id.branchworld.game.domain.IslandSessionKey
import id.branchworld.game.ui.app.navigation.HomeScreen
import id.branchworld.simulation.ecology.life.WorldStart

/** What the title side of the shell can ask for. */
internal interface HomeActions {
    fun enter(key: IslandSessionKey, start: Boolean)
    fun createWorld(seed: Long, start: WorldStart, name: String)
    fun show(screen: HomeScreen)
    fun openCode(result: WorldCodeImport.Open)
    fun retry()
    fun changeSettings(next: GameSettings)

    /** Asks for the first-world tour again: it begins in the next world opened. */
    fun replayTour()

    /** Plays the opening film again, here on the title. */
    fun replayOpening()
}
