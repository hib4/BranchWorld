package id.branchworld.game.ui.legacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.crossing_wait_warning
import branchworld.shared.generated.resources.ember_wait_warning
import branchworld.shared.generated.resources.grove_choose_region
import branchworld.shared.generated.resources.no_planting_sites
import branchworld.shared.generated.resources.restore_grove
import branchworld.shared.generated.resources.shape_already_protected
import branchworld.shared.generated.resources.shape_already_raining
import branchworld.shared.generated.resources.shape_blocked_no_fuel
import branchworld.shared.generated.resources.shape_call_rain
import branchworld.shared.generated.resources.shape_cancel
import branchworld.shared.generated.resources.shape_choose_region
import branchworld.shared.generated.resources.shape_confirm_firebreak
import branchworld.shared.generated.resources.shape_confirm_protect
import branchworld.shared.generated.resources.shape_confirm_rain
import branchworld.shared.generated.resources.shape_exact_sites
import branchworld.shared.generated.resources.shape_firebreak
import branchworld.shared.generated.resources.shape_firebreak_forecast
import branchworld.shared.generated.resources.shape_firebreak_length
import branchworld.shared.generated.resources.shape_fork_to_act
import branchworld.shared.generated.resources.shape_grove_forecast
import branchworld.shared.generated.resources.shape_next_harvest
import branchworld.shared.generated.resources.shape_no_ground
import branchworld.shared.generated.resources.shape_opportunity
import branchworld.shared.generated.resources.shape_pasture_area
import branchworld.shared.generated.resources.shape_protect
import branchworld.shared.generated.resources.shape_protect_forecast
import branchworld.shared.generated.resources.shape_protect_pasture
import branchworld.shared.generated.resources.shape_queued
import branchworld.shared.generated.resources.shape_rain_forecast
import branchworld.shared.generated.resources.shape_reaches_bank
import branchworld.shared.generated.resources.shape_reaches_field
import branchworld.shared.generated.resources.shape_reaches_local_bank
import branchworld.shared.generated.resources.shape_reaches_local_field
import branchworld.shared.generated.resources.shape_reaches_local_settlement
import branchworld.shared.generated.resources.shape_reaches_village
import branchworld.shared.generated.resources.shape_spent
import branchworld.shared.generated.resources.shape_wait_warning
import branchworld.shared.generated.resources.shape_watch_warning
import branchworld.shared.generated.resources.shape_water_far
import id.branchworld.game.domain.session.IslandLoad
import id.branchworld.game.domain.session.ShapeTarget
import id.branchworld.game.domain.session.TimelineView
import id.branchworld.game.ui.components.Block
import id.branchworld.game.ui.components.BlockSize
import id.branchworld.game.ui.theme.Wood
import id.branchworld.game.ui.theme.chapterPaint
import id.branchworld.game.ui.world.hud.label
import id.branchworld.game.ui.world.inspector.RegionPicker
import id.branchworld.game.ui.world.inspector.label
import id.branchworld.game.ui.world.inspector.regionName
import id.branchworld.game.ui.world.timeline.label
import id.branchworld.simulation.core.FIRE_RULES_VERSION
import id.branchworld.simulation.core.RANGE_RULES_VERSION
import id.branchworld.simulation.ecology.Intervention
import id.branchworld.simulation.ecology.chapters.Chapter
import id.branchworld.simulation.ecology.environment.ShapeBlock
import id.branchworld.simulation.ecology.settlement.SETTLEMENT_TURN
import id.branchworld.simulation.projection.GroundPoint
import id.branchworld.simulation.terrain.TerrainGrid
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ColumnScope.ShapeControls(
    island: IslandLoad.Ready,
    onTarget: (Int, Boolean, List<GroundPoint>) -> Unit,
    onObserve: () -> Unit,
) {
    val currentOnTarget by rememberUpdatedState(onTarget)
    val timeline by island.timelineView.collectAsStateWithLifecycle()
    val feedback by island.interventions.collectAsStateWithLifecycle()
    val pending = remember(island, timeline.branchId, feedback.queued) {
        // An endorsed plan also waits in the queue, but it is not a power this panel can show or cancel.
        island.markers(timeline.branchId).firstOrNull { it.queued && it.kind in SHAPE_POWERS }
    }
    var power by remember(island, timeline.branchId) { mutableStateOf(pending?.kind ?: Intervention.Rain) }
    var rainRegion by remember(island, timeline.branchId) {
        mutableIntStateOf(pending?.takeIf { it.kind == Intervention.Rain }?.region ?: island.recommendedRainRegion())
    }
    var groveRegion by remember(island, timeline.branchId) {
        mutableIntStateOf(
            pending?.takeIf {
                it.kind == Intervention.Reforest
            }?.region ?: island.recommendedGroveRegion(),
        )
    }
    var refugeRegion by remember(island, timeline.branchId) {
        mutableIntStateOf(
            pending?.takeIf {
                it.kind == Intervention.Protect
            }?.region ?: island.pastureRegion() ?: groveRegion,
        )
    }
    var breakRegion by remember(island, timeline.branchId) {
        mutableIntStateOf(
            pending?.takeIf { it.kind == Intervention.Firebreak }?.region
                ?: island.clock.state.settlements?.sites?.firstOrNull()?.center?.let(TerrainGrid.CLASSIC::region)
                ?: groveRegion,
        )
    }
    val hollowmere = island.chapter == Chapter.FadingGrove
    val ember = island.chapter == Chapter.EmberSeason
    val refuges = island.key.rules >= RANGE_RULES_VERSION
    val firebreaks = island.key.rules >= FIRE_RULES_VERSION
    var picking by remember(island) { mutableStateOf(false) }
    val region = when (power) {
        Intervention.Rain -> rainRegion
        Intervention.Protect -> refugeRegion
        Intervention.Firebreak -> breakRegion
        else -> groveRegion
    }
    val target = remember(island, power, region, timeline.branchId, timeline.tick, feedback.queued) {
        island.shapePreview(power, region)
    } ?: return
    LaunchedEffect(timeline.branchId, power, region, target.highlights) {
        currentOnTarget(region, power == Intervention.Rain, target.highlights)
    }

    PowerChoices(power, refuges, firebreaks) { power = it }
    ShapeForecast(island, power, region, target)
    val targetName = if (power == Intervention.Protect && region == island.pastureRegion()) {
        stringResource(Res.string.shape_pasture_area)
    } else {
        regionName(region)
    }
    Block(
        stringResource(Res.string.shape_choose_region) + " · " + targetName,
        { picking = !picking },
        paint = if (picking) Wood.WOAD else Wood.BEECH_LIGHT,
        size = BlockSize.Compact,
        checked = picking,
    )
    if (picking) {
        RegionPicker(region) {
            when (power) {
                Intervention.Rain -> rainRegion = it
                Intervention.Protect -> refugeRegion = it
                Intervention.Firebreak -> breakRegion = it
                else -> groveRegion = it
            }
        }
    }

    val blocked = target.blocked?.let { blockedReason(it, hollowmere, ember) }
        ?: Res.string.shape_fork_to_act.takeIf { !timeline.editsAllowed && timeline.canFork }
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    blocked?.let { Text(stringResource(it), live) }
    feedback.applied.firstOrNull { it.region == region && it.kind == power }?.let {
        Text(it.label(), live)
    }
    ShapeActions(island, power, region, target, pending != null, timeline, onObserve)
}

