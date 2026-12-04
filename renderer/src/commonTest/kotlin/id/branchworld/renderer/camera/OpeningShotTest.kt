package id.branchworld.renderer.camera

import id.branchworld.renderer.lighting.CoastalLight
import id.branchworld.renderer.lighting.coastalLight
import id.branchworld.simulation.core.LARGE_WATERSHED_WORLDGEN_VERSION
import id.branchworld.simulation.ecology.chapters.ISLAND_SEEDS
import id.branchworld.simulation.ecology.environment.Weather
import id.branchworld.simulation.projection.ClimatePose
import id.branchworld.simulation.projection.OpeningShot
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.terrain.IslandGenerator
import id.branchworld.simulation.terrain.TerrainKey
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The opening film's camera and light, shared by every renderer backend. */
class OpeningShotTest {
    // The showcase island (SHOWCASE_SEED in shared).
    private val terrain = IslandGenerator.generate(TerrainKey(ISLAND_SEEDS[1], LARGE_WATERSHED_WORLDGEN_VERSION))
    private val aspects = listOf(0.46f, 0.75f, 1.33f, 1.6f, 2.1f)

    private fun assertSamePose(expected: PreviewCamera, actual: PreviewCamera, message: String) {
        val turn = abs((((expected.yaw - actual.yaw) % TURN) + TURN * 1.5f) % TURN - TURN / 2)
        assertTrue(turn < 0.001f, "$message yaw ${expected.yaw} vs ${actual.yaw}")
        assertEquals(expected.pitch, actual.pitch, 0.001f, "$message pitch")
        assertEquals(expected.distance, actual.distance, 0.001f, "$message distance")
        assertEquals(expected.targetX, actual.targetX, 0.001f, "$message target x")
        assertEquals(expected.targetZ, actual.targetZ, 0.001f, "$message target z")
        assertEquals(expected.targetY, actual.targetY, 0.001f, "$message target y")
    }

    @Test
    fun theFilmEndsExactlyOnTheTitlesViewAtEverySize() {
        for (aspect in aspects) {
            assertSamePose(
                heroCamera(aspect, opening = true, terrain),
                openingPose(OpeningShot.Shot.Home, 1f, aspect, terrain),
                "aspect $aspect",
            )
        }
    }

    @Test
    fun everyShotStaysFiniteAboveTheGroundAndInsideTheSky() {
        for (aspect in aspects) {
            for (shot in OpeningShot.Shot.entries) {
                for (step in 0..20) {
                    val pose = openingPose(shot, step / 20f, aspect, terrain)
                    val eye = pose.eye()
                    val values = listOf(eye.x, eye.y, eye.z, pose.distance, pose.pitch, pose.yaw)
                    assertTrue(values.all { it.isFinite() }, "$shot at $step: $pose")
                    assertTrue(pose.pitch in 0.1f..1.35f, "$shot at $step pitch ${pose.pitch}")
                    assertTrue(eye.y > 0.3f, "$shot at $step is under the sea: $eye")
                    // The whole sky ball and the open sea stay inside the far plane.
                    assertTrue(clipRangeFor(pose.distance).sky > pose.distance, "$shot at $step")
                }
            }
        }
    }

    @Test
    fun theFilmOpensFarOutAtSeaAndDriftsIn() {
        val home = heroCamera(1.6f, opening = true, terrain)
        val start = openingPose(OpeningShot.Shot.Sea, 0f, 1.6f, terrain)
        val end = openingPose(OpeningShot.Shot.Sea, 1f, 1.6f, terrain)
        assertTrue(start.distance > home.distance * 2.5f)
        assertTrue(end.distance < start.distance)
        assertTrue(start.pitch < home.pitch, "low over the water, so the horizon shows")
    }

