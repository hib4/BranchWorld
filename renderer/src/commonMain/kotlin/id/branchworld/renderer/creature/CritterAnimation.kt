package id.branchworld.renderer.creature

import id.branchworld.renderer.assets.gltf.NodeTransform
import id.branchworld.renderer.geometry.Mat4
import id.branchworld.renderer.geometry.turnQuaternion
import id.branchworld.simulation.ecology.CreatureAction
import id.branchworld.simulation.ecology.Species
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/** How the legs are moving: standing, walking (a trot, or a hop for rabbits) or running (a gallop or bounding). */
internal enum class Gait { Stand, Walk, Run }

/**
 * Everything one animal's pose depends on. [phase] counts gait cycles, [stride] (0 to 1) eases the legs in and out as
 * it starts and stops, and [clock] runs in seconds for breathing, blinking and the small flicks of ears and tail.
 * [seed] keeps neighbours out of step. [still] is the player's reduced-motion setting: poses hold without moving.
 */
internal class CritterLook(
    val action: CreatureAction,
    val gait: Gait,
    val phase: Float,
    val stride: Float,
    val clock: Float,
    val seed: Int,
    val male: Boolean,
    val juvenile: Boolean,
    val still: Boolean,
    /** Holding still in a refuge, or watching from one: crouched and wary. */
    val sheltering: Boolean = false,
)

private const val TAU = 6.2831855f

/** One part's offset from its pivot, extra turn (degrees) and scale for this frame. */
private class Posed(size: Int) {
    val dx = FloatArray(size)
    val dy = FloatArray(size)
    val dz = FloatArray(size)
    val pitch = FloatArray(size)
    val yaw = FloatArray(size)
    val roll = FloatArray(size)
    val sx = FloatArray(size) { 1f }
    val sy = FloatArray(size) { 1f }
    val sz = FloatArray(size) { 1f }

    fun scale(index: Int, factor: Float) {
        if (index < 0) return
        sx[index] *= factor
        sy[index] *= factor
        sz[index] *= factor
    }
}

/** Every part's local transform for [look], in [CritterDesign.nodes] order: cosmetic only, shared by every backend. */
internal fun CritterDesign.pose(look: CritterLook): List<NodeTransform> {
    val posed = Posed(nodes.size)
    val parts = Parts(this)
    val t = if (look.still) 0f else look.clock + (look.seed and 63) * 0.37f
    breathe(posed, parts, look, t)
    move(posed, parts, look)
    act(posed, parts, look, t)
    if (!look.still) idle(posed, parts, look, t)
    blink(posed, parts, look, t)
    grow(posed, parts, look)
    return nodes.indices.map { i ->
        val node = nodes[i]
        val q = turnQuaternion(node.rest.x + posed.pitch[i], node.rest.y + posed.yaw[i], node.rest.z + posed.roll[i])
        NodeTransform(
            node.pivot.x + posed.dx[i],
            node.pivot.y + posed.dy[i],
            node.pivot.z + posed.dz[i],
            q[0],
            q[1],
            q[2],
            q[3],
            posed.sx[i],
            posed.sy[i],
            posed.sz[i],
        )
    }
}

/** Model-space matrices of every part under [root], from the [pose]: what an instanced renderer draws each part with. */
internal fun CritterDesign.matrices(root: Mat4, pose: List<NodeTransform>): List<Mat4> {
    val out = ArrayList<Mat4>(nodes.size)
    for ((index, node) in nodes.withIndex()) {
        val t = pose[index]
        val local = Mat4.trs(t.tx, t.ty, t.tz, t.rx, t.ry, t.rz, t.rw, t.sx, t.sy, t.sz)
        out += (if (node.parent < 0) root else out[node.parent]) * local
    }
    return out
}

private class Parts(design: CritterDesign) {
    val body = design.indexOf(CritterRole.Body)
    val head = design.indexOf(CritterRole.Head)
    val tail = design.indexOf(CritterRole.Tail)
    val antlers = design.indexOf(CritterRole.Antlers)
    val spots = design.indexOf(CritterRole.Spots)
    val ears = listOf(design.indexOf(CritterRole.EarLeft), design.indexOf(CritterRole.EarRight))
    val eyes = listOf(design.indexOf(CritterRole.EyeLeft), design.indexOf(CritterRole.EyeRight))
    val frontLegs = listOf(design.indexOf(CritterRole.LegFrontLeft), design.indexOf(CritterRole.LegFrontRight))
    val backLegs = listOf(design.indexOf(CritterRole.LegBackLeft), design.indexOf(CritterRole.LegBackRight))
    val hopper = design.species == Species.Rabbit
    val lie = design.lie
}

private val CritterLook.lying get() = action == CreatureAction.Resting || action == CreatureAction.Sleeping