/** The powers the Shape panel offers, previews and cancels. */
private val SHAPE_POWERS = setOf(Intervention.Rain, Intervention.Reforest, Intervention.Protect, Intervention.Firebreak)

/** The shaping powers this world's rules offer, the chosen one marked. */
@Composable
private fun PowerChoices(power: Intervention, refuges: Boolean, firebreaks: Boolean, onChoose: (Intervention) -> Unit) {
    FlowRow(
        Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for ((choice, label) in listOf(
            Intervention.Rain to Res.string.shape_call_rain,
            Intervention.Reforest to Res.string.restore_grove,
            Intervention.Protect to Res.string.shape_protect,
            Intervention.Firebreak to Res.string.shape_firebreak,
        )) {
            if (choice == Intervention.Protect && !refuges) continue
            if (choice == Intervention.Firebreak && !firebreaks) continue
            val selected = power == choice
            Block(
                stringResource(label),
                { onChoose(choice) },
                paint = if (selected) Wood.WOAD else Wood.BEECH_LIGHT,
                size = BlockSize.Compact,
                selected = selected,
            )
        }
    }
}

private fun forecastOf(power: Intervention) = when (power) {
    Intervention.Rain -> Res.string.shape_rain_forecast
    Intervention.Protect -> Res.string.shape_protect_forecast
    Intervention.Firebreak -> Res.string.shape_firebreak_forecast
    else -> Res.string.shape_grove_forecast
}

