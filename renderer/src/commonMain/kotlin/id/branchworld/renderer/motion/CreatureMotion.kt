package id.branchworld.renderer.motion

import id.branchworld.renderer.creature.CritterLook
import id.branchworld.renderer.creature.Gait
import id.branchworld.renderer.geometry.CELL_SIZE
import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.cellPosition
import id.branchworld.renderer.geometry.heightAt
import id.branchworld.simulation.core.CreatureHeading
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.life.Sex
import id.branchworld.simulation.projection.CreaturePose
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.projection.WorldRenderProjection
import id.branchworld.simulation.terrain.TerrainMap

/**
 * How one drawn creature moves between simulated cells: it glides at the pace the rules give it, turns toward where it
 * walks, leans into what it is doing and steps in a matching gait at a matching speed. Cosmetic only, and shared by
 * every renderer backend so animals move the same everywhere. [look] is what the shared rig poses the body from.
 */
internal class CreatureMotion(val species: Species, private val terrain: TerrainMap) {
    /** The legs' gait for the current action. */
    var gait = Gait.Stand
        private set

    /** Gait cycles so far. */
    var gaitPhase = 0f
        private set

    /** How far into its stride the animal is: eases to 1 while it crosses ground and back to 0 when it stops. */
    var stride = 0f
        private set

    /** Seconds this body has been shown, for breathing and blinks. */
    var clock = 0f
        private set
    private var action = CreatureAction.Idle
    private var seed = 0
    private var male = false
    private var juvenile = false
    private var sheltering = false
    private var still = false
    var x = 0f
        private set
    var y = 0f
        private set
    var z = 0f
        private set

    /** Degrees about the vertical axis. */
    var yaw = 0f
        private set

    /** Degrees about the creature's own sideways axis. */
    var lean = 0f
        private set
    var scale = 1f
        private set
    private var targetX = 0f
    private var targetZ = 0f
    private var targetYaw = 0f

    /** Cells per tick on the current gait. */
    private var pace = 0.5f
    private var clipRate = 0.5f
    private var held = false
    private var drop = 0f
    private var placed = false

    fun shown() = Point3(x, terrain.heightAt(x, z), z)

    fun retarget(
        tick: Long,
        pose: CreaturePose,
        interpolate: Boolean,
        reducedMotion: Boolean,
        nearVillage: Float,
        dropIn: Boolean,
    ) {
        val position = pose.ground
        val next = cellPosition(position.x, position.z, position.elevationTwice)
        targetX = next.x
        targetZ = next.z
        targetYaw = headingYaw(pose.heading)
        // A jump of more than a few cells is a seek or a new history, never a walk.
        val far = kotlin.math.hypot(targetX - x, targetZ - z) > CELL_SIZE * 3.5f
        if (!interpolate || !placed || far) {
            x = targetX
            z = targetZ
            yaw = targetYaw
            placed = true
        }
        if (dropIn) drop = DROP_SECONDS
        val holdingRefuge = pose.action == CreatureAction.Fleeing && pose.ground == pose.destination
        val watchingRefuge = pose.action == CreatureAction.Stalking && pose.ground == pose.destination
        gait = gaitFor(pose.action, holdingRefuge, watchingRefuge)
        clipRate = clipRateFor(pose.action, species)
        action = pose.action
        seed = (pose.id xor (pose.id ushr 29)).toInt() and 0x7fffffff
        male = pose.life?.sex == Sex.Male
        juvenile = pose.juvenile
        sheltering = holdingRefuge || watchingRefuge
        still = reducedMotion
        pace = paceFor(pose, species)
        scale = bodyScale(species) * if (pose.intent != null) WILDLIFE_BODY_SCALE else 1f
        if (pose.juvenile) scale *= 0.73f
        // In a living world the animals are the subject: drawn a size up so they read across the island.
        if (pose.life != null) scale *= LIVING_BODY_SCALE
        scale *= nearVillage
        lean = leanFor(pose.action)
        held = reducedMotion || gait == Gait.Stand
        if (held) {
            gaitPhase = 0f
        } else if (!interpolate) {
            gaitPhase = ((tick * 0.05 * clipRate / cycleSeconds() + (pose.id % 13L) * 0.071) % 1.0).toFloat()
        }
        animate(0f, 0f, reducedMotion)
    }

