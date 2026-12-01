package id.branchworld.game.domain.onboarding

import id.branchworld.game.data.PlayerProfile
import id.branchworld.game.data.PlayerProfileCodec
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.CameraInput
import id.branchworld.simulation.projection.CameraTravel
import id.branchworld.simulation.projection.PlaceTool
import id.branchworld.simulation.projection.ThoughtKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FirstWorldTourTest {
    private val tour = FirstWorldTour
    private val world = WorldTourFacts(slot = "world-1.json")

    private fun begun(facts: WorldTourFacts = world) = tour.begin(TourProgress(), facts)

    @Test
    fun aNewPlayerBeginsAtTheWelcomeInTheirWorld() {
        val progress = begun()
        assertEquals(TourStatus.Active, progress.status)
        assertEquals(FirstWorldTour.WELCOME, progress.step)
        assertEquals("world-1.json", progress.slot)
        assertEquals(TourLine.Welcome, tour.cue(progress, world)?.line)
    }

    @Test
    fun theWelcomeWaitsForTheirAnswerNotForTime() {
        var progress = begun()
        progress = tour.advance(progress, world.copy(tick = 10_000, camera = CameraTravel(5f, 5f, 5f)))
        assertEquals(FirstWorldTour.WELCOME, progress.step)
        progress = tour.accept(progress, world)
        assertEquals(FirstWorldTour.LOOK, progress.step)
    }

    @Test
    fun everyNoteCanBeReadWithNextInAnEmptyWorld() {
        val welcome = begun()
        assertEquals(welcome, tour.next(welcome, world))
        var progress = tour.accept(welcome, world)
        for ((index, step) in tour.steps.drop(1).withIndex()) {
            assertEquals(step.id, progress.step)
            assertEquals((index + 1) to 10, tour.position(progress))
            assertEquals(progress, tour.advance(progress, world))
            progress = tour.next(progress, world)
        }
        assertEquals(TourStatus.Completed, progress.status)
        assertNull(tour.cue(progress, world))
        assertEquals(progress, tour.next(progress, world))
    }

    @Test
    fun nextMeasuresTheNewStepAndItsProgressSurvivesAProfileReload() {
        val facts = world.copy(placedRabbits = 5, rabbits = 5, camera = CameraTravel(zoom = 0.3f))
        val looked = tour.advance(tour.accept(begun(), world), facts)
        assertTrue(looked.marked("zoom"))
        assertEquals(looked, tour.next(looked, facts.copy(ready = false)))
        assertEquals(looked, tour.next(looked, facts.copy(slot = "world-2.json")))
        val next = tour.next(looked, facts)
        assertEquals(FirstWorldTour.RABBITS, next.step)
        assertTrue(next.marks.isEmpty())
        val saved = PlayerProfileCodec.encode(PlayerProfile(onboarding = next))
        val restored = checkNotNull(PlayerProfileCodec.decode(saved)).onboarding
        assertEquals(next, restored)
        assertEquals(next, tour.advance(restored, facts.copy(placedRabbits = 6)))
        assertEquals(FirstWorldTour.MEET, tour.advance(restored, facts.copy(placedRabbits = 7)).step)
    }

    @Test
    fun anotherHistoryWaitsUntilThePlayerVisitsThePastOrBranches() {
        var progress = tour.accept(begun(), world)
        repeat(9) { progress = tour.next(progress, world) }
        assertEquals(FirstWorldTour.BRANCH, progress.step)
        assertEquals(TourTarget.Timeline, tour.cue(progress, world)?.target)
        val timeline = world.copy(timelineOpen = true)
        assertEquals(TourTarget.Scrubber, tour.cue(progress, timeline)?.target)
        assertEquals(TourStatus.Active, tour.advance(progress, timeline).status)
        val past = timeline.copy(viewingPast = true)
        val visited = tour.advance(progress, past)
        assertEquals(TourTarget.Fork, tour.cue(visited, past)?.target)
        assertEquals(TourStatus.Completed, tour.advance(visited, timeline).status)
        assertEquals(TourStatus.Completed, tour.advance(progress, world.copy(branches = 2)).status)
    }

    @Test
    fun theWholeTourIsFinishedOnlyByWhatThePlayerAndTheWorldDo() {
        var facts = world
        var progress = tour.accept(begun(facts), facts)

        // Looking around: each part ticks on its own, in any order.
        facts = facts.copy(camera = CameraTravel(zoom = 0.3f, input = CameraInput.Touch))
        progress = tour.advance(progress, facts)
        assertTrue(progress.marked("zoom"))
        assertEquals(FirstWorldTour.LOOK, progress.step)
        assertEquals(TourLine.LookTurn, tour.cue(progress, facts)?.line)
        assertEquals(CameraInput.Touch, tour.cue(progress, facts)?.input)
        facts = facts.copy(camera = facts.camera.copy(orbit = 0.7f, pan = 0.2f))
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.RABBITS, progress.step)

        // Rabbits: the Rabbit peg is lit until it is chosen, and one rabbit is not yet a pair.
        assertEquals(TourTarget.Rabbit, tour.cue(progress, facts.copy(tool = PlaceTool.Wolf))?.target)
        facts = facts.copy(placedRabbits = 1, rabbits = 1)
        progress = tour.advance(progress, facts)
        assertEquals(TourLine.RabbitOneMore, tour.cue(progress, facts)?.line)
        facts = facts.copy(placedRabbits = 2, rabbits = 2)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.MEET, progress.step)

        // Meet one: picking a rabbit with Look.
        assertEquals(TourTarget.Look, tour.cue(progress, facts)?.target)
        val rabbit = PickedCreature(7, Species.Rabbit, ThoughtKind.Grazing, 10, 10)
        facts = facts.copy(tool = PlaceTool.Inspect, picked = rabbit, tick = 100)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.MIND, progress.step)

        // Its own mind: following, and then seeing it change what it does on its own.
        assertEquals(TourTarget.Follow, tour.cue(progress, facts)?.target)
        facts = facts.copy(following = true, playing = true, tick = 110)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.MIND, progress.step)
        facts = facts.copy(tick = 200, picked = rabbit.copy(thought = ThoughtKind.Digging))
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.PLANT, progress.step)

        // Plant: a tree that really stands.
        facts = facts.copy(tool = PlaceTool.Tree, planted = 1)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.WOLF, progress.step)

        // Wolf, then time faster.
        facts = facts.copy(tool = PlaceTool.Wolf, placedWolves = 1, wolves = 1)
        progress = tour.advance(progress, facts)
        assertEquals(TourTarget.Speed, tour.cue(progress, facts)?.target)
        facts = facts.copy(speed = 4)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.WATCH, progress.step)

        // Watch: a rabbit really takes fright.
        facts = facts.copy(tick = 900)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.WATCH, progress.step)
        facts = facts.copy(frightenedRabbits = 1)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.MOMENTS, progress.step)

        facts = facts.copy(momentsOpen = true)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.REWIND, progress.step)

        facts = facts.copy(momentsOpen = false, timelineOpen = true)
        progress = tour.advance(progress, facts)
        assertEquals(TourTarget.Scrubber, tour.cue(progress, facts)?.target)
        facts = facts.copy(viewingPast = true)
        progress = tour.advance(progress, facts)
        assertEquals(FirstWorldTour.BRANCH, progress.step)

        facts = facts.copy(branches = 2)
        progress = tour.advance(progress, facts)
        assertEquals(TourStatus.Completed, progress.status)
        assertNull(tour.cue(progress, facts))
    }

    @Test
    fun animalsAlreadyOnTheIslandDoNotCountAsTheirs() {
        var progress = tour.accept(begun(), world)
        val looked = world.copy(camera = CameraTravel(1f, 1f, 1f))
        progress = tour.advance(progress, looked)
        assertEquals(FirstWorldTour.RABBITS, progress.step)
        // A Wild start's rabbits are not set down by the player; two placed earlier in this world are the baseline.
        val already = looked.copy(rabbits = 14, placedRabbits = 2)
        progress = tour.machine.moveTo(progress, world.slot, already)
        progress = tour.advance(progress, already)
        assertEquals(FirstWorldTour.RABBITS, progress.step)
        progress = tour.advance(progress, already.copy(placedRabbits = 4, rabbits = 16))
        assertEquals(FirstWorldTour.MEET, progress.step)
    }

    @Test
    fun aStepWhoseActionHappenedBeforeARestartFinishesWithoutAskingAgain() {
        var progress = tour.accept(begun(), world)
        progress = tour.advance(progress, world.copy(camera = CameraTravel(1f, 1f, 1f)))
        assertEquals(FirstWorldTour.RABBITS, progress.step)
        // The player sets down two rabbits, and the app closes before the tour sees them.
        val saved = PlayerProfileCodec.encode(PlayerProfile(onboarding = progress))
        val restored = checkNotNull(PlayerProfileCodec.decode(saved)).onboarding
        assertEquals(progress, restored)
        val reopened = world.copy(placedRabbits = 2, rabbits = 2)
        val after = tour.advance(restored, reopened)
        assertEquals(FirstWorldTour.MEET, after.step)
    }

    @Test
    fun cameraTravelStartsAgainFromZeroAfterARestart() {
        // The player had already moved the camera a lot before the tour reached this step.
        val earlier = world.copy(camera = CameraTravel(2f, 2f, 2f))
        var progress = tour.accept(begun(earlier), earlier)
        progress = tour.advance(progress, world.copy(camera = CameraTravel(orbit = 3f, pan = 2f, zoom = 3f)))
        assertTrue(progress.marked("turn") && progress.marked("zoom"))
        assertFalse(progress.marked("slide"))
        // A new session counts from zero; earlier marks stay and a small new slide still counts from there.
        progress = tour.advance(progress, world.copy(camera = CameraTravel(pan = 0.2f)))
        assertEquals(FirstWorldTour.RABBITS, progress.step)
    }

    @Test
    fun nothingMovesWhileAMenuCoversTheWorld() {
        var progress = tour.accept(begun(), world)
        progress = tour.advance(progress, world.copy(ready = false, camera = CameraTravel(1f, 1f, 1f)))
        assertEquals(FirstWorldTour.LOOK, progress.step)
        assertTrue(progress.marks.isEmpty())
        progress = tour.advance(progress, world.copy(ready = true, camera = CameraTravel(1f, 1f, 1f)))
        assertEquals(FirstWorldTour.RABBITS, progress.step)
    }

    @Test
    fun losingThePickedAnimalFallsBackToPickingOneAgain() {
        var facts = world.copy(
            tool = PlaceTool.Inspect,
            picked = PickedCreature(3, Species.Rabbit, ThoughtKind.Grazing, 4, 4),
        )
        var progress = TourProgress(
            TourStatus.Active,
            FirstWorldTour.MIND,
            world.slot,
            FirstWorldTour.steps.first { it.id == FirstWorldTour.MIND }.measure(facts),
        )
        facts = facts.copy(picked = null, following = false)
        assertEquals(TourLine.MeetTap, tour.cue(progress, facts)?.line)
        progress = tour.advance(progress, facts.copy(tick = 500))
        assertEquals(FirstWorldTour.MIND, progress.step)
    }

    @Test
    fun skippingEndsItForGoodAndReplayingBeginsAgain() {
        val skipped = tour.skip(tour.accept(begun(), world))
        assertEquals(TourStatus.Skipped, skipped.status)
        assertNull(tour.cue(skipped, world))
        assertEquals(skipped, tour.begin(skipped, world))
        assertEquals(skipped, tour.advance(skipped, world.copy(camera = CameraTravel(9f, 9f, 9f))))
        val again = tour.replay(world.copy(slot = "world-2.json"))
        assertEquals(TourStatus.Active, again.status)
        assertEquals(FirstWorldTour.WELCOME, again.step)
        assertEquals("world-2.json", again.slot)
    }

    @Test
    fun theTourFollowsThePlayerIntoAnotherWorldWithoutCountingWhatIsThere() {
        var progress = tour.accept(begun(), world)
        progress = tour.advance(progress, world.copy(camera = CameraTravel(1f, 1f, 1f)))
        val other = WorldTourFacts(slot = "world-2.json", placedRabbits = 5, rabbits = 5)
        progress = tour.advance(progress, other)
        assertEquals("world-2.json", progress.slot)
        assertEquals(FirstWorldTour.RABBITS, progress.step)
        progress = tour.advance(progress, other.copy(placedRabbits = 7, rabbits = 7))
        assertEquals(FirstWorldTour.MEET, progress.step)
    }

    @Test
    fun aProfileFromBeforeTheTourKeepsEverythingAndOffersItOnlyToPlayersWithWorlds() {
        val older = """{"version":1,"hints":["living-hand"],"nextWorld":3}"""
        val profile = checkNotNull(PlayerProfileCodec.decode(older.encodeToByteArray()))
        assertEquals(TourStatus.NotStarted, profile.onboarding.status)
        assertEquals(3, profile.nextWorld)
        assertEquals(TourStatus.Offered, FirstWorldTour.settle(profile.onboarding, hasWorlds = true).status)
        assertEquals(TourStatus.NotStarted, FirstWorldTour.settle(profile.onboarding, hasWorlds = false).status)
        val offered = TourProgress(TourStatus.Offered)
        assertEquals(offered, tour.begin(offered, world))
    }

    @Test
    fun theWatchStepAlsoEndsWhenTheWorldAnswersAnotherWay() {
        val start = world.copy(rabbits = 3, wolves = 1, newestEncounter = 12)
        val progress = TourProgress(
            TourStatus.Active,
            FirstWorldTour.WATCH,
            world.slot,
            FirstWorldTour.steps.first { it.id == FirstWorldTour.WATCH }.measure(start),
        )
        assertEquals(FirstWorldTour.WATCH, tour.advance(progress, start).step)
        assertEquals(FirstWorldTour.MOMENTS, tour.advance(progress, start.copy(newestEncounter = 13)).step)
        assertEquals(FirstWorldTour.MOMENTS, tour.advance(progress, start.copy(wolves = 0)).step)
    }

    @Test
    fun theMachineRejectsAmbiguousTours() {
        val result = runCatching { TourMachine(listOf(TourStep<Int>("a", emptyList()), TourStep("a", emptyList()))) }
        assertTrue(result.isFailure)
        assertFalse(TourProgress().active)
    }
}
