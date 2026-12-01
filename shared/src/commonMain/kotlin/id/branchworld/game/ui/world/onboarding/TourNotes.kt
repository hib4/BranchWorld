package id.branchworld.game.ui.world.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.tour_branch_body
import branchworld.shared.generated.resources.tour_branch_open
import branchworld.shared.generated.resources.tour_branch_rewind
import branchworld.shared.generated.resources.tour_branch_title
import branchworld.shared.generated.resources.tour_done_label
import branchworld.shared.generated.resources.tour_finale_body
import branchworld.shared.generated.resources.tour_finale_close
import branchworld.shared.generated.resources.tour_finale_title
import branchworld.shared.generated.resources.tour_look_hint_mouse
import branchworld.shared.generated.resources.tour_look_hint_touch
import branchworld.shared.generated.resources.tour_look_slide_mouse
import branchworld.shared.generated.resources.tour_look_slide_touch
import branchworld.shared.generated.resources.tour_look_title
import branchworld.shared.generated.resources.tour_look_turn_mouse
import branchworld.shared.generated.resources.tour_look_turn_touch
import branchworld.shared.generated.resources.tour_look_zoom_mouse
import branchworld.shared.generated.resources.tour_look_zoom_touch
import branchworld.shared.generated.resources.tour_meet_choose
import branchworld.shared.generated.resources.tour_meet_hint
import branchworld.shared.generated.resources.tour_meet_tap
import branchworld.shared.generated.resources.tour_meet_title
import branchworld.shared.generated.resources.tour_mind_follow
import branchworld.shared.generated.resources.tour_mind_hint
import branchworld.shared.generated.resources.tour_mind_play
import branchworld.shared.generated.resources.tour_mind_title
import branchworld.shared.generated.resources.tour_mind_watch
import branchworld.shared.generated.resources.tour_moments_body
import branchworld.shared.generated.resources.tour_moments_title
import branchworld.shared.generated.resources.tour_next
import branchworld.shared.generated.resources.tour_not_done_label
import branchworld.shared.generated.resources.tour_part_faster
import branchworld.shared.generated.resources.tour_part_slide
import branchworld.shared.generated.resources.tour_part_turn
import branchworld.shared.generated.resources.tour_part_wolf
import branchworld.shared.generated.resources.tour_part_zoom
import branchworld.shared.generated.resources.tour_plant_choose
import branchworld.shared.generated.resources.tour_plant_hint
import branchworld.shared.generated.resources.tour_plant_place
import branchworld.shared.generated.resources.tour_plant_title
import branchworld.shared.generated.resources.tour_rabbits_choose
import branchworld.shared.generated.resources.tour_rabbits_hint
import branchworld.shared.generated.resources.tour_rabbits_one_more
import branchworld.shared.generated.resources.tour_rabbits_place
import branchworld.shared.generated.resources.tour_rabbits_title
import branchworld.shared.generated.resources.tour_rewind_drag
import branchworld.shared.generated.resources.tour_rewind_hint
import branchworld.shared.generated.resources.tour_rewind_open
import branchworld.shared.generated.resources.tour_rewind_title
import branchworld.shared.generated.resources.tour_skip
import branchworld.shared.generated.resources.tour_step
import branchworld.shared.generated.resources.tour_watch_body
import branchworld.shared.generated.resources.tour_watch_hint
import branchworld.shared.generated.resources.tour_watch_title
import branchworld.shared.generated.resources.tour_welcome_body
import branchworld.shared.generated.resources.tour_welcome_explore
import branchworld.shared.generated.resources.tour_welcome_go
import branchworld.shared.generated.resources.tour_welcome_title
import branchworld.shared.generated.resources.tour_wolf_choose
import branchworld.shared.generated.resources.tour_wolf_hint
import branchworld.shared.generated.resources.tour_wolf_place
import branchworld.shared.generated.resources.tour_wolf_play
import branchworld.shared.generated.resources.tour_wolf_speed
import branchworld.shared.generated.resources.tour_wolf_title
import id.branchworld.game.domain.onboarding.TourCue
import id.branchworld.game.domain.onboarding.TourLine
import id.branchworld.game.platform.sound.WorldSound
import id.branchworld.game.ui.components.Block
import id.branchworld.game.ui.components.BlockSize
import id.branchworld.game.ui.components.Board
import id.branchworld.game.ui.components.Peg
import id.branchworld.game.ui.theme.Wood
import id.branchworld.simulation.projection.CameraInput
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val NOTE_WIDTH = 360.dp