    /** Glides toward the simulated cell at the creature's own pace, so a step lasts as long as the rules say it does. */
    fun animate(dt: Float, tickRate: Float, reducedMotion: Boolean) {
        val dx = targetX - x
        val dz = targetZ - z
        val distance = kotlin.math.hypot(dx, dz)
        if (distance > 0.0005f) {
            // Catch up a little faster when behind, so batched fast-forward never leaves a creature trailing.
            val speed = pace * CELL_SIZE * tickRate * (1f + (distance / CELL_SIZE - 1f).coerceAtLeast(0f) * 0.8f)
            val travel = minOf(distance, speed * dt)
            x += dx / distance * travel
            z += dz / distance * travel
            if (distance > CELL_SIZE * 0.15f) targetYaw = kotlin.math.atan2(dx, dz) * RADIANS_TO_DEGREES
        }
        val turn = ((targetYaw - yaw + 540f) % 360f) - 180f
        yaw = if (reducedMotion) targetYaw else yaw + turn * (dt * 9f).coerceAtMost(1f)
        var lift = 0f
        if (drop > 0f) {
            drop = (drop - dt).coerceAtLeast(0f)
            val t = 1f - drop / DROP_SECONDS
            // A short fall and a settle, like a toy set down on the table.
            lift = (1f - t) * (1f - t) * 0.45f - kotlin.math.sin(t * 3.1415927f) * 0.03f * (1f - t)
        }
        y = terrain.heightAt(x, z) + lift
        val moving = !held && distance > CELL_SIZE * 0.05f && tickRate > 0f
        stride = if (reducedMotion) 0f else stride + ((if (moving) 1f else 0f) - stride) * (dt * 7f).coerceAtMost(1f)
        clock += dt
        if (!held) {
            gaitPhase = (gaitPhase + dt * clipRate * (tickRate / 20f).coerceIn(0f, 2.5f) / cycleSeconds()) % 1f
        }
    }

    /** What the shared rig poses this body from. */
    fun look() = CritterLook(action, gait, gaitPhase, stride, clock, seed, male, juvenile, still, sheltering)

    /** Seconds per gait cycle: rabbits hop a little slower than a trot. */
    private fun cycleSeconds() = when (gait) {
        Gait.Run -> 0.34f
        Gait.Walk -> if (species == Species.Rabbit) 0.46f else 0.5f
        Gait.Stand -> 1f
    }
}

/**
 * Tracks the displayed tick and how fast ticks arrive, and decides when a new projection continues the last one
 * smoothly. Cosmetic only; shared so every backend paces its animals the same way.
 */
internal class CreaturePacing {
    private var displayedTick: Long? = null
    private var displayedBranch: Int? = null
    private var previousReducedMotion = false
    private var lastTickAt: Long? = null

    /** Simulated ticks per wall second, measured from the projections as they arrive. */
    var tickRate = 20f
        private set
    private var stillFor = 0f

    /**
     * Called every frame at [nanos] with the frame's [dt] in seconds. Returns null when [world] is the projection already
     * shown, or whether a fresh projection continues the last one smoothly.
     */
    fun frame(world: WorldRenderProjection, reducedMotion: Boolean, nanos: Long, dt: Float): Boolean? {
        val fresh =
            displayedTick != world.tick || displayedBranch != world.branchId || previousReducedMotion != reducedMotion
        if (!fresh) {
            stillFor += dt
            return null
        }
        val previousTick = displayedTick
        val sameHistory = world.interpolateCreatures && displayedBranch == world.branchId
        val continuous = !reducedMotion && !previousReducedMotion && sameHistory &&
            previousTick != null && world.tick - previousTick in 1..16
        if (continuous) {
            val wall = (lastTickAt?.let { (nanos - it) / 1_000L } ?: 50_000L).coerceAtLeast(1_000L) / 1_000_000f
            val measured = (world.tick - checkNotNull(previousTick)) / wall
            tickRate += (measured.coerceIn(2f, 200f) - tickRate) * 0.35f
        }
        lastTickAt = nanos
        stillFor = 0f
        displayedTick = world.tick
        displayedBranch = world.branchId
        previousReducedMotion = reducedMotion
        return continuous
    }

