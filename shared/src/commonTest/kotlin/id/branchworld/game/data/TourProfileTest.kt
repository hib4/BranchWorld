package id.branchworld.game.data

import id.branchworld.game.domain.onboarding.FirstWorldTour
import id.branchworld.game.domain.onboarding.TourProgress
import id.branchworld.game.domain.onboarding.TourStatus
import id.branchworld.game.platform.storage.WorldSaveStore
import id.branchworld.game.runSimulationTest
import id.branchworld.simulation.core.LargeLifeRulesVersion
import id.branchworld.simulation.core.LargeWatershedWorldgenVersion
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

    private fun MemoryStore.profile() = checkNotNull(PlayerProfileCodec.decode(files[ProfileFile]))

    @Test
    fun aBrandNewPlayerIsWaitingForTheTour() = runSimulationTest {
        val store = MemoryStore()
        val profiles = open(store)
        assertEquals(TourStatus.NotStarted, profiles.profile.value?.onboarding?.status)
    }

    @Test
    fun aPlayerWhoAlreadyHadWorldsIsOfferedItOnceAndAReplayIsKept() = runSimulationTest {
        val store = MemoryStore()
        val earlier = PlayerProfile(atlas = listOf(AtlasEntry("world-1.json", 1L, LargeWatershedWorldgenVersion, LargeLifeRulesVersion, name = "Moss")))
        store.files[ProfileFile] = PlayerProfileCodec.encode(earlier)
        assertEquals(TourStatus.Offered, open(store).profile.value?.onboarding?.status)
        assertEquals(TourStatus.Offered, store.profile().onboarding.status)

        // They ask for it again at the title; it must still be waiting after the app restarts.
        store.files[ProfileFile] = PlayerProfileCodec.encode(store.profile().copy(onboarding = TourProgress()))
        assertEquals(TourStatus.NotStarted, open(store).profile.value?.onboarding?.status)
    }

    @Test
    fun progressPartWayThroughIsRestoredExactly() = runSimulationTest {
        val store = MemoryStore()
        val midway = TourProgress(TourStatus.Active, FirstWorldTour.Mind, "world-2.json",
            baseline = mapOf("tick" to 4400L, "id" to 31L), marks = setOf("follow"))
        store.files[ProfileFile] = PlayerProfileCodec.encode(PlayerProfile(onboarding = midway, hints = listOf("tour-settled")))
        assertEquals(midway, open(store).profile.value?.onboarding)
    }
}