    @Test
    fun theLightWarmsFromDawnToTheTitlesDayAndNeverBack() {
        var previous: CoastalLight? = null
        for (shot in OpeningShot.Shot.entries) {
            for (step in 0..10) {
                val light = shotLight(shot, step / 10f)
                previous?.let {
                    assertTrue(light.sun >= it.sun - 0.0001f, "$shot at $step: sun ${light.sun} after ${it.sun}")
                    assertTrue(light.twilight <= it.twilight + 0.0001f, "$shot at $step: twilight")
                }
                previous = light
            }
        }
        assertTrue(shotLight(OpeningShot.Shot.Sea, 0f).twilight > 0.9f)
        assertEquals(TITLE_DAY, shotLight(OpeningShot.Shot.Home, 1f))
    }

    @Test
    fun theControllerEasesIntoEachShotAndHoldsTheCameraFromThePlayer() {
        val controller = PreviewController()
        controller.resize(1600, 1000)
        val shot = OpeningShot(OpeningShot.Shot.Branches, 5f)
        controller.present(WorldCamera(opening = true, openingShot = shot))
        val before = controller.camera.value
        assertTrue(controller.advanceOpening(0f, terrain, null))
        assertSamePose(before, controller.camera.value, "a new shot begins where the camera was")
        repeat(600) { controller.advanceOpening(1f / 60f, terrain, null) }
        assertSamePose(openingPose(shot.shot, 1f, 1.6f, terrain), controller.camera.value, "end of the shot")

        val held = controller.camera.value
        controller.orbit(0.3f, 0.1f)
        controller.zoom(2f)
        controller.pan(0.2f, 0.2f)
        assertEquals(held, controller.camera.value, "the player's hand waits for the film")

        controller.present(WorldCamera(opening = true))
        assertFalse(controller.advanceOpening(1f / 60f, terrain, null))
        assertEquals(null, controller.openingLight)
        controller.orbit(0.3f, 0f)
        assertTrue(controller.camera.value != held, "the hand is back once the film ends")
    }

    @Test
    fun aClimbingShotRisesBeforeItPullsBack() {
        val close = PreviewCamera(pitch = 0.55f, distance = 2f)
        val survey = PreviewCamera(pitch = 1.05f, distance = 9f)
        val early = openingBlend(close, survey, 0.25f)
        val pitchShare = (early.pitch - close.pitch) / (survey.pitch - close.pitch)
        val distanceShare = (early.distance - close.distance) / (survey.distance - close.distance)
        assertTrue(pitchShare > distanceShare * 1.5f, "pitch $pitchShare, distance $distanceShare")
        assertSamePose(survey, openingBlend(close, survey, 1f), "arrived")
        // Settling down onto the title is the plain blend.
        assertEquals(survey.toward(close, 0.4f), openingBlend(survey, close, 0.4f))
    }

    @Test
    fun reduceMotionHoldsEachShotStillOnItsLastFrame() {
        val controller = PreviewController()
        controller.resize(1600, 1000)
        for (shot in OpeningShot.Shot.entries) {
            controller.present(
                WorldCamera(opening = true, reducedMotion = true, openingShot = OpeningShot(shot, 5f)),
            )
            controller.advanceOpening(0f, terrain, null)
            assertSamePose(openingPose(shot, 1f, 1.6f, terrain), controller.camera.value, "$shot")
            assertEquals(shotLight(shot, 1f), controller.openingLight)
        }
    }

    @Test
    fun titleDayHoldsClearDaylightOnlyOnTheTitle() {
        val night = ClimatePose(day = 1, isDaylight = false, weather = Weather.Dry, daylight = 0.1f, dayPhase = 0.8f)
        assertEquals(TITLE_DAY, coastalLight(night, opening = true, titleDay = true))
        assertTrue(coastalLight(night, opening = false, titleDay = true).sun < 0.5f)
        assertTrue(coastalLight(night, opening = true).sun < 0.5f)
        val rain = night.copy(weather = Weather.Rain)
        assertTrue(coastalLight(rain, opening = true, titleDay = true).rain, "rain overhead is still seen")
    }

    private companion object {
        const val TURN = 6.2831855f
    }
}