    /** Paused: creatures finish the step they were on, then stand. */
    val rate get() = if (stillFor > 0.25f) 0f else tickRate
}

internal fun headingYaw(heading: CreatureHeading) = when (heading) {
    CreatureHeading.PositiveZ -> 0f
    CreatureHeading.PositiveX -> 90f
    CreatureHeading.NegativeZ -> 180f
    CreatureHeading.NegativeX -> -90f
    CreatureHeading.PositiveXPositiveZ -> 45f
    CreatureHeading.NegativeXPositiveZ -> -45f
    CreatureHeading.PositiveXNegativeZ -> 135f
    CreatureHeading.NegativeXNegativeZ -> -135f
}

private const val DROP_SECONDS = 0.42f
private const val LIVING_BODY_SCALE = 1.35f
private const val RADIANS_TO_DEGREES = 57.29578f

internal const val WILDLIFE_BODY_SCALE = 0.76f
private const val VILLAGE_WILDLIFE_SCALE = 0.58f

/** Settlement structures and centres; wildlife eases down beside them so a village keeps its scale. */
internal fun villageGround(world: WorldRenderProjection): List<GroundPoint> =
    world.settlements.orEmpty().flatMap { site ->
        site.village?.let { it.structures.map { structure -> structure.ground } + it.center } ?: site.homes
    }

/** 1 away from settlements, easing to [VILLAGE_WILDLIFE_SCALE] within about a cell and a half of a structure. */
internal fun villageScale(pose: CreaturePose, village: List<GroundPoint>): Float {
    if (village.isEmpty()) return 1f
    val nearest = village.minOf {
        kotlin.math.hypot((it.x - pose.ground.x).toFloat(), (it.z - pose.ground.z).toFloat())
    }
    val t = ((nearest - 1.5f) / 3f).coerceIn(0f, 1f)
    return VILLAGE_WILDLIFE_SCALE + (1f - VILLAGE_WILDLIFE_SCALE) * t * t * (3f - 2f * t)
}

/** The gait for an [action]; an animal holding or watching from its refuge stands still. */
private fun gaitFor(action: CreatureAction, holdingRefuge: Boolean, watchingRefuge: Boolean) = when (action) {
    CreatureAction.Walking -> Gait.Walk
    CreatureAction.Stalking -> if (watchingRefuge) Gait.Stand else Gait.Walk
    CreatureAction.Fleeing -> if (holdingRefuge) Gait.Stand else Gait.Run
    CreatureAction.Chasing -> Gait.Run
    else -> Gait.Stand
}

private fun clipRateFor(action: CreatureAction, species: Species) = when (action) {
    CreatureAction.Walking -> if (species == Species.Rabbit) 1.22f else 0.87f
    CreatureAction.Fleeing -> 1.28f
    CreatureAction.Chasing -> 1.12f
    CreatureAction.Stalking -> 0.64f
    CreatureAction.Eating -> 0.73f
    CreatureAction.Digging -> 1.4f
    CreatureAction.Howling, CreatureAction.Alert -> 0.30f
    else -> 0.50f
}

/** How fast the animal crosses ground, from the rules' own pace when it has one. */
private fun paceFor(pose: CreaturePose, species: Species) = (
    pose.life?.pace?.takeIf { it > 0 }?.let { it / 100f } ?: when (pose.action) {
        CreatureAction.Fleeing, CreatureAction.Chasing -> 1f
        CreatureAction.Stalking -> 0.33f
        else -> if (species == Species.Rabbit) 0.5f else 0.34f
    }
    ).coerceAtLeast(0.2f)

/** Sizes rank as the animals do: deer stand tallest, then wolves, foxes and rabbits. */
private fun bodyScale(species: Species) = when (species) {
    Species.Rabbit -> 0.182f
    Species.Deer -> 0.290f
    Species.Fox -> 0.196f
    Species.Wolf -> 0.255f
}

/** The whole body's tilt; the rig bends heads, legs and backs itself, so only a stalk leans the body. */
private fun leanFor(action: CreatureAction) = when (action) {
    CreatureAction.Stalking -> 4f
    else -> 0f
}