/** The first note of the tour: what this place is, and a choice between being shown around or exploring alone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TourWelcome(onShow: () -> Unit, onExplore: () -> Unit, modifier: Modifier = Modifier) {
    Board(modifier.widthIn(max = NOTE_WIDTH), padding = 16.dp, gap = 8.dp) {
        Text(
            stringResource(Res.string.tour_welcome_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            stringResource(Res.string.tour_welcome_body),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(
            Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Block(
                stringResource(Res.string.tour_welcome_go),
                onShow,
                paint = Wood.LEAF,
                size = BlockSize.Small,
                sound = WorldSound.UiConfirm,
            )
            Block(
                stringResource(Res.string.tour_welcome_explore),
                onExplore,
                paint = Wood.BEECH_LIGHT,
                size = BlockSize.Small,
            )
        }
    }
}

/** The last note: the world is the player's now. */
@Composable
internal fun TourFinale(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Board(modifier.widthIn(max = NOTE_WIDTH), padding = 16.dp, gap = 8.dp) {
        Text(
            stringResource(Res.string.tour_finale_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            stringResource(Res.string.tour_finale_body),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
        )
        Block(
            stringResource(Res.string.tour_finale_close),
            onClose,
            Modifier.padding(top = 4.dp),
            paint = Wood.LEAF,
            size = BlockSize.Small,
            sound = WorldSound.UiConfirm,
        )
    }
}

/**
 * One step's note: its title and where it stands, what to do now in one or two lines (worded for the hand the player
 * is using), a drawn gesture when it helps, ticking pegs for a step with several parts, a further hint once the player
 * seems stuck, and controls to move on or leave the tour.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TourNote(
    cue: TourCue,
    input: CameraInput,
    position: Pair<Int, Int>,
    struggling: Boolean,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val touch = input == CameraInput.Touch
    Board(modifier.widthIn(max = NOTE_WIDTH), padding = 14.dp, gap = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(cue.line.title),
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Peg(stringResource(Res.string.tour_step, position.first, position.second))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            cue.gesture?.let { GestureGlyph(it, input, Modifier.size(64.dp)) }
            Text(
                stringResource(cue.line.body(touch)),
                Modifier.weight(1f).semantics {
                    liveRegion =
                        LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        val hint = cue.line.hint(touch)
        if (struggling && hint != null) {
            Text(
                stringResource(hint),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = Wood.WALNUT_SOFT,
            )
        }
        if (cue.checklist.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                for ((part, done) in cue.checklist) ChecklistPeg(stringResource(partLabel(part)), done)
            }
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Block(stringResource(Res.string.tour_skip), onSkip, paint = Wood.BEECH_LIGHT, size = BlockSize.Compact)
            // An automatic step change cancels a press that began on the previous note.
            key(position.first) {
                Block(
                    stringResource(Res.string.tour_next),
                    onNext,
                    paint = Wood.LEAF,
                    size = BlockSize.Compact,
                    sound = WorldSound.UiConfirm,
                )
            }
        }
    }
}

/** A stamped peg that turns leaf-painted with a tick once its part of the step is done. */
@Composable
private fun ChecklistPeg(label: String, done: Boolean) {
    val paint = if (done) Wood.LEAF else Wood.BEECH_LIGHT
    val spoken = stringResource(if (done) Res.string.tour_done_label else Res.string.tour_not_done_label, label)
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(paint).padding(horizontal = 10.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(Modifier.size(12.dp)) {
            val ink = Wood.inkOn(paint)
            val stroke = 2.dp.toPx()
            if (done) {
                drawLine(
                    ink,
                    Offset(size.width * 0.1f, size.height * 0.55f),
                    Offset(size.width * 0.4f, size.height * 0.85f),
                    stroke,
                    StrokeCap.Round,
                )
                drawLine(
                    ink,
                    Offset(size.width * 0.4f, size.height * 0.85f),
                    Offset(size.width * 0.92f, size.height * 0.18f),
                    stroke,
                    StrokeCap.Round,
                )
            } else {
                drawCircle(
                    ink.copy(alpha = 0.45f),
                    radius = size.minDimension / 2 - stroke / 2,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                )
            }
        }
        Text(label, color = Wood.inkOn(paint), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

private fun partLabel(part: String): StringResource = when (part) {
    "turn" -> Res.string.tour_part_turn
    "zoom" -> Res.string.tour_part_zoom
    "slide" -> Res.string.tour_part_slide
    "placed" -> Res.string.tour_part_wolf
    else -> Res.string.tour_part_faster
}

private val TourLine.title: StringResource get() = when (this) {
    TourLine.Welcome -> Res.string.tour_welcome_title
    TourLine.LookTurn, TourLine.LookZoom, TourLine.LookSlide -> Res.string.tour_look_title
    TourLine.RabbitChoose, TourLine.RabbitPlace, TourLine.RabbitOneMore -> Res.string.tour_rabbits_title
    TourLine.MeetChoose, TourLine.MeetTap -> Res.string.tour_meet_title
    TourLine.MindFollow, TourLine.MindWatch, TourLine.MindPlay -> Res.string.tour_mind_title
    TourLine.PlantChoose, TourLine.PlantPlace -> Res.string.tour_plant_title
    TourLine.WolfChoose, TourLine.WolfPlace, TourLine.WolfPlay, TourLine.WolfSpeed -> Res.string.tour_wolf_title
    TourLine.Watch -> Res.string.tour_watch_title
    TourLine.Moments -> Res.string.tour_moments_title
    TourLine.RewindOpen, TourLine.RewindDrag -> Res.string.tour_rewind_title
    TourLine.BranchOpen, TourLine.BranchRewind, TourLine.Branch -> Res.string.tour_branch_title
}

private fun TourLine.body(touch: Boolean): StringResource = when (this) {
    TourLine.Welcome -> Res.string.tour_welcome_body
    TourLine.LookTurn -> if (touch) Res.string.tour_look_turn_touch else Res.string.tour_look_turn_mouse
    TourLine.LookZoom -> if (touch) Res.string.tour_look_zoom_touch else Res.string.tour_look_zoom_mouse
    TourLine.LookSlide -> if (touch) Res.string.tour_look_slide_touch else Res.string.tour_look_slide_mouse
    TourLine.RabbitChoose -> Res.string.tour_rabbits_choose
    TourLine.RabbitPlace -> Res.string.tour_rabbits_place
    TourLine.RabbitOneMore -> Res.string.tour_rabbits_one_more
    TourLine.MeetChoose -> Res.string.tour_meet_choose
    TourLine.MeetTap -> Res.string.tour_meet_tap
    TourLine.MindFollow -> Res.string.tour_mind_follow
    TourLine.MindWatch -> Res.string.tour_mind_watch
    TourLine.MindPlay -> Res.string.tour_mind_play
    TourLine.PlantChoose -> Res.string.tour_plant_choose
    TourLine.PlantPlace -> Res.string.tour_plant_place
    TourLine.WolfChoose -> Res.string.tour_wolf_choose
    TourLine.WolfPlace -> Res.string.tour_wolf_place
    TourLine.WolfPlay -> Res.string.tour_wolf_play
    TourLine.WolfSpeed -> Res.string.tour_wolf_speed
    TourLine.Watch -> Res.string.tour_watch_body
    TourLine.Moments -> Res.string.tour_moments_body
    TourLine.RewindOpen -> Res.string.tour_rewind_open
    TourLine.RewindDrag -> Res.string.tour_rewind_drag
    TourLine.BranchOpen -> Res.string.tour_branch_open
    TourLine.BranchRewind -> Res.string.tour_branch_rewind
    TourLine.Branch -> Res.string.tour_branch_body
}

/** A second, more specific line once the player has spent a while on a step without getting further. */
private fun TourLine.hint(touch: Boolean): StringResource? = when (this) {
    TourLine.LookTurn, TourLine.LookZoom, TourLine.LookSlide ->
        if (touch) Res.string.tour_look_hint_touch else Res.string.tour_look_hint_mouse

    TourLine.RabbitPlace, TourLine.RabbitOneMore -> Res.string.tour_rabbits_hint

    TourLine.MeetTap -> Res.string.tour_meet_hint

    TourLine.MindWatch -> Res.string.tour_mind_hint

    TourLine.PlantPlace -> Res.string.tour_plant_hint

    TourLine.WolfPlace, TourLine.WolfSpeed -> Res.string.tour_wolf_hint

    TourLine.Watch -> Res.string.tour_watch_hint

    TourLine.RewindOpen -> Res.string.tour_rewind_hint

    else -> null
}
