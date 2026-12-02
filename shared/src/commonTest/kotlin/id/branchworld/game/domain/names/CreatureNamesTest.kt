package id.branchworld.game.domain.names

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CreatureNamesTest {
    @Test
    fun theSameWorldAlwaysNamesItsAnimalsAlike() {
        val seed = CreatureNames.seedOf(islandSeed = 42, slot = "living-3")
        assertEquals((1L..80L).map(CreatureNames(seed)::of), (1L..80L).map(CreatureNames(seed)::of))
    }

    @Test
    fun differentWorldsMeetDifferentFounders() {
        val first = CreatureNames(CreatureNames.seedOf(42, "living-1"))
        val second = CreatureNames(CreatureNames.seedOf(42, "living-2"))
        assertNotEquals((1L..9L).map(first::of), (1L..9L).map(second::of))
    }

    @Test
    fun noNameRepeatsBeforeEveryNameIsUsed() {
        val names = CreatureNames(7)
        val many = (1L..(32L + 512L)).map(names::of)
        assertEquals(many.size, many.toSet().size)
        assertTrue(many.all { it.length <= 13 }, "every name fits the creature card: ${many.maxBy { it.length }}")
    }

    @Test
    fun islandsAreNamedBySeed() {
        assertEquals(IslandNames.of(1234), IslandNames.of(1234))
        assertTrue((1L..40L).map(IslandNames::of).toSet().size > 20, "seeds give varied names")
    }
}