private fun confirmationOf(power: Intervention) = when (power) {
    Intervention.Rain -> Res.string.shape_confirm_rain
    Intervention.Protect -> Res.string.shape_confirm_protect
    Intervention.Firebreak -> Res.string.shape_confirm_firebreak
    else -> Res.string.grove_choose_region
}

/** What a power over this region would reach: the village, its field or its drinking bank. */
private fun reachOf(target: ShapeTarget, hollowmere: Boolean) = when {
    target.field != null && target.bank != null ->
        if (hollowmere) Res.string.shape_reaches_village else Res.string.shape_reaches_local_settlement

    target.field != null -> if (hollowmere) Res.string.shape_reaches_field else Res.string.shape_reaches_local_field

    else -> if (hollowmere) Res.string.shape_reaches_bank else Res.string.shape_reaches_local_bank
}

private fun blockedReason(block: ShapeBlock, hollowmere: Boolean, ember: Boolean) = when (block) {
    ShapeBlock.AwaitWarning -> when {
        hollowmere -> Res.string.shape_wait_warning
        ember -> Res.string.ember_wait_warning
        else -> Res.string.crossing_wait_warning
    }

    ShapeBlock.Spent -> Res.string.shape_spent

    ShapeBlock.AlreadyRaining -> Res.string.shape_already_raining

    ShapeBlock.NoGround -> Res.string.shape_no_ground

    ShapeBlock.NoSites -> Res.string.no_planting_sites

    ShapeBlock.Reserved -> Res.string.shape_queued

    ShapeBlock.AlreadyProtected -> Res.string.shape_already_protected

    ShapeBlock.NoFuel -> Res.string.shape_blocked_no_fuel
}

/** What the chosen power would do, and what of the village it would reach. */
@Composable
private fun ColumnScope.ShapeForecast(island: IslandLoad.Ready, power: Intervention, region: Int, target: ShapeTarget) {
    val hollowmere = island.chapter == Chapter.FadingGrove
    Text(
        stringResource(forecastOf(power)),
        style = MaterialTheme.typography.bodyMedium,
    )
    if (power == Intervention.Firebreak && target.cut > 0) {
        Text(stringResource(Res.string.shape_firebreak_length, target.cut), style = MaterialTheme.typography.bodySmall)
    }
    if (power == Intervention.Protect && region == island.pastureRegion()) {
        Text(stringResource(Res.string.shape_protect_pasture), style = MaterialTheme.typography.bodySmall)
    }
    Text(stringResource(Res.string.shape_opportunity), style = MaterialTheme.typography.labelLarge)

    if (power == Intervention.Reforest && target.sites.isNotEmpty()) {
        Text(stringResource(Res.string.shape_exact_sites, target.sites.size))
    } else if (target.field != null || target.bank != null) {
        Text(stringResource(reachOf(target, hollowmere)))
    } else if (power == Intervention.Rain && hollowmere &&
        island.clock.state.settlements?.sites?.isNotEmpty() == true
    ) {
        Text(stringResource(Res.string.shape_water_far))
    }
}

/** Confirm the power (or cancel the one waiting), and watch on to the warning or the next harvest. */
@Composable
private fun ShapeActions(
    island: IslandLoad.Ready,
    power: Intervention,
    region: Int,
    target: ShapeTarget,
    pending: Boolean,
    timeline: TimelineView,
    onObserve: () -> Unit,
) {
    val hollowmere = island.chapter == Chapter.FadingGrove
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (pending) {
            Block(
                stringResource(Res.string.shape_cancel),
                island::cancelShape,
                enabled = !timeline.seeking,
                paint = Wood.BEECH_LIGHT,
                size = BlockSize.Compact,
            )
        } else {
            Block(
                stringResource(confirmationOf(power)),
                { island.intervene(power, region) },
                enabled = target.blocked == null && timeline.editsAllowed,
                paint = chapterPaint(island.chapter, island.key.sandbox),
                size = BlockSize.Small,
            )
        }
        if (!timeline.seeking && timeline.tick < Long.MAX_VALUE - SETTLEMENT_TURN) {
            val watchWarning = hollowmere && target.blocked == ShapeBlock.AwaitWarning && timeline.tick < 240
            Block(stringResource(if (watchWarning) Res.string.shape_watch_warning else Res.string.shape_next_harvest), {
                val next = if (watchWarning) 240L else (timeline.tick / SETTLEMENT_TURN + 1) * SETTLEMENT_TURN
                island.playTo(next)
                onObserve()
            }, paint = Wood.BEECH_LIGHT, size = BlockSize.Compact)
        }
    }
}
