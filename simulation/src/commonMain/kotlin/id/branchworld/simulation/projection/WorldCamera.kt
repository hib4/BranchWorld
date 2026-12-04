package id.branchworld.simulation.projection

import id.branchworld.simulation.terrain.LandmarkKind

/** Viewport requests from the player interface. They never enter world commands or saves. */
data class WorldCamera(
    val focus: Focus? = null,
    val reducedMotion: Boolean = false,
    val opening: Boolean = false,
    val focusRequest: Int = 0,
    val targetSites: List<GroundPoint> = emptyList(),
    /** Rules v12: where the chosen tool would act. */
    val placement: PlacementPreview? = null,
    /** Rules v12: the creature the player picked out. */
    val selected: Long? = null,
    /** Small signs over animals that are alarmed, hunting, courting, sleeping or howling. */
    val signs: Boolean = true,
    /** The opening film's current shot, which drives the camera and light in place of the player's hand. */
    val openingShot: OpeningShot? = null,
    /** Keeps the title's island in clear day whatever its hour, so the film's last light carries into the menu. */
    val titleDay: Boolean = false,
) {
    sealed interface Focus {
        data class Region(val index: Int, val rain: Boolean = false) : Focus
        data class Creature(val id: Long) : Focus
        data class Landmark(val kind: LandmarkKind) : Focus
        data class WildlifeLocation(val ground: GroundPoint) : Focus
        data class EchoSite(val grounds: List<GroundPoint>, val sideDock: Boolean) : Focus

        /** A close, storybook framing of a settlement's homes, fields and stores. */
        data class Village(val grounds: List<GroundPoint>) : Focus
    }
}

/**
 * One shot of the opening film: the viewport travels through [shot] over [seconds]. A new [take] restarts the shot, so
 * replaying the film eases in afresh. Presentation only, like every viewport request.
 */
data class OpeningShot(val shot: Shot, val seconds: Float, val take: Int = 0) {
    enum class Shot {
        /** Far out on the sea at dawn, drifting toward the island. */
        Sea,

        /** Down the river toward the basin, and onto a creature living there. */
        Life,

        /** Rising over the island and turning slowly around it. */
        Branches,

        /** Settling into the title's own view of the island. */
        Home,
    }
}
