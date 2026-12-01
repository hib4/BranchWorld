package id.branchworld.game.ui.world

import id.branchworld.game.platform.sound.WorldSound
import id.branchworld.game.platform.sound.WorldSoundPlayer

/** Sound and attention for an open world. */
internal class WorldSoundState(
    val sounds: WorldSoundPlayer?,
    /** The player has world sounds on. */
    val enabled: Boolean,
    /** The window is in front and the app is running, so the world may be heard. */
    val active: Boolean,
    /** The player has music on. */
    val music: Boolean = false,
) {
    fun play(sound: WorldSound) {
        if (enabled) sounds?.play(sound)
    }
}
