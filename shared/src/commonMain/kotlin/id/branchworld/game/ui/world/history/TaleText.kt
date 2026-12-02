package id.branchworld.game.ui.world.history

import androidx.compose.runtime.Composable
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.tale_comeback_a
import branchworld.shared.generated.resources.tale_comeback_b
import branchworld.shared.generated.resources.tale_escape_again_a
import branchworld.shared.generated.resources.tale_escape_again_b
import branchworld.shared.generated.resources.tale_escape_many_a
import branchworld.shared.generated.resources.tale_escape_many_b
import branchworld.shared.generated.resources.tale_founder_a
import branchworld.shared.generated.resources.tale_founder_b
import branchworld.shared.generated.resources.tale_hunter_a
import branchworld.shared.generated.resources.tale_hunter_b
import branchworld.shared.generated.resources.tale_last_a
import branchworld.shared.generated.resources.tale_last_b
import branchworld.shared.generated.resources.tale_long_life_a
import branchworld.shared.generated.resources.tale_long_life_b
import branchworld.shared.generated.resources.tale_pack_broken_a
import branchworld.shared.generated.resources.tale_pack_broken_b
import branchworld.shared.generated.resources.tale_pack_grown_a
import branchworld.shared.generated.resources.tale_pack_grown_b
import branchworld.shared.generated.resources.tale_survivor_a
import branchworld.shared.generated.resources.tale_survivor_b
import id.branchworld.game.domain.tales.Tale
import id.branchworld.game.domain.tales.TaleKind
import id.branchworld.game.ui.world.inspector.label
import id.branchworld.game.ui.world.inspector.plural
import id.branchworld.game.ui.world.inspector.wildlifeName
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Which of a tale's two wordings it reads in: fixed by its key, so a tale always reads the same, while tales of one kind
 * vary between them. Computed here rather than with [String.hashCode] so every platform agrees.
 */
internal fun Tale.secondWording(): Boolean {
    var hash = 0
    for (char in key) hash = hash * 31 + char.code
    return hash and 1 == 1
}

/** A tale as the player reads it, naming the animals it is about. */
@Composable
internal fun taleText(tale: Tale): String {
    val alternate = tale.secondWording()
    fun pick(first: StringResource, second: StringResource) = if (alternate) second else first
    val first = tale.subjects.getOrNull(0)?.let { wildlifeName(it) }.orEmpty()
    val second = tale.subjects.getOrNull(1)?.let { wildlifeName(it) }.orEmpty()
    val count = tale.numbers.getOrElse(0) { 0 }
    return when (tale.kind) {
        TaleKind.RepeatEscape -> if (count <= 2) {
            stringResource(pick(Res.string.tale_escape_again_a, Res.string.tale_escape_again_b), first, second)
        } else {
            stringResource(pick(Res.string.tale_escape_many_a, Res.string.tale_escape_many_b), first, second, count)
        }

        TaleKind.SurvivorParent ->
            stringResource(pick(Res.string.tale_survivor_a, Res.string.tale_survivor_b), first, second)

        TaleKind.SeasonedHunter -> stringResource(
            pick(Res.string.tale_hunter_a, Res.string.tale_hunter_b),
            first,
            count,
        )

        TaleKind.LastOfKind -> stringResource(
            pick(Res.string.tale_last_a, Res.string.tale_last_b),
            first,
            tale.species?.label()?.lowercase().orEmpty(),
            tale.species?.plural()?.lowercase().orEmpty(),
        )

        TaleKind.PackBroken ->
            stringResource(pick(Res.string.tale_pack_broken_a, Res.string.tale_pack_broken_b), count)

        TaleKind.PackGrown ->
            stringResource(pick(Res.string.tale_pack_grown_a, Res.string.tale_pack_grown_b), first, count)

        TaleKind.Comeback -> {
            val kind = tale.species?.plural().orEmpty()
            val after = tale.numbers.getOrElse(1) { 0 }
            if (alternate) {
                stringResource(Res.string.tale_comeback_b, kind.lowercase(), count, after)
            } else {
                stringResource(Res.string.tale_comeback_a, kind, count, after)
            }
        }

        TaleKind.FoundersLegacy ->
            stringResource(pick(Res.string.tale_founder_a, Res.string.tale_founder_b), first, count)

        TaleKind.LongLife -> stringResource(pick(Res.string.tale_long_life_a, Res.string.tale_long_life_b), first)
    }
}
