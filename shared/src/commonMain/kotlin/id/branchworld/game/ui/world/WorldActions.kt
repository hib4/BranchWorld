package id.branchworld.game.ui.world

import id.branchworld.game.data.PlayerProfile
import id.branchworld.game.domain.IslandSessionKey
import id.branchworld.game.ui.app.navigation.HomeScreen

/** What an open world can ask of the shell around it. */
internal interface WorldActions {
    /** Leaves for the title, keeping the world. */
    fun leave()

    /** Leaves for another home screen. */
    fun leaveTo(screen: HomeScreen)
    fun enter(key: IslandSessionKey, start: Boolean)
    fun retry()
    fun autosave()
    fun updateProfile(change: (PlayerProfile) -> PlayerProfile)
}
