package id.branchworld.game.domain.onboarding

import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.projection.CameraInput
import id.branchworld.simulation.projection.CameraTravel
import id.branchworld.simulation.projection.PlaceTool
import id.branchworld.simulation.projection.ThoughtKind

/** The creature the player has picked with Look, as the tour sees it. */
internal data class PickedCreature(
    val id: Long,
    val species: Species,
    val thought: ThoughtKind?,
    val x: Int,
    val z: Int,
)

/**
 * One moment of an open living world as the first-world tour sees it, read from real state: the render projection,
 * the clock, the timeline, the camera the player moved by hand and what the interface shows. The tour reads these and
 * nothing else, and never writes to the world.
 */
internal data class WorldTourFacts(
    val slot: String,
    /** The world is on screen and free to judge: no menu, photo mode, comparison or seek covers it. */
    val ready: Boolean = true,
    val tick: Long = 0,
    val camera: CameraTravel = CameraTravel(),
    val tool: PlaceTool = PlaceTool.Rabbit,
    /** Living animals the player set down by hand ([id.branchworld.simulation.projection.CreatureLifePose.setDown]). */
    val placedRabbits: Int = 0,
    val placedWolves: Int = 0,
    val rabbits: Int = 0,
    val wolves: Int = 0,
    /** Trees and meadows the player planted that still stand. */
    val planted: Int = 0,
    val picked: PickedCreature? = null,
    val following: Boolean = false,
    val playing: Boolean = false,
    /** The clock's speed multiplier: 1, 2, 4 or 8. */
    val speed: Int = 1,
    /** Rabbits that are alarmed by, fleeing or hiding from a predator right now. */
    val frightenedRabbits: Int = 0,
    /** The id of the newest hunt, escape or pack moment in the world's chronicle, or 0. */
    val newestEncounter: Long = 0,
    val momentsOpen: Boolean = false,
    val timelineOpen: Boolean = false,
    val viewingPast: Boolean = false,
    val branches: Int = 1,
)

/**
 * The pieces of the interface the tour can point at. The interface reports where each one is drawn. [Dock] and
 * [NameBoard] are never lit: the tour's notes are placed beside them so they never cover the player's controls.
 */
internal enum class TourTarget {
    Rabbit,
    Wolf,
    Tree,
    Look,
    Play,
    Speed,
    Follow,
    Moments,
    Timeline,
    Scrubber,
    Fork,
    Dock,
    NameBoard,
}

/** How a step asks the player to move the camera, drawn as a small animated gesture. */
internal enum class Gesture { Turn, Zoom, Slide }

/** The words a coach note says, chosen from the step and what the player is doing right now. */
internal enum class TourLine {
    Welcome,
    LookTurn,
    LookZoom,
    LookSlide,
    RabbitChoose,
    RabbitPlace,
    RabbitOneMore,
    MeetChoose,
    MeetTap,
    MindFollow,
    MindWatch,
    MindPlay,
    PlantChoose,
    PlantPlace,
    WolfChoose,
    WolfPlace,
    WolfPlay,
    WolfSpeed,
    Watch,
    Moments,
    RewindOpen,
    RewindDrag,
    BranchOpen,
    BranchRewind,
    Branch,
}

/**
 * What the interface should show for the tour right now: which line, which piece to light (null for the island
 * itself), whether to dim around it, which gesture to draw, and which of the step's parts are done.
 */
internal data class TourCue(
    val line: TourLine,
    val target: TourTarget? = null,
    val dim: Boolean = false,
    val gesture: Gesture? = null,
    val input: CameraInput? = null,
    /** The parts of a multi-part step, each with whether it is done, for the ticking pegs. */
    val checklist: List<Pair<String, Boolean>> = emptyList(),
)

/**
 * BranchWorld's first-world tour: welcome, look around, set down rabbits, meet one, see it decide for itself, plant
 * cover, bring a wolf and speed time, watch what follows, read what happened, rewind, and another history. Players
 * can try the activities or read each note and move on.
 */
