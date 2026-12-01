package id.branchworld.simulation.ecology.environment

import id.branchworld.simulation.core.GridCell
import id.branchworld.simulation.core.LIVING_CLIMATE_RULES_VERSION
import id.branchworld.simulation.core.SplitMix64
import id.branchworld.simulation.core.mix64
import id.branchworld.simulation.ecology.terrainCell
import id.branchworld.simulation.terrain.TerrainMap
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@Serializable
enum class Weather { Dry, Rain }

enum class Season { Dry, Wet }

@Serializable
@OptIn(ExperimentalSerializationApi::class)
data class Environment(
    val weather: Weather,
    val nextChange: Long,
    val randomState: ULong,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val recharge: Int? = null,
) {
    /** The weather at [tick] under rules version [rules]: from v15 showers are rarer and soak in harder. */
    fun at(tick: Long, rules: Int = 0): Environment {
        val season = seasonAt(tick)
        val gentle = rules >= LIVING_CLIMATE_RULES_VERSION
        val forecast = if (tick == nextChange) {
            val random = SplitMix64(randomState)
            val next = if (weather == Weather.Dry) Weather.Rain else Weather.Dry
            val duration = when {
                recharge == null -> 240 + random.nextBounded(121)
                gentle -> gentleSpell(next, season, random)
                next == Weather.Rain && season == Season.Wet -> 240 + random.nextBounded(121)
                next == Weather.Rain -> 180 + random.nextBounded(81)
                season == Season.Wet -> 160 + random.nextBounded(81)
                else -> 300 + random.nextBounded(61)
            }
            copy(
                weather = next,
                nextChange = minOf(tick, Long.MAX_VALUE - duration) + duration,
                randomState = random.state,
            )
        } else {
            this
        }
        if (recharge == null || tick % 10L != 0L) return forecast
        val change = when {
            gentle && forecast.weather == Weather.Rain -> if (season == Season.Wet) GENTLE_WET_SOAK else GENTLE_DRY_SOAK

            forecast.weather == Weather.Rain -> if (season == Season.Wet) 9 else 5

            // From v15 the land holds water longer between its rarer showers.
            season == Season.Dry -> if (gentle) -1 else -2

            else -> -1
        }
        return forecast.copy(recharge = (recharge + change).coerceIn(0, 255))
    }

    companion object {
        fun start(seed: Long, watershed: Boolean = false, firstRain: Long = 300, recharge: Int = 64) = Environment(
            Weather.Dry,
            firstRain,
            mix64(seed.toULong() xor 0x6f8c97a25c3197d3uL),
            if (watershed) recharge else null,
        )
    }
}

const val DAY_LENGTH = 1200L

/**
 * Rules v15 spell lengths in ticks: about one shower on a wet day and one every other dry day, each followed by a long
 * dry spell. One draw per change, as in every earlier rule set.
 */
private fun gentleSpell(next: Weather, season: Season, random: SplitMix64): Int = when {
    next == Weather.Rain && season == Season.Wet -> 180 + random.nextBounded(121)
    next == Weather.Rain -> 120 + random.nextBounded(81)
    season == Season.Wet -> 600 + random.nextBounded(301)
    else -> 1100 + random.nextBounded(501)
}

/**
 * Recharge per ten ticks of rules v15 rain, in the wet and dry seasons: fewer showers, each soaking in harder, and the
 * dry season drains the land half as fast.
 */
private const val GENTLE_WET_SOAK = 22
private const val GENTLE_DRY_SOAK = 16

/** The longest weather spell under [rules], for save validation. */
internal fun longestSpell(rules: Int): Long = if (rules >= LIVING_CLIMATE_RULES_VERSION) 1600L else 360L

internal fun seasonAt(tick: Long) = if (tick / DAY_LENGTH % 2L == 0L) Season.Dry else Season.Wet

internal fun TerrainMap.soilMoisture(cell: GridCell, recharge: Int): Int {
    val base = terrainCell(cell).moisture
    val retention = checkNotNull(watershed).retentionAt(cell.x, cell.z)
    return (base + retention * 2 + (recharge - 96) * (28 - retention) / 42).coerceIn(0, 255)
}

internal fun growthForSoil(moisture: Int, regrowth: Int): Int = when {
    moisture < 100 -> regrowth - 1
    moisture >= 153 -> regrowth * 2
    else -> regrowth
}

internal fun cropPerWorker(moisture: Int): Int = when {
    moisture < 125 -> 1
    moisture < 161 -> 2
    else -> 3
}
