package id.branchworld.renderer.geometry

import id.branchworld.simulation.ecology.Species
import kotlin.math.pow

/**
 * The coat a species wears over the Kenney Cube Pets colour map, which paints every animal the same orange-brown.
 *
 * A coat replaces a texel's hue with [coat] and keeps its brightness relative to [body], the texel the model's body
 * samples: the body takes the coat's colour, lighter muzzles and darker eyes and antlers stay lighter and darker, and
 * any light the renderer has already applied carries through. Both renderers use this palette: Kool builds its shader
 * from it ([paint]) and `iosApp/iosApp/World/WorldShaders.metal` `coat()` repeats [paint] (checked by a JVM test).
 */
internal class CreatureCoat(
    /** The body colour, as displayed (sRGB). */
    val coat: Rgba,
    /** The colour-map texel the model's body samples, as displayed (sRGB). */
    val body: Rgba,
    /**
     * How much the coat is brightened in linear light. Kool lights the pets dimly and its ACES tone mapping greys bright
     * colours, so a true cream reads as stone grey on screen; the lift is chosen from real captures so each animal
     * shows its coat in daylight (experiment C-3 in PLAN.md).
     */
    val lift: Float,
) {
    /** The lifted linear coat per unit of linear [COAT_LUMA] luminance: a texel's luminance times this is its coat. */
    val paint: Rgba = coat.linear().let { target ->
        val scale = lift / luminance(body.linear())
        Rgba(target.r * scale, target.g * scale, target.b * scale)
    }

    /** A linear texel (or lit colour) in this coat. */
    fun apply(source: Rgba): Rgba = luminance(source).let { Rgba(paint.r * it, paint.g * it, paint.b * it, source.a) }

    companion object {
        /** Luminance weights the coats measure brightness with, shared with the shaders. */
        val COAT_LUMA = Rgba(0.35f, 0.50f, 0.15f)

        fun luminance(c: Rgba) = c.r * COAT_LUMA.r + c.g * COAT_LUMA.g + c.b * COAT_LUMA.b
    }
}

/** The display gamma Kool and Metal decode the colour map with. */
private const val DISPLAY_GAMMA = 2.2f

internal fun Rgba.linear() = Rgba(r.pow(DISPLAY_GAMMA), g.pow(DISPLAY_GAMMA), b.pow(DISPLAY_GAMMA), a)

internal fun Rgba.display() = Rgba(r.pow(1 / DISPLAY_GAMMA), g.pow(1 / DISPLAY_GAMMA), b.pow(1 / DISPLAY_GAMMA), a)

/** The bunny's and dog's body texel in the shared Cube Pets colour map. */
private val PET_BODY = Rgba(0.918f, 0.569f, 0.408f)

/** Light cream: the palest animal, clear against green meadow and dark woods. */
internal val RABBIT_COAT = CreatureCoat(Rgba(0.93f, 0.89f, 0.79f), PET_BODY, lift = 3.4f)

/** Dark charcoal grey: the darkest animal on the island, read as a silhouette even from survey height. */
internal val WOLF_COAT = CreatureCoat(Rgba(0.22f, 0.23f, 0.25f), PET_BODY, lift = 6.0f)

/** Warm reddish-brown chestnut: between the pale rabbit and the dark wolf, deeper and browner than the fox. */
internal val DEER_COAT = CreatureCoat(Rgba(0.50f, 0.30f, 0.20f), Rgba(0.671f, 0.373f, 0.255f), lift = 1.5f)

/** Bright golden orange: lighter and yellower than the deer, so the two warm animals never read alike. */
internal val FOX_COAT = CreatureCoat(Rgba(0.95f, 0.55f, 0.18f), Rgba(0.875f, 0.475f, 0.255f), lift = 2.6f)

/** The coat each species wears. */
internal val Species.coat: CreatureCoat
    get() = when (this) {
        Species.Rabbit -> RABBIT_COAT
        Species.Wolf -> WOLF_COAT
        Species.Deer -> DEER_COAT
        Species.Fox -> FOX_COAT
    }
