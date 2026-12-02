package id.branchworld.game.domain.tales

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.EventRef
import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.life.CreatureLife
import id.branchworld.simulation.ecology.life.Origin
import id.branchworld.simulation.ecology.life.Pack
import id.branchworld.simulation.ecology.life.Sex
import id.branchworld.simulation.ecology.wildlife.WildlifeEvent
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TaleSifterTest {
    private val here = GridCell(3, 4)

    private fun event(id: Int, tick: Long, kind: WorldEventKind, subject: Int = 0, detail: Int = 0) =
        WorldEvent(id, tick, kind, here, subject, detail)

    private fun animal(
        id: Long,
        species: Species,
        origin: Origin = Origin.Born,
        kills: Int = 0,
        litters: Int = 0,
        packId: Int = 0,
    ) = Creature(
        id,
        species,
        here,
        life = CreatureLife(Sex.Female, origin, kills = kills, litters = litters, packId = packId),
    )

    private fun source(
        events: List<WorldEvent> = emptyList(),
        animals: List<Creature> = emptyList(),
        packs: List<Pack> = emptyList(),
        milestones: List<WildlifeEvent> = emptyList(),
        tick: Long = 5_000,
    ) = TaleSource(tick, events, animals, packs, milestones)

    private fun kinds(source: TaleSource) = TaleSifter.sift(source).map { it.kind }.toSet()

    @Test
    fun aSingleEventIsNeverATale() {
        val events = listOf(
            event(1, 100, WorldEventKind.Boom, subject = 30, detail = Species.Rabbit.canonicalId),
            event(2, 200, WorldEventKind.Escaped, subject = 7, detail = 3),
            event(3, 300, WorldEventKind.PackFormed, subject = 1),
        )
        val tales = TaleSifter.sift(
            source(events, packs = listOf(Pack(1, 300, here)), animals = listOf(animal(7, Species.Rabbit))),
        )
        assertEquals(emptyList(), tales)
    }

    @Test
    fun theSameEscapeTwiceIsATaleAboutBothAnimals() {
        val events = listOf(
            event(1, 100, WorldEventKind.Escaped, subject = 7, detail = 3),
            event(2, 900, WorldEventKind.Escaped, subject = 7, detail = 3),
            event(3, 950, WorldEventKind.Escaped, subject = 8, detail = 3),
        )
        val tale = TaleSifter.sift(source(events)).single()
        assertEquals(TaleKind.RepeatEscape, tale.kind)
        assertEquals(listOf(7L, 3L), tale.subjects)
        assertEquals(listOf(2), tale.numbers)
        assertEquals(900L, tale.tick)
        assertEquals(listOf(events[0].ref, events[1].ref), tale.causes)
    }

    @Test
    fun aSurvivorWhoRaisesYoungIsTold() {
        val events = listOf(event(1, 100, WorldEventKind.Escaped, subject = 7, detail = 3))
        val tales = TaleSifter.sift(source(events, animals = listOf(animal(7, Species.Rabbit, litters = 1))))
        val tale = tales.single()
        assertEquals(TaleKind.SurvivorParent, tale.kind)
        assertEquals(listOf(7L, 3L), tale.subjects)
        assertEquals(listOf(1, 1), tale.numbers)
    }

    @Test
    fun huntersAreToldAtTheirTalliesOnly() {
        val hunters = listOf(animal(3, Species.Wolf, kills = 4), animal(4, Species.Fox, kills = 6))
        val tale = TaleSifter.sift(source(animals = hunters)).single()
        assertEquals(TaleKind.SeasonedHunter, tale.kind)
        assertEquals("hunter:4:5", tale.key)
        assertEquals(listOf(5), tale.numbers)
    }

    @Test
    fun theLastOfAKindIsToldOnlyAfterLosses() {
        val lone = listOf(animal(9, Species.Fox))
        assertTrue(TaleKind.LastOfKind !in kinds(source(animals = lone)), "set down alone: no tale")
        val lost = WildlifeEvent(400, 10, Species.Fox, WildlifeMilestone.Scarcity, here)
        val tale = TaleSifter.sift(source(animals = lone, milestones = listOf(lost))).single()
        assertEquals(TaleKind.LastOfKind, tale.kind)
        assertEquals(Species.Fox, tale.species)
        assertEquals(listOf(9L), tale.subjects)
    }

    @Test
    fun packsAreToldWhenTheyBreakAndWhenTheyAreFull() {
        val formed = event(1, 2_400, WorldEventKind.PackFormed, subject = 2)
        val broken = TaleSifter.sift(source(listOf(formed))).single()
        assertEquals(TaleKind.PackBroken, broken.kind)
        assertEquals(listOf(3), broken.numbers, "formed on day 3")

        val wolves = (20L..25L).map { animal(it, Species.Wolf, packId = 2) }
        val full = TaleSifter.sift(source(listOf(formed), wolves, listOf(Pack(2, 2_400, here)))).single()
        assertEquals(TaleKind.PackGrown, full.kind)
        assertEquals(listOf(20L), full.subjects)
        assertEquals(listOf(6), full.numbers)
    }

    @Test
    fun aComebackJoinsTheCrashToTheBoomAfterIt() {
        val rabbit = Species.Rabbit.canonicalId
        val events = listOf(
            event(1, 600, WorldEventKind.Crash, subject = 5, detail = rabbit),
            event(2, 1_800, WorldEventKind.Boom, subject = 24, detail = rabbit),
            event(3, 2_400, WorldEventKind.Boom, subject = 12, detail = Species.Deer.canonicalId),
            event(4, 3_000, WorldEventKind.Boom, subject = 50, detail = rabbit),
            event(5, 3_600, WorldEventKind.Crash, subject = 33, detail = rabbit),
            event(6, 4_200, WorldEventKind.Boom, subject = 34, detail = rabbit),
        )
        val tale = TaleSifter.sift(source(events)).single()
        assertEquals("comeback:1", tale.key, "one per crash, at the first boom after it; 33 to 34 is no comeback")
        assertEquals(TaleKind.Comeback, tale.kind)
        assertEquals(Species.Rabbit, tale.species)
        assertEquals(listOf(5, 24), tale.numbers)
        assertEquals(
            listOf(EventRef(1, 600, WorldEventKind.Crash), EventRef(2, 1_800, WorldEventKind.Boom)),
            tale.causes,
        )
    }

    @Test
    fun foundersAndLongLivesAreTold() {
        val founder = animal(1, Species.Rabbit, origin = Origin.Placed, litters = 2)
        val born = animal(2, Species.Rabbit, origin = Origin.Born, litters = 4)
        val old = WildlifeEvent(4_000, 11, Species.Deer, WildlifeMilestone.OldAge, here)
        val stranger = WildlifeEvent(4_100, 12, Species.Rabbit, WildlifeMilestone.OldAge, here)
        val met = event(1, 900, WorldEventKind.FirstLitter, subject = 11)
        val tales = TaleSifter.sift(
            source(listOf(met), listOf(founder, born), milestones = listOf(old, stranger)),
        )
        assertEquals(setOf(TaleKind.FoundersLegacy, TaleKind.LongLife), tales.map { it.kind }.toSet())
        assertEquals(listOf(1L), tales.first { it.kind == TaleKind.FoundersLegacy }.subjects)
        assertEquals(listOf(11L), tales.first { it.kind == TaleKind.LongLife }.subjects, "only an animal already met")
    }

    @Test
    fun talesAreRankedAndRetoldKindsGiveWay() {
        val events = listOf(
            event(1, 100, WorldEventKind.Escaped, subject = 7, detail = 3),
            event(2, 200, WorldEventKind.Escaped, subject = 7, detail = 3),
        )
        val animals = listOf(animal(3, Species.Wolf, kills = 5), animal(9, Species.Fox))
        val milestones = listOf(WildlifeEvent(50, 10, Species.Fox, WildlifeMilestone.Caught, here))
        val moment = source(events, animals, milestones = milestones)
        assertEquals(
            listOf(TaleKind.LastOfKind, TaleKind.RepeatEscape, TaleKind.SeasonedHunter),
            TaleSifter.sift(moment).map { it.kind },
        )
        assertEquals(
            listOf(TaleKind.RepeatEscape, TaleKind.SeasonedHunter, TaleKind.LastOfKind),
            TaleSifter.sift(moment, told = mapOf(TaleKind.LastOfKind to 3)).map { it.kind },
        )
        assertEquals(TaleSifter.sift(moment), TaleSifter.sift(moment), "the same moment tells the same tales")
    }
}
