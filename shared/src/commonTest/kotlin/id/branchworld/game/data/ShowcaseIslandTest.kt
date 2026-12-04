package id.branchworld.game.data

import id.branchworld.game.domain.IslandSessionKey
import id.branchworld.game.domain.SHOWCASE_DAWN_TICK
import id.branchworld.game.domain.onboarding.OPENING_HINT
import id.branchworld.game.domain.onboarding.OpeningFilm
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.platform.storage.WorldSaveStore
import id.branchworld.game.runSimulationTest
import id.branchworld.game.ui.app.navigation.ShellState
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.life.WorldStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The living island behind a new player's title is never kept: nothing reaches storage or the atlas, however long it
 * lives. Whether the opening film has been seen is kept in the profile, so it is never forced on a player twice.
 */
class ShowcaseIslandTest {
    private class MemoryStore : WorldSaveStore {
        val files = linkedMapOf<String, ByteArray>()
        override suspend fun read(maxBytes: Int): ByteArray? = null
        override suspend fun write(bytes: ByteArray, replace: Boolean) = false
        override suspend fun readFile(name: String, maxBytes: Int) = files[name]
        override suspend fun writeFile(name: String, bytes: ByteArray): Boolean {
            files[name] = bytes
            return true
        }
    }

    @Test
    fun theShowcaseBeginsWildAndIsNeverSaved() = runSimulationTest {
        val key = IslandSessionKey.showcase()
        assertTrue(key.isShowcase)
        assertTrue(key.living)
        assertEquals(WorldStart.Wild, key.start)
        assertFalse(IslandSessionKey.living(key.terrain.seed, "world-1.json", WorldStart.Wild).isShowcase)

        val store = MemoryStore()
        val worlds = WorldRepository()
        worlds.open(key, store)
        val island = worlds.state.value as IslandLoad.Ready
        assertEquals(key, island.key)
        assertEquals(SHOWCASE_DAWN_TICK, island.world.poses.value.tick, "seen already alive, at a dawn")
        val species = island.world.poses.value.creatures.map { it.species }.toSet()
        assertEquals(setOf(Species.Rabbit, Species.Deer, Species.Fox), species)
        // The opening film and a minute of the title after it pass without a fire.
        val end = SHOWCASE_DAWN_TICK + 1_200
        island.clock.playTo(end)
        val clock = launch { island.clock.run(isActive = { true }, wait = { yield() }) }
        while (island.clock.state.tick < end) {
            assertTrue(island.world.poses.value.fire?.burning.isNullOrEmpty(), "fire at ${island.clock.state.tick}")
            yield()
        }
        clock.cancel()

        assertNull(worlds.autosave(store))
        assertNull(worlds.summary())
        assertTrue(store.files.isEmpty(), "Nothing written: ${store.files.keys}")
    }

    @Test
    fun theTitleRemembersItIsShowingTheShowcase() {
        val shown = ShellState().selectIsland(IslandSessionKey.showcase())
        val saved = with(ShellState.saver) { androidx.compose.runtime.saveable.SaverScope { true }.save(shown) }
        val restored = ShellState.saver.restore(checkNotNull(saved))
        assertEquals(IslandSessionKey.showcase(), restored?.island)
    }

    @Test
    fun aSeenFilmStaysSeenAfterTheAppRestarts() = runSimulationTest {
        val store = MemoryStore()
        val first = ProfileRepository(store, WorldRepository()).also { it.load() }
        assertTrue(OpeningFilm.shouldPlay(checkNotNull(first.profile.value)))
        first.update(OpeningFilm::watched)
        store.files[PROFILE_FILE] = PlayerProfileCodec.encode(checkNotNull(first.profile.value))

        val second = ProfileRepository(store, WorldRepository()).also { it.load() }
        val profile = checkNotNull(second.profile.value)
        assertTrue(profile.seen(OPENING_HINT))
        assertFalse(OpeningFilm.shouldPlay(profile))
    }
}
