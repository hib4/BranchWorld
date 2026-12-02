package id.branchworld.game.domain.tales

import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.EcologyState
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.chronicle.WorldEvent
import id.branchworld.simulation.ecology.chronicle.WorldEventKind
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.ecology.life.Origin
import id.branchworld.simulation.ecology.life.Pack
import id.branchworld.simulation.ecology.wildlife.WildlifeEvent
import id.branchworld.simulation.ecology.wildlife.WildlifeMilestone

/** What the sifter reads: one moment of a living world. */
internal data class TaleSource(
    val tick: Long,
    val events: List<WorldEvent>,
    val animals: List<Creature>,
    val packs: List<Pack>,
    val milestones: List<WildlifeEvent>,
) {
    companion object {
        fun of(state: EcologyState) = TaleSource(
            tick = state.tick,
            events = state.chronicle?.events.orEmpty(),
            animals = state.creatures,
            packs = state.life?.packs.orEmpty(),
            milestones = state.wildlife?.events.orEmpty(),
        )
    }
}

/** Catches at which a hunter's tally becomes a story (at three, every fox on a busy island was one). */
private val HUNTER_TALLIES = listOf(10, 5)

/** The most wolves a pack takes in (the simulation's pack limit). */
private const val FULL_PACK = 6

/** Litters after which an animal the player set down has a family worth telling. */
private const val FOUNDER_LITTERS = 2

/** How much a kind of tale loses for each time it has already been told this session. */
private const val RETOLD_PENALTY = 20

/**
 * Finds the stories in a living world: patterns across its recorded events and the lives of its animals, in the
 * manner of story sifting (Ryan, "Curating Simulated Storyworlds"; Kreminski et al., Felt). Presentation only and
 * deterministic: the same moment always gives the same tales in the same order, so rewinding or switching histories
 * needs nothing remembered. Nothing here changes the world.
 */
internal object TaleSifter {
    /** Every tale the moment holds, most telling first. [told] counts the tales of each kind already told. */
    fun sift(source: TaleSource, told: Map<TaleKind, Int> = emptyMap()): List<Tale> {
        val tales = buildList {
            addAll(repeatEscapes(source))
            addAll(survivorParents(source))
            addAll(seasonedHunters(source))
            addAll(lastOfKind(source))
            addAll(packFates(source))
            addAll(comebacks(source))
            addAll(foundersLegacy(source))
            addAll(longLives(source))
        }
        return rank(tales, told)
    }

    /** [tales] most telling first: rarer kinds, then kinds told less often, then the latest. */
    fun rank(tales: List<Tale>, told: Map<TaleKind, Int> = emptyMap()): List<Tale> = tales.sortedWith(
        compareByDescending<Tale> { it.kind.weight - RETOLD_PENALTY * (told[it.kind] ?: 0) }
            .thenByDescending { it.tick }
            .thenBy { it.key },
    )

    private fun repeatEscapes(source: TaleSource): List<Tale> =
        source.events.filter { it.kind == WorldEventKind.Escaped }
            .groupBy { it.subject to it.detail }
            .filterValues { it.size >= 2 }
            .map { (pair, escapes) ->
                val last = escapes.last()
                val times = escapes.size.coerceAtMost(3)
                Tale(
                    "escape:${pair.first}:${pair.second}:$times",
                    TaleKind.RepeatEscape,
                    last.tick,
                    last.cell,
                    subjects = listOf(pair.first.toLong(), pair.second.toLong()),
                    numbers = listOf(escapes.size),
                    causes = escapes.takeLast(3).map { it.ref },
                )
            }

    private fun survivorParents(source: TaleSource): List<Tale> {
        val escapes = source.events.filter { it.kind == WorldEventKind.Escaped }.groupBy { it.subject.toLong() }
        return source.animals.mapNotNull { animal ->
            val litters = animal.life?.litters ?: 0
            val got = escapes[animal.id]
            if (litters < 1 || got == null) return@mapNotNull null
            Tale(
                "survivor:${animal.id}",
                TaleKind.SurvivorParent,
                source.tick,
                animal.cell,
                subjects = listOf(animal.id, got.last().detail.toLong()),
                numbers = listOf(got.size, litters),
                species = animal.species,
                causes = got.takeLast(3).map { it.ref },
            )
        }
    }

    private fun seasonedHunters(source: TaleSource): List<Tale> = source.animals.mapNotNull { animal ->
        val kills = animal.life?.kills ?: 0
        val tally = HUNTER_TALLIES.firstOrNull { kills >= it } ?: return@mapNotNull null
        Tale(
            "hunter:${animal.id}:$tally",
            TaleKind.SeasonedHunter,
            source.tick,
            animal.cell,
            subjects = listOf(animal.id),
            numbers = listOf(tally),
            species = animal.species,
        )
    }

