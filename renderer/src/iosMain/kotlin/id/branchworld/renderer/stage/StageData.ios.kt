@file:OptIn(ExperimentalForeignApi::class)

package id.branchworld.renderer.stage

import id.branchworld.renderer.geometry.Point3
import id.branchworld.renderer.geometry.Rgba
import id.branchworld.renderer.lighting.CoastalLight
import id.branchworld.renderer.lighting.FILL_DIRECTION
import id.branchworld.renderer.lighting.atmosphere
import id.branchworld.renderer.lighting.clay
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes
import platform.Foundation.dataWithContentsOfFile
import platform.posix.memcpy

/** The shading programs the Swift stage compiles from `WorldShaders.metal`. */
internal object StageShading {
    /** Terrain: vertex colours, sun and fill light, a faint highlight and the land haze. */
    const val LAND = 0

    /** The sea: shallows-to-deep vertex colours, waves, foam, rain rings and horizon haze. */
    const val SEA = 1

    /** glTF models: texture or vertex colour times the tint, lit and hazed; the variant picks an animal coat. */
    const val MODEL = 2

    /** Baked pines: vertex colours whose alpha is how far up the crown a vertex is, so the tops sway. */
    const val FOLIAGE = 3

    /** Small lit shapes (markers, plants, burrows), without haze. */
    const val PLAIN = 4

    /** Unlit vertex colours with alpha: soft shade under trees. */
    const val TRANSLUCENT = 5

    /** Grass blades and reeds bending in the wind; vertex alpha is how far a point bends. */
    const val WIND = 6

    /** Rivers, lakes and marshes: current, glints and the estuary meeting the sea. */
    const val RIVER = 7

    /** Fire scars with soft edges; texture coordinates carry each tile's edge mask. */
    const val SCAR = 8

    /** Flames and embers; the variant is the wind's direction. */
    const val FLAME = 9

    /** Smoke rising downwind; the variant is the wind's direction. */
    const val SMOKE = 10

    /** The sky ball around the eye: the horizon's glow up to the zenith. */
    const val SKY = 11
}

/**
 * The sixteen RGBA texels every shader reads its lighting from, so one small texture update relights the whole island.
 * Layout: sun direction and strength; sun colour and fill strength; fill colour and watershed recharge; land mist and
 * its strength; fill direction and meadow wind; water light (sun, twilight, rain) and canopy wind; sea haze and
 * motion; meadow tint; then the clay light ([ClayLight]): half the sun and the rim's strength; sky (alpha spare);
 * ground bounce; fill; rim colour; then the air ([Atmosphere]): the zenith and the air's thickness over
 * [AIR_THICKNESS_SCALE]; the glow round the sun and its strength; and one spare texel.
 */
