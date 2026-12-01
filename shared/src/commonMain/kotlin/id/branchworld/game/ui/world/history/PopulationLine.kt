package id.branchworld.game.ui.world.history

import androidx.compose.ui.graphics.Color
import id.branchworld.game.domain.session.PopulationTrace

/** One history's line on a population graph. */
internal data class PopulationLine(val name: String, val color: Color, val trace: PopulationTrace?)
