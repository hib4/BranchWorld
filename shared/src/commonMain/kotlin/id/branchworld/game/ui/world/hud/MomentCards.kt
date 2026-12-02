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
import id.branchworld.game.domain.tales.SkipAhead
import id.branchworld.game.domain.tales.Tale
import id.branchworld.game.domain.tales.TaleKind
import id.branchworld.game.domain.tales.TaleSifter
import id.branchworld.game.ui.components.Block
import id.branchworld.game.ui.components.BlockSize
import id.branchworld.game.ui.components.Board
import id.branchworld.game.ui.components.PegButton
import id.branchworld.game.ui.theme.GameIcons
import id.branchworld.game.ui.theme.Wood
import id.branchworld.game.ui.world.dayLabel
import id.branchworld.game.ui.world.history.taleText
import id.branchworld.game.ui.world.history.worldEventLabel
import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.projection.WorldCamera
import id.branchworld.simulation.projection.project
import id.branchworld.simulation.terrain.TerrainMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/** The turns of a living world worth looking up for: the moments that change what happens next. */
private val NOTABLE = SkipAhead.TURNS + setOf(WorldEventKind.Escaped, WorldEventKind.Hunted, WorldEventKind.Starved)

/** How long a moment stays on view, and the least time between two. */
private const val SHOWN_MILLIS = 7_000L
private const val GAP_MILLIS = 5_000L

/** A moment older than this when its turn comes is no longer news: half a day. At 8× more happen than cards fit. */
private const val FRESH_TICKS = DAY_LENGTH / 2

/** What a card shows: a tale the world told, or a single notable event. */
private sealed interface Moment {
    val tick: Long

    data class Told(val tale: Tale) : Moment {
        override val tick get() = tale.tick
    }

    data class Turned(val event: WorldEvent) : Moment {
        override val tick get() = event.tick
    }
}

/**
 * Where to look for a tale: the animal it is about while it lives, otherwise the place it happened.
 */
internal fun taleFocus(tale: Tale, living: Set<Long>, terrain: TerrainMap): WorldCamera.Focus {
    val subject = tale.subjects.firstOrNull()?.takeIf { it in living }
    return if (subject != null) {
        WorldCamera.Focus.Creature(subject)
    } else {
        WorldCamera.Focus.WildlifeLocation(tale.cell.project(terrain))
    }
}

/** The events whose subject is an animal, which the camera can follow while it lives. */
private val ABOUT_AN_ANIMAL = setOf(
    WorldEventKind.FirstLitter,
    WorldEventKind.Escaped,
    WorldEventKind.Hunted,
    WorldEventKind.AnimalsFled,
)

/** Where to look for an event: the animal it is about while it lives, otherwise the place it happened. */
internal fun eventFocus(event: WorldEvent, living: Set<Long>, terrain: TerrainMap): WorldCamera.Focus {
    val subject = event.subject.toLong().takeIf { event.kind in ABOUT_AN_ANIMAL && it in living }
    return if (subject != null) {
        WorldCamera.Focus.Creature(subject)
    } else {
        WorldCamera.Focus.WildlifeLocation(event.cell.project(terrain))
    }
}

/**
 * A small card for each tale the world tells and each notable moment it produces, with Watch to look at where it
 * happened. A new tale comes before a single event, and tales of a kind already told this session give way to other
 * kinds. Only what is new in the history in play appears: nothing already there when the world opens, nothing while the
 * player looks into the past or compares histories. At high speed single catches and escapes no longer interrupt, but
 * tales still do. The card never pauses or changes the world.
 */
@Composable
internal fun MomentCard(
    events: List<WorldEvent>,
    tales: List<Tale>,
    living: Set<Long>,
    tick: Long,
    branchId: Int,
    live: Boolean,
    fast: Boolean,
    terrain: TerrainMap,
    onWatch: (WorldCamera.Focus) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The newest moment and the tales already known when this history opened; only later ones are announced.
    var seen by remember(branchId) { mutableLongStateOf(events.maxOfOrNull { it.id.toLong() } ?: 0L) }
    var toldKeys by remember(branchId) { mutableStateOf(tales.mapTo(HashSet()) { it.key }.toSet()) }
    var told by remember(branchId) { mutableStateOf(emptyMap<TaleKind, Int>()) }
    var shown by remember(branchId) { mutableStateOf<Moment?>(null) }
    var visible by remember(branchId) { mutableStateOf(false) }
    val current by rememberUpdatedState(events)
    val currentTales by rememberUpdatedState(tales)
    val now by rememberUpdatedState(tick)
    val showing by rememberUpdatedState(live)
    val hurried by rememberUpdatedState(fast)

    LaunchedEffect(branchId) {
        while (true) {
            val next = snapshotFlow {
                if (!showing) {
                    null
                } else {
                    val fresh = currentTales.filter { it.key !in toldKeys && now - it.tick <= FRESH_TICKS }
                    TaleSifter.rank(fresh, told).firstOrNull()?.let(Moment::Told)
                        ?: current.lastOrNull {
                            it.id > seen && now - it.tick <= FRESH_TICKS &&
                                it.kind in (if (hurried) SkipAhead.TURNS else NOTABLE)
                        }?.let(Moment::Turned)
                }
            }.filterNotNull().first()
            seen = current.maxOfOrNull { it.id.toLong() } ?: seen
            if (next is Moment.Told) {
                toldKeys = toldKeys + next.tale.key
                told = told + (next.tale.kind to (told[next.tale.kind] ?: 0) + 1)
            }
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
        val moment = shown ?: return@AnimatedVisibility
        Board(Modifier.widthIn(max = 420.dp), padding = 10.dp, gap = 6.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f, fill = false)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(
                        when (moment) {
                            is Moment.Told -> taleText(moment.tale)
                            is Moment.Turned -> worldEventLabel(moment.event.kind, moment.event)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = Wood.WALNUT,
                    )
                    Text(
                        dayLabel(moment.tick, null),
                        style = MaterialTheme.typography.bodySmall,
                        color = Wood.WALNUT_SOFT,
                    )
                }
                Block(stringResource(Res.string.moment_watch), {
                    onWatch(
                        when (moment) {
                            is Moment.Told -> taleFocus(moment.tale, living, terrain)
                            is Moment.Turned -> eventFocus(moment.event, living, terrain)
                        },
                    )
                    visible = false
                }, paint = Wood.WOAD, size = BlockSize.Compact, icon = GameIcons.EYE)
                PegButton(GameIcons.CLOSE, stringResource(Res.string.moment_dismiss), { visible = false })
            }
        }
    }
}