internal object FirstWorldTour {
    const val WELCOME = "welcome"
    const val LOOK = "look"
    const val RABBITS = "rabbits"
    const val MEET = "meet"
    const val MIND = "mind"
    const val PLANT = "plant"
    const val WOLF = "wolf"
    const val WATCH = "watch"
    const val MOMENTS = "moments"
    const val REWIND = "rewind"
    const val BRANCH = "branch"

    /** Parts answered by the player directly rather than read from the world. */
    const val ACCEPTED = "accepted"

    // How much looking around counts as having learned it.
    const val TURN_ENOUGH = 0.6f
    const val ZOOM_ENOUGH = 0.25f
    const val SLIDE_ENOUGH = 0.12f

    /** Rabbits the player sets down in the rabbit step: two can start a family. */
    const val RABBITS_TO_PLACE = 2

    /** Ticks (one second is 20 at 1×) the player watches a creature before its own choices count as seen. */
    const val WATCH_TICKS = 40L

    /** Watching a different animal than the one picked when the step began: long enough to see it act. */
    const val WATCH_OTHER_TICKS = 120L

    private const val SCALE = 1000f
    private const val VISITED_PAST = "visitedPast"

    private fun Float.stored() = (this * SCALE).toLong()

    /** Travel since the step began. A new session starts its count from zero, so a smaller total means a restart. */
    private fun travelled(now: Float, progress: TourProgress, key: String): Float {
        val base = progress.base(key) / SCALE
        return if (now + 1e-3f >= base) now - base else now
    }

    private fun turned(f: WorldTourFacts, p: TourProgress) = travelled(f.camera.orbit, p, "orbit") >= TURN_ENOUGH
    private fun zoomed(f: WorldTourFacts, p: TourProgress) = travelled(f.camera.zoom, p, "zoom") >= ZOOM_ENOUGH
    private fun slid(f: WorldTourFacts, p: TourProgress) = travelled(f.camera.pan, p, "pan") >= SLIDE_ENOUGH

    val steps: List<TourStep<WorldTourFacts>> = listOf(
        TourStep(WELCOME, listOf(TourPart(ACCEPTED))),
        TourStep(
            LOOK,
            listOf(
                TourPart("turn") { f, p -> turned(f, p) },
                TourPart("zoom") { f, p -> zoomed(f, p) },
                TourPart("slide") { f, p -> slid(f, p) },
            ),
            measure = {
                mapOf(
                    "orbit" to it.camera.orbit.stored(),
                    "zoom" to it.camera.zoom.stored(),
                    "pan" to it.camera.pan.stored(),
                )
            },
        ),
        TourStep(
            RABBITS,
            listOf(
                TourPart("placed") { f, p -> f.placedRabbits >= p.base("rabbits") + RABBITS_TO_PLACE },
            ),
            measure = { mapOf("rabbits" to it.placedRabbits.toLong()) },
        ),
        TourStep(
            MEET,
            listOf(
                TourPart("picked") { f, _ -> f.picked?.species == Species.Rabbit },
            ),
        ),
        TourStep(
            MIND,
            listOf(
                TourPart("follow") { f, _ -> f.following && f.picked != null },
                TourPart("watched") { f, p -> watched(f, p) },
            ),
            measure = { f ->
                buildMap {
                    put("tick", f.tick)
                    f.picked?.let { picked ->
                        put("id", picked.id)
                        put("thought", picked.thought?.ordinal?.toLong() ?: -1)
                        put("x", picked.x.toLong())
                        put("z", picked.z.toLong())
                    }
                }
            },
        ),
        TourStep(
            PLANT,
            listOf(
                TourPart("planted") { f, p -> f.planted > p.base("planted") },
            ),
            measure = { mapOf("planted" to it.planted.toLong()) },
        ),
        TourStep(
            WOLF,
            listOf(
                TourPart("placed") { f, p -> f.placedWolves > p.base("wolves") },
                TourPart("faster") { f, _ -> f.speed >= 2 && f.playing },
            ),
            measure = { mapOf("wolves" to it.placedWolves.toLong()) },
        ),
        TourStep(
            WATCH,
            listOf(
                TourPart("seen") { f, p ->
                    val rabbitsGone = p.base("rabbits", 1) > 0 && f.rabbits == 0
                    val wolvesGone = p.base("wolves", 1) > 0 && f.wolves == 0
                    f.frightenedRabbits > 0 || f.newestEncounter > p.base("encounter") || rabbitsGone || wolvesGone
                },
            ),
            measure = {
                mapOf(
                    "encounter" to it.newestEncounter,
                    "rabbits" to it.rabbits.toLong(),
                    "wolves" to it.wolves.toLong(),
                )
            },
        ),
        TourStep(MOMENTS, listOf(TourPart("opened") { f, _ -> f.momentsOpen })),
        TourStep(
            REWIND,
            listOf(
                TourPart("opened") { f, _ -> f.timelineOpen || f.viewingPast },
                TourPart("past") { f, _ -> f.viewingPast },
            ),
        ),
        TourStep(
            BRANCH,
            listOf(
                TourPart(VISITED_PAST) { f, p ->
                    val startedInPast = p.base(VISITED_PAST, 1) == 1L
                    (f.viewingPast && f.timelineOpen) || startedInPast || f.branches > p.base("branches", 1)
                },
                TourPart("chosen") { f, p ->
                    val leftHistory = p.marked(VISITED_PAST) && (!f.viewingPast || !f.timelineOpen)
                    f.branches > p.base("branches", 1) || leftHistory
                },
            ),
            measure = {
                val visitedPast = if (it.viewingPast && it.timelineOpen) 1L else 0L
                mapOf("branches" to it.branches.toLong(), VISITED_PAST to visitedPast)
            },
        ),
    )