/** A slow, soft rise and fall of the body; slower and deeper asleep. */
private fun breathe(posed: Posed, parts: Parts, look: CritterLook, t: Float) {
    if (look.still) return
    val period = when (look.action) {
        CreatureAction.Sleeping -> 3.4f
        CreatureAction.Resting -> 2.6f
        CreatureAction.Fleeing, CreatureAction.Chasing -> 0.7f
        else -> 1.9f
    }
    val depth = if (look.action == CreatureAction.Sleeping) 0.04f else 0.022f
    val breath = sin(t * TAU / period) * depth
    posed.sx[parts.body] += breath
    posed.sy[parts.body] += breath * 1.2f
    posed.sz[parts.body] += breath * 0.6f
    posed.dy[parts.head] += breath * 0.12f
}

/** Legs and body through the gait: a trot or gallop on four legs, a hop for rabbits. */
private fun move(posed: Posed, parts: Parts, look: CritterLook) {
    val stride = if (look.still) 0f else look.stride
    if (look.gait == Gait.Stand || stride <= 0f) return
    val ph = look.phase * TAU
    val run = look.gait == Gait.Run
    if (parts.hopper) {
        val hop = max(0f, sin(ph))
        posed.dy[parts.body] += hop * (if (run) 0.28f else 0.16f) * stride
        posed.pitch[parts.body] += -sin(ph + 0.6f) * (if (run) 12f else 8f) * stride
        for (leg in parts.backLegs) posed.pitch[leg] += hop * 50f * stride
        for (leg in parts.frontLegs) posed.pitch[leg] += -hop * 34f * stride
        for (ear in parts.ears) posed.pitch[ear] += -(if (run) 34f else 10f * hop) * stride
        return
    }
    if (run) {
        // A gallop: front legs together, back legs together, the body rocking between them.
        posed.pitch[parts.body] += sin(ph) * 7f * stride
        posed.dy[parts.body] += max(0f, sin(ph)) * 0.09f * stride
        parts.frontLegs.forEachIndexed { i, leg -> posed.pitch[leg] += sin(ph + i * 0.35f) * 46f * stride }
        parts.backLegs.forEachIndexed { i, leg -> posed.pitch[leg] += sin(ph + 3.1f + i * 0.35f) * 46f * stride }
        for (ear in parts.ears) posed.pitch[ear] += -26f * stride
        if (parts.tail >= 0) posed.pitch[parts.tail] += 10f * stride + sin(ph) * 6f * stride
        posed.pitch[parts.head] += -sin(ph) * 5f * stride
    } else {
        // A bouncy trot: diagonal pairs swing together and the body bobs twice a stride.
        posed.dy[parts.body] += (1f - kotlin.math.cos(2f * ph)) * 0.5f * 0.035f * stride
        posed.pitch[parts.frontLegs[0]] += sin(ph) * 28f * stride
        posed.pitch[parts.backLegs[1]] += sin(ph) * 28f * stride
        posed.pitch[parts.frontLegs[1]] += -sin(ph) * 28f * stride
        posed.pitch[parts.backLegs[0]] += -sin(ph) * 28f * stride
        posed.pitch[parts.head] += sin(2f * ph) * 3f * stride
        posed.roll[parts.body] += sin(ph) * 2.5f * stride
    }
}

/** The pose each action holds: grazing heads, curled sleep, a rabbit up on its hind legs, a howl to the sky. */
private fun act(posed: Posed, parts: Parts, look: CritterLook, t: Float) {
    val body = parts.body
    val head = parts.head
    when (look.action) {
        CreatureAction.Eating -> posed.pitch[head] += (if (parts.hopper) 28f else 46f) + sin(t * 9f) * 4f

        CreatureAction.Drinking -> posed.pitch[head] += (if (parts.hopper) 34f else 52f) + sin(t * 6f) * 2f

        CreatureAction.Digging -> {
            posed.pitch[body] += 12f
            posed.dy[body] -= 0.03f
            posed.pitch[head] += 24f
            parts.frontLegs.forEachIndexed { i, leg -> posed.pitch[leg] += sin(t * 15f + i * 3.1f) * 40f - 10f }
        }

        CreatureAction.Resting, CreatureAction.Sleeping -> lieDown(posed, parts, look, t)

        CreatureAction.Alert -> stand(posed, parts)

        CreatureAction.Howling -> {
            posed.pitch[body] += -18f
            posed.dy[body] -= 0.04f
            for (leg in parts.backLegs) posed.pitch[leg] += 22f
            posed.pitch[head] += -52f
            for (ear in parts.ears) posed.pitch[ear] += -14f
        }

        CreatureAction.Courting -> {
            posed.dy[body] += abs(sin(t * 5f)) * 0.06f
            posed.roll[head] += sin(t * 2.2f) * 12f
            if (parts.tail >= 0) posed.yaw[parts.tail] += sin(t * 13f) * 28f
        }

        CreatureAction.Stalking -> {
            posed.dy[body] -= 0.08f
            posed.pitch[body] += 4f
            posed.pitch[head] += 12f
            for (ear in parts.ears) posed.pitch[ear] += 10f
            if (parts.tail >= 0) posed.pitch[parts.tail] -= 14f
        }

        CreatureAction.Fleeing -> if (look.sheltering) {
            posed.dy[body] -= 0.05f
            for (ear in parts.ears) posed.pitch[ear] += -48f
        }

        else -> Unit
    }
}

