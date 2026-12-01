package id.branchworld.game.ui.world.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.moment_dismiss
import branchworld.shared.generated.resources.moment_watch
import id.branchworld.game.ui.components.Block
import id.branchworld.game.ui.components.BlockSize
import id.branchworld.game.ui.components.Board
import id.branchworld.game.ui.components.PegButton
import id.branchworld.game.ui.theme.GameIcons
import id.branchworld.game.ui.theme.Wood
import id.branchworld.game.ui.world.dayLabel
import id.branchworld.game.ui.world.history.worldEventLabel
import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.project
import id.branchworld.simulation.terrain.TerrainMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/** The turns of a living world worth looking up for: the moments that change what happens next. */
private val NOTABLE = setOf(
    WorldEventKind.PackFormed, WorldEventKind.FirstLitter, WorldEventKind.Escaped, WorldEventKind.Hunted,
    WorldEventKind.Vanished, WorldEventKind.Boom, WorldEventKind.Crash, WorldEventKind.Starved,
    WorldEventKind.FireStarted,
)

/** At high speed only the turns that reshape the world interrupt. */
private val NOTABLE_WHEN_FAST = setOf(
    WorldEventKind.PackFormed,
    WorldEventKind.FirstLitter,
    WorldEventKind.Vanished,
    WorldEventKind.Boom,
    WorldEventKind.Crash,
    WorldEventKind.FireStarted,
)

/** How long a moment stays on view, and the least time between two. */
private const val SHOWN_MILLIS = 7_000L
private const val GAP_MILLIS = 5_000L

/**
 * A small card for each notable moment the world itself produces, with Watch to look at where it happened. Only
 * new moments of the history in play appear: nothing already in the chronicle when the world opens, nothing while
 * the player looks into the past or compares histories. The card never pauses or changes the world.
 */
@Composable
internal fun MomentCard(
    events: List<WorldEvent>,
    branchId: Int,
    live: Boolean,
    fast: Boolean,
    terrain: TerrainMap,
    onWatch: (WorldCamera.Focus) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The newest moment already known when this history opened; only later ones are announced.
    var seen by remember(branchId) { mutableLongStateOf(events.maxOfOrNull { it.id.toLong() } ?: 0L) }
    var shown by remember(branchId) { mutableStateOf<WorldEvent?>(null) }
    var visible by remember(branchId) { mutableStateOf(false) }
    val current by rememberUpdatedState(events)
    val showing by rememberUpdatedState(live)
    val hurried by rememberUpdatedState(fast)

    LaunchedEffect(branchId) {
        while (true) {
            val next = snapshotFlow {
                if (!showing) {
                    null
                } else {
                    current.lastOrNull { it.id > seen && it.kind in (if (hurried) NOTABLE_WHEN_FAST else NOTABLE) }
                }
            }.filterNotNull().first()
            seen = current.maxOf { it.id.toLong() }
            shown = next
            visible = true
            withTimeoutOrNull(SHOWN_MILLIS) { snapshotFlow { visible && showing }.first { !it } }
            visible = false
            delay(GAP_MILLIS)
        }
    }

    AnimatedVisibility(
        visible && shown != null,
        modifier,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
    ) {
        val event = shown ?: return@AnimatedVisibility
        Board(Modifier.widthIn(max = 420.dp), padding = 10.dp, gap = 6.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f, fill = false)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(
                        worldEventLabel(event.kind, event),
                        style = MaterialTheme.typography.titleSmall,
                        color = Wood.WALNUT,
                    )
                    Text(
                        dayLabel(event.tick, null),
                        style = MaterialTheme.typography.bodySmall,
                        color = Wood.WALNUT_SOFT,
                    )
                }
                Block(stringResource(Res.string.moment_watch), {
                    onWatch(WorldCamera.Focus.WildlifeLocation(event.cell.project(terrain)))
                    visible = false
                }, paint = Wood.WOAD, size = BlockSize.Compact, icon = GameIcons.EYE)
                PegButton(GameIcons.CLOSE, stringResource(Res.string.moment_dismiss), { visible = false })
            }
        }
    }
}