    /** The animal the player follows has acted on its own: its thought changed, or it moved, after a moment of watching. */
    private fun watched(f: WorldTourFacts, p: TourProgress): Boolean {
        val picked = f.picked ?: return false
        if (!f.following) return false
        val elapsed = f.tick - p.base("tick", f.tick)
        if (picked.id != p.base("id", -1)) return elapsed >= WATCH_OTHER_TICKS
        if (elapsed < WATCH_TICKS) return false
        val thoughtChanged = (picked.thought?.ordinal?.toLong() ?: -1) != p.base("thought", -1)
        val moved =
            kotlin.math.abs(picked.x - p.base("x").toInt()) + kotlin.math.abs(picked.z - p.base("z").toInt()) >= 2
        return thoughtChanged || moved
    }

    val machine = TourMachine(steps) { it.ready }

    /** What to show for [progress] given [facts]; null when the tour is not running. */
    fun cue(progress: TourProgress, facts: WorldTourFacts): TourCue? {
        if (!progress.active) return null
        return when (progress.step) {
            WELCOME -> TourCue(TourLine.Welcome)

            LOOK -> {
                val turn = progress.marked("turn")
                val zoom = progress.marked("zoom")
                val slide = progress.marked("slide")
                val (line, gesture) = when {
                    !turn -> TourLine.LookTurn to Gesture.Turn
                    !zoom -> TourLine.LookZoom to Gesture.Zoom
                    else -> TourLine.LookSlide to Gesture.Slide
                }
                TourCue(
                    line,
                    gesture = gesture,
                    input = facts.camera.input,
                    checklist = listOf("turn" to turn, "zoom" to zoom, "slide" to slide),
                )
            }

            RABBITS -> when {
                facts.tool != PlaceTool.Rabbit -> TourCue(TourLine.RabbitChoose, TourTarget.Rabbit, dim = true)
                facts.placedRabbits > progress.base("rabbits") -> TourCue(TourLine.RabbitOneMore)
                else -> TourCue(TourLine.RabbitPlace)
            }

            MEET -> if (facts.tool != PlaceTool.Inspect) {
                TourCue(TourLine.MeetChoose, TourTarget.Look, dim = true)
            } else {
                TourCue(TourLine.MeetTap)
            }

            MIND -> when {
                facts.picked == null -> if (facts.tool != PlaceTool.Inspect) {
                    TourCue(TourLine.MeetChoose, TourTarget.Look, dim = true)
                } else {
                    TourCue(TourLine.MeetTap)
                }

                !facts.following -> TourCue(TourLine.MindFollow, TourTarget.Follow, dim = true)

                !facts.playing -> TourCue(TourLine.MindPlay, TourTarget.Play, dim = true)

                else -> TourCue(TourLine.MindWatch)
            }

            PLANT -> if (facts.tool != PlaceTool.Tree && facts.tool != PlaceTool.Meadow) {
                TourCue(TourLine.PlantChoose, TourTarget.Tree, dim = true)
            } else {
                TourCue(TourLine.PlantPlace)
            }

            WOLF -> {
                val placed = progress.marked("placed")
                val faster = progress.marked("faster")
                val checklist = listOf("placed" to placed, "faster" to faster)
                when {
                    !placed && facts.tool != PlaceTool.Wolf -> TourCue(
                        TourLine.WolfChoose,
                        TourTarget.Wolf,
                        dim = true,
                        checklist = checklist,
                    )

                    !placed -> TourCue(TourLine.WolfPlace, checklist = checklist)

                    !facts.playing -> TourCue(TourLine.WolfPlay, TourTarget.Play, dim = true, checklist = checklist)

                    else -> TourCue(TourLine.WolfSpeed, TourTarget.Speed, dim = true, checklist = checklist)
                }
            }

            WATCH -> TourCue(TourLine.Watch)

            MOMENTS -> TourCue(TourLine.Moments, TourTarget.Moments, dim = true)

            REWIND -> if (!facts.timelineOpen) {
                TourCue(TourLine.RewindOpen, TourTarget.Timeline, dim = true)
            } else {
                TourCue(TourLine.RewindDrag, TourTarget.Scrubber, dim = false)
            }

            BRANCH -> when {
                !facts.timelineOpen -> TourCue(TourLine.BranchOpen, TourTarget.Timeline, dim = true)
                !facts.viewingPast -> TourCue(TourLine.BranchRewind, TourTarget.Scrubber)
                else -> TourCue(TourLine.Branch, TourTarget.Fork)
            }

            else -> null
        }
    }

