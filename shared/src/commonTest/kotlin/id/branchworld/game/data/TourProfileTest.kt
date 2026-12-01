package id.branchworld.game.data

import id.branchworld.game.domain.onboarding.FirstWorldTour
import id.branchworld.game.domain.onboarding.TourProgress
import id.branchworld.game.domain.onboarding.TourStatus
import id.branchworld.game.platform.storage.WorldSaveStore
import id.branchworld.game.runSimulationTest
import id.branchworld.simulation.core.LARGE_LIFE_RULES_VERSION
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import kotlin.test.Test
import kotlin.test.assertEquals

/** The tour's progress lives in the player's profile file and survives closing and reopening the app. */
class TourProfileTest {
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

    private suspend fun open(store: MemoryStore) = ProfileRepository(store, WorldRepository()).also { it.load() }

    private fun MemoryStore.profile() = checkNotNull(PlayerProfileCodec.decode(files[PROFILE_FILE]))

    @Test
    fun aBrandNewPlayerIsWaitingForTheTour() = runSimulationTest {
        val store = MemoryStore()
        val profiles = open(store)
        assertEquals(TourStatus.NotStarted, profiles.profile.value?.onboarding?.status)
    }

    @Test
    fun aPlayerWhoAlreadyHadWorldsIsOfferedItOnceAndAReplayIsKept() = runSimulationTest {
        val store = MemoryStore()
        val earlier =
            PlayerProfile(
                atlas = listOf(
                    AtlasEntry(
                        "world-1.json",
                        1L,
                        LARGE_WATERSHED_WORLDGEN_VERSION,
                        LARGE_LIFE_RULES_VERSION,
                        name = "Moss",
                    ),
                ),
            )
        store.files[PROFILE_FILE] = PlayerProfileCodec.encode(earlier)
        assertEquals(TourStatus.Offered, open(store).profile.value?.onboarding?.status)
        assertEquals(TourStatus.Offered, store.profile().onboarding.status)

        // They ask for it again at the title; it must still be waiting after the app restarts.
        store.files[PROFILE_FILE] = PlayerProfileCodec.encode(store.profile().copy(onboarding = TourProgress()))
        assertEquals(TourStatus.NotStarted, open(store).profile.value?.onboarding?.status)
    }

    @Test
    fun progressPartWayThroughIsRestoredExactly() = runSimulationTest {
        val store = MemoryStore()
        val midway = TourProgress(
            TourStatus.Active,
            FirstWorldTour.MIND,
            "world-2.json",
            baseline = mapOf("tick" to 4400L, "id" to 31L),
            marks = setOf("follow"),
        )
        store.files[PROFILE_FILE] =
            PlayerProfileCodec.encode(PlayerProfile(onboarding = midway, hints = listOf("tour-settled")))
        assertEquals(midway, open(store).profile.value?.onboarding)
    }
}