/** Belly on the ground, legs folded; asleep the head tucks round and the tail wraps the body. */
private fun lieDown(posed: Posed, parts: Parts, look: CritterLook, t: Float) {
    posed.dy[parts.body] -= parts.lie
    // Legs fold flat under the body: front paws forward under the chin, hind legs tucked back along the flank.
    for (leg in parts.frontLegs) {
        posed.pitch[leg] += -70f
        posed.dy[leg] += 0.06f
        posed.scale(leg, 0.7f)
    }
    for (leg in parts.backLegs) {
        posed.pitch[leg] += 64f
        posed.dy[leg] += 0.08f
        posed.scale(leg, 0.7f)
    }
    if (look.action == CreatureAction.Sleeping) {
        posed.pitch[parts.head] += 24f
        posed.yaw[parts.head] += 38f
        posed.roll[parts.head] += 10f
        if (parts.tail >= 0) {
            posed.yaw[parts.tail] += 58f
            posed.pitch[parts.tail] -= 10f
        }
        for (ear in parts.ears) posed.pitch[ear] += if (parts.hopper) -62f else -18f
    } else {
        posed.pitch[parts.head] += 6f
        posed.yaw[parts.head] += sin(t * 0.3f) * 10f
    }
}

/** On guard: a rabbit sits up on its hind legs; others lift their heads with ears pricked. */
private fun stand(posed: Posed, parts: Parts) {
    if (parts.hopper) {
        posed.pitch[parts.body] += -34f
        posed.dy[parts.body] += 0.16f
        for (leg in parts.frontLegs) posed.pitch[leg] += -24f
        for (leg in parts.backLegs) posed.pitch[leg] += 30f
        posed.pitch[parts.head] += 22f
    } else {
        posed.dy[parts.body] += 0.02f
        posed.pitch[parts.head] += -12f
        for (ear in parts.ears) posed.pitch[ear] += 8f
    }
    parts.ears.forEachIndexed { i, ear -> posed.roll[ear] += if (i == 0) 6f else -6f }
}

/** Little signs of life while standing about: a look round, ear flicks and a swaying tail. */
private fun idle(posed: Posed, parts: Parts, look: CritterLook, t: Float) {
    val calm = look.gait == Gait.Stand && !look.lying && look.action != CreatureAction.Eating &&
        look.action != CreatureAction.Drinking && look.action != CreatureAction.Howling
    if (calm) {
        posed.yaw[parts.head] += sin(t * 0.37f) * 16f + sin(t * 1.1f) * 3f
        posed.pitch[parts.head] += sin(t * 0.53f + 1f) * 4f
    }
    parts.ears.forEachIndexed { i, ear ->
        val flick = (t * 0.9f + i * 1.7f) % 4.3f
        if (flick < 0.3f) posed.roll[ear] += sin(flick / 0.3f * 3.1415927f) * (if (i == 0) -14f else 14f)
    }
    if (parts.tail >= 0 && look.action != CreatureAction.Courting) {
        val sway = if (look.action == CreatureAction.Sleeping) 0.3f else 1f
        posed.yaw[parts.tail] += sin(t * 1.7f) * (if (parts.hopper) 6f else 11f) * sway
    }
}

/** Eyes close for a moment every few seconds, and stay closed in sleep. */
private fun blink(posed: Posed, parts: Parts, look: CritterLook, t: Float) {
    val open = when {
        look.action == CreatureAction.Sleeping -> 0.1f

        look.action == CreatureAction.Howling -> 0.45f

        look.still -> 1f

        else -> {
            val period = 2.8f + (look.seed and 7) * 0.45f
            val moment = t % period
            if (moment < 0.14f) 0.12f + abs(moment / 0.07f - 1f) * 0.88f else 1f
        }
    }
    for (eye in parts.eyes) posed.sy[eye] *= open
}

/** Young animals have bigger heads and shorter legs; only grown stags carry antlers and only fawns their spots. */
private fun grow(posed: Posed, parts: Parts, look: CritterLook) {
    if (look.juvenile) {
        posed.scale(parts.head, 1.16f)
        for (leg in parts.frontLegs + parts.backLegs) posed.sy[leg] *= 0.9f
    }
    if (parts.antlers >= 0 && (!look.male || look.juvenile)) posed.scale(parts.antlers, 0f)
    if (parts.spots >= 0 && !look.juvenile) posed.scale(parts.spots, 0f)
}