    /** Begins the tour in [slot] when this player has never seen it; otherwise leaves it as it is. */
    fun begin(progress: TourProgress, facts: WorldTourFacts): TourProgress = when (progress.status) {
        TourStatus.NotStarted -> machine.start(facts.slot, facts)
        else -> progress
    }

    /** Shows the tour again from the start, in the world now open. */
    fun replay(facts: WorldTourFacts): TourProgress = machine.start(facts.slot, facts)

    /** The player chose to look around with the tour. */
    fun accept(progress: TourProgress, facts: WorldTourFacts) = machine.mark(progress, ACCEPTED, facts)

    fun skip(progress: TourProgress) = machine.skip(progress)

    /** The welcome has its own choice. A stale click in another world leaves progress alone. */
    fun next(progress: TourProgress, facts: WorldTourFacts): TourProgress =
        if (progress.step == WELCOME || progress.slot != facts.slot) progress else machine.next(progress, facts)

    /**
     * Moves on with whatever the world now shows. A tour begun in another world follows the player into this one,
     * measuring its step afresh here, so nothing done elsewhere counts twice.
     */
    fun advance(progress: TourProgress, facts: WorldTourFacts): TourProgress {
        if (!progress.active) return progress
        val here = if (progress.slot != facts.slot) machine.moveTo(progress, facts.slot, facts) else progress
        return machine.advance(here, facts)
    }

    /** The number of the current step among the steps after the welcome, from 1, and how many there are. */
    fun position(progress: TourProgress): Pair<Int, Int> = machine.index(progress).coerceAtLeast(1) to steps.size - 1

    /**
     * A profile from before the tour existed, of a player who already made worlds, is offered the tour rather than
     * having it start in the middle of their world.
     */
    fun settle(progress: TourProgress, hasWorlds: Boolean): TourProgress =
        if (progress.status == TourStatus.NotStarted && hasWorlds) {
            progress.copy(status = TourStatus.Offered)
        } else {
            progress
        }
}