internal fun lightingTexels(light: CoastalLight, reducedMotion: Boolean, recharge: Float): ByteArray {
    fun unit(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
    fun direction(d: Point3) = d.norm().let { listOf((it.x + 1f) / 2f, (it.y + 1f) / 2f, (it.z + 1f) / 2f) }
    val haze = light.haze
    val mist = Rgba(haze.r * haze.r, haze.g * haze.g, haze.b * haze.b, if (light.rain) 0.49f else 0.31f)
    val meadowWind = if (reducedMotion) {
        0f
    } else if (light.storm || light.dryStorm) {
        0.077f
    } else if (light.rain) {
        0.057f
    } else {
        0.026f
    }
    val canopyWind = if (reducedMotion) {
        0f
    } else if (light.rain || light.dryStorm) {
        0.045f
    } else {
        0.019f
    }
    val tint = Rgba(0.56f, 0.63f, 0.70f).mix(Rgba(1.08f, 1.02f, 0.85f), light.sun)
    val values = buildList {
        addAll(direction(light.direction))
        add(light.strength / 2f)
        add(light.lightColor.r)
        add(light.lightColor.g)
        add(light.lightColor.b)
        add(light.fill)
        add(light.fillColor.r)
        add(light.fillColor.g)
        add(light.fillColor.b)
        add(recharge)
        add(mist.r)
        add(mist.g)
        add(mist.b)
        add(mist.a)
        addAll(direction(FILL_DIRECTION))
        add(meadowWind * 10f)
        add(light.sun)
        add(light.twilight)
        add(if (light.rain) 1f else 0f)
        add(canopyWind * 10f)
        add(haze.r)
        add(haze.g)
        add(haze.b)
        add(if (reducedMotion) 0f else 1f)
        add(tint.r / 1.1f)
        add(tint.g / 1.1f)
        add(tint.b / 1.1f)
        add(1f)
        val clay = light.clay
        add(clay.sun.r / 2f)
        add(clay.sun.g / 2f)
        add(clay.sun.b / 2f)
        add(clay.rim.a)
        add(clay.sky.r)
        add(clay.sky.g)
        add(clay.sky.b)
        add(0f)
        add(clay.ground.r)
        add(clay.ground.g)
        add(clay.ground.b)
        add(0f)
        add(clay.fill.r)
        add(clay.fill.g)
        add(clay.fill.b)
        add(0f)
        add(clay.rim.r)
        add(clay.rim.g)
        add(clay.rim.b)
        add(0f)
        val air = light.atmosphere
        add(air.zenith.r)
        add(air.zenith.g)
        add(air.zenith.b)
        add(air.thickness / AIR_THICKNESS_SCALE)
        add(air.glow.r)
        add(air.glow.g)
        add(air.glow.b)
        add(air.glow.a)
        repeat(4) { add(0f) }
    }
    return ByteArray(values.size) { unit(values[it]) }
}

/** The air's thickness is packed as a fraction of this many units. */
internal const val AIR_THICKNESS_SCALE = 128f

internal fun FloatArray.data(): NSData = if (isEmpty()) {
    NSData()
} else {
    usePinned {
        NSData.dataWithBytes(
            it.addressOf(0),
            (size * 4).toULong(),
        )
    }
}
internal fun IntArray.data(): NSData = if (isEmpty()) {
    NSData()
} else {
    usePinned {
        NSData.dataWithBytes(
            it.addressOf(0),
            (size * 4).toULong(),
        )
    }
}
internal fun ByteArray.data(): NSData = if (isEmpty()) {
    NSData()
} else {
    usePinned {
        NSData.dataWithBytes(it.addressOf(0), size.toULong())
    }
}

internal fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    return ByteArray(size).also { out -> out.usePinned { memcpy(it.addressOf(0), bytes, length) } }
}

/** Files the app bundles under `diorama/`, the same folder the other platforms load from their resources. */
internal object BundleAssets {
    /** Where `diorama/` lives: the app bundle's resources, or the source folder when tests run outside an app. */
    var root: String? = null

    fun read(path: String): ByteArray {
        val root = root ?: checkNotNull(NSBundle.mainBundle.resourcePath) { "No bundle resources" }
        val data = checkNotNull(NSData.dataWithContentsOfFile("$root/$path")) { "Missing bundled asset $path" }
        return data.toByteArray()
    }
}

/** One frame's entity transforms, sent to the stage in a single call. */
internal class TransformBatch {
    private var buffer = ByteArray(48 * 64)
    private var count = 0

    fun put(
        entity: Int,
        x: Float,
        y: Float,
        z: Float,
        q: FloatArray,
        sx: Float,
        sy: Float,
        sz: Float,
        visible: Boolean,
    ) {
        if ((count + 1) * 48 > buffer.size) buffer = buffer.copyOf(buffer.size * 2)
        var at = count * 48
        fun int(v: Int) {
            for (i in 0..<4) buffer[at++] = (v shr (i * 8)).toByte()
        }
        fun float(v: Float) = int(v.toRawBits())
        int(entity)
        float(x)
        float(y)
        float(z)
        float(q[0])
        float(q[1])
        float(q[2])
        float(q[3])
        float(sx)
        float(sy)
        float(sz)
        float(if (visible) 1f else 0f)
        count++
    }

    fun hide(entity: Int) = put(entity, 0f, 0f, 0f, identity, 1f, 1f, 1f, visible = false)

    val isEmpty get() = count == 0

    /** The batch as bytes, emptied for the next frame. */
    fun drain(): NSData = buffer.copyOf(count * 48).data().also { count = 0 }

    companion object {
        val identity = floatArrayOf(0f, 0f, 0f, 1f)
    }
}
