package id.branchworld.simulation.ecology.life

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.ecology.Creature
import id.branchworld.simulation.ecology.ForagePatch
import id.branchworld.simulation.ecology.Need
import id.branchworld.simulation.ecology.Species
import id.branchworld.simulation.ecology.environment.DAY_LENGTH
import id.branchworld.simulation.ecology.fire.FireView

/** One tick of a living world as the animals see it: the time of day, the forage, fire and who is where. */
internal class LifeStep(
    val tick: Long,
    val recharge: Int,
    val patches: MutableList<ForagePatch>,
    val springs: List<GridCell>,
    val fire: FireView?,
    val byId: Map<Long, Creature>,
    val packOf: Map<Long, Int>,
    val packs: Map<Int, Pack>,
    val warrens: List<Warren>,
    val thumpers: List<Creature>,
) {
    val phase = tick % DAY_LENGTH
    val night = phase >= 660 || phase < 60
    val animals = byId.values.sortedBy { it.id }

    /** The predators each kind watches for, in id order; built once per step instead of once per animal. */
    val dangerTo: Map<Species, List<Creature>> = Species.entries.associateWith { kind ->
        animals.filter { other ->
            other.species.predator &&
                (kind in other.species.prey() || (kind == Species.Fox && other.species == Species.Wolf))
        }
    }

    /** How many animals are heading to or eating at each patch cell. */
    val feeding: Map<GridCell, Int> = HashMap<GridCell, Int>().apply {
        for (other in animals) {
            if (other.goal?.need == Need.Food) {
                this[other.goal.cell] = (this[other.goal.cell] ?: 0) + 1
            }
        }
    }
}