    /** The last of a kind, told only when others of its kind are known to have been lost, not when it came alone. */
    private fun lastOfKind(source: TaleSource): List<Tale> = Species.entries.mapNotNull { species ->
        val alive = source.animals.filter { it.species == species }
        val last = alive.singleOrNull() ?: return@mapNotNull null
        val crash = source.events.lastOrNull {
            (it.kind == WorldEventKind.Crash || it.kind == WorldEventKind.Starved) &&
                it.detail == species.canonicalId
        }
        val lost = source.milestones.any { it.species == species && it.kind in LOSSES && it.id != last.id }
        if (crash == null && !lost) return@mapNotNull null
        Tale(
            "last:${species.name}:${last.id}",
            TaleKind.LastOfKind,
            source.tick,
            last.cell,
            subjects = listOf(last.id),
            species = species,
            causes = listOfNotNull(crash?.ref),
        )
    }

    private fun packFates(source: TaleSource): List<Tale> {
        val standing = source.packs.associateBy { it.id }
        val broken = source.events.filter { it.kind == WorldEventKind.PackFormed && it.subject !in standing }
            .map { formed ->
                Tale(
                    "pack-broken:${formed.subject}",
                    TaleKind.PackBroken,
                    source.tick,
                    formed.cell,
                    numbers = listOf(dayOf(formed.tick)),
                    species = Species.Wolf,
                    causes = listOf(formed.ref),
                )
            }
        val grown = source.packs.mapNotNull { pack ->
            val members = source.animals.filter { it.life?.packId == pack.id }.sortedBy { it.id }
            if (members.size < FULL_PACK) return@mapNotNull null
            Tale(
                "pack-grown:${pack.id}",
                TaleKind.PackGrown,
                source.tick,
                members.first().cell,
                subjects = listOf(members.first().id),
                numbers = listOf(members.size),
                species = Species.Wolf,
            )
        }
        return broken + grown
    }

    /** One comeback for each crash: the first boom of the same kind after it, once numbers have at least doubled. */
    private fun comebacks(source: TaleSource): List<Tale> = source.events.filter { it.kind == WorldEventKind.Crash }
        .mapNotNull { crash ->
            val boom = source.events.firstOrNull {
                it.kind == WorldEventKind.Boom && it.detail == crash.detail && it.id > crash.id
            } ?: return@mapNotNull null
            if (boom.subject < 2 * crash.subject) return@mapNotNull null
            Tale(
                "comeback:${crash.id}",
                TaleKind.Comeback,
                boom.tick,
                boom.cell,
                numbers = listOf(crash.subject, boom.subject),
                species = Species.entries.firstOrNull { it.canonicalId == boom.detail },
                causes = listOf(crash.ref, boom.ref),
            )
        }

    private fun foundersLegacy(source: TaleSource): List<Tale> = source.animals.mapNotNull { animal ->
        val life = animal.life ?: return@mapNotNull null
        if (life.origin != Origin.Placed || life.litters < FOUNDER_LITTERS) return@mapNotNull null
        Tale(
            "founder:${animal.id}",
            TaleKind.FoundersLegacy,
            source.tick,
            animal.cell,
            subjects = listOf(animal.id),
            numbers = listOf(life.litters),
            species = animal.species,
        )
    }

    /**
     * Old age, told only for animals the world already knew by name (in an escape, a hunt or a first litter): every
     * rabbit grows old, and a long life is a story only for one the player has met.
     */
    private fun longLives(source: TaleSource): List<Tale> {
        val known = source.events.flatMapTo(HashSet()) { event ->
            when (event.kind) {
                WorldEventKind.Escaped -> listOf(event.subject.toLong(), event.detail.toLong())
                WorldEventKind.Hunted, WorldEventKind.FirstLitter -> listOf(event.subject.toLong())
                else -> emptyList()
            }
        }
        return source.milestones.filter { it.kind == WildlifeMilestone.OldAge && it.id in known }.map { death ->
            Tale(
                "old-age:${death.id}",
                TaleKind.LongLife,
                death.tick,
                death.cell,
                subjects = listOf(death.id),
                species = death.species,
            )
        }
    }
}

private val LOSSES = setOf(WildlifeMilestone.Caught, WildlifeMilestone.Scarcity, WildlifeMilestone.OldAge)

private fun dayOf(tick: Long) = (tick / DAY_LENGTH + 1).toInt()
