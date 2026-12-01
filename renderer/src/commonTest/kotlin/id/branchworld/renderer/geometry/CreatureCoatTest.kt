package id.branchworld.renderer.geometry

import id.branchworld.simulation.ecology.Species
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/** Rabbits, wolves and deer must be told apart at a glance, from close up and from survey height. */
class CreatureCoatTest {
    /** Each animal's body painted in its coat, before the renderer's light (which [CreatureCoat.lift] offsets). */
    private fun shown(coat: CreatureCoat) = coat.apply(coat.body.linear()).let {
        Rgba(it.r / coat.lift, it.g / coat.lift, it.b / coat.lift)
    }.display()

    private fun brightness(c: Rgba) = 0.2126f * c.r + 0.7152f * c.g + 0.0722f * c.b
    private fun chroma(c: Rgba) = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b))

    /** Hue in degrees for a warm colour (red the largest channel): 0 is red, 60 yellow. */
    private fun warmHue(c: Rgba) = 60f * (c.g - c.b) / chroma(c)

    @Test
    fun eachBodyIsPaintedItsCoatLiftedForTheLight() {
        for (species in Species.entries) {
            val coat = species.coat
            val body = shown(coat)
            for ((painted, wanted) in listOf(body.r to coat.coat.r, body.g to coat.coat.g, body.b to coat.coat.b)) {
                assertTrue(abs(painted - wanted) < 0.005f, "$species body $body should be ${coat.coat}")
            }
        }
    }

    @Test
    fun rabbitsAreCreamWolvesCharcoalAndDeerReddishBrown() {
        val rabbit = shown(RABBIT_COAT)
        assertTrue(brightness(rabbit) > 0.8f && chroma(rabbit) < 0.16f && rabbit.r >= rabbit.b, "cream: $rabbit")
        val wolf = shown(WOLF_COAT)
        assertTrue(brightness(wolf) < 0.26f && chroma(wolf) < 0.05f, "charcoal grey: $wolf")
        val deer = shown(DEER_COAT)
        assertTrue(deer.r > deer.g && deer.g > deer.b && deer.r / deer.g > 1.6f, "warm reddish-brown: $deer")
    }

    @Test
    fun theSpeciesStandApartFromEachOtherTheFoxAndTheMeadow() {
        val rabbit = brightness(shown(RABBIT_COAT))
        val deer = brightness(shown(DEER_COAT))
        val wolf = brightness(shown(WOLF_COAT))
        // The rabbit is far paler than both; the deer is lighter than the wolf and, where light makes them close, a
        // strong warm hue against the wolf's neutral grey keeps them apart.
        assertTrue(rabbit - deer > 0.3f && deer - wolf > 0.05f, "rabbit $rabbit, deer $deer, wolf $wolf")
        assertTrue(chroma(shown(DEER_COAT)) - chroma(shown(WOLF_COAT)) > 0.2f, "deer are coloured, wolves grey")
        // No coat reads as the yellow-green meadow tufts (LifeShapes.forageTuft) the animals stand in: each is either
        // near-neutral or a warm hue well short of the grass's, and none is green-dominant.
        val grass = Rgba(0.69f, 0.78f, 0.22f)
        val grassHue = 120f + 60f * (grass.b - grass.r) / chroma(grass)
        for (coat in Species.entries.map { it.coat }) {
            val body = shown(coat)
            val warm = body.r >= max(body.g, body.b) && warmHue(body) < grassHue - 30f
            assertTrue(body.g - max(body.r, body.b) < 0.05f && (chroma(body) < 0.16f || warm), "not grass: $body")
        }
    }

    /** The two warm animals once wore the same rust; the fox is now far brighter, more vivid and yellower. */
    @Test
    fun foxesAndDeerAreToldApartByBrightnessSaturationAndHue() {
        val fox = shown(FOX_COAT)
        val deer = shown(DEER_COAT)
        assertTrue(brightness(fox) - brightness(deer) > 0.2f, "the fox is lighter: fox $fox, deer $deer")
        assertTrue(chroma(fox) - chroma(deer) > 0.3f, "the fox is vivid, the deer a muted brown: fox $fox, deer $deer")
        assertTrue(warmHue(fox) - warmHue(deer) > 6f, "the fox is golden, the deer redder: fox $fox, deer $deer")
        assertTrue(deer.r / deer.g > 1.5f, "the deer stays reddish-brown: $deer")
    }

    @Test
    fun shadingAndDetailSurviveTheCoat() {
        for (coat in Species.entries.map { it.coat }) {
            val body = coat.apply(coat.body.linear())
            // A darker texel (eyes, antlers) or a shaded side stays darker, in the same hue.
            val shaded = coat.apply(Rgba(coat.body.r * 0.5f, coat.body.g * 0.5f, coat.body.b * 0.5f).linear())
            assertTrue(coat.lift >= 1f, "a coat is never dimmed below its colour")
            assertTrue(CreatureCoat.luminance(shaded) < CreatureCoat.luminance(body))
            assertTrue(abs(shaded.r / shaded.g - body.r / body.g) < 1e-3f, "hue holds in shade")
        }
    }
}
