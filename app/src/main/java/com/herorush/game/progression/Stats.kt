package com.herorush.game.progression

import java.util.Locale
import kotlin.math.roundToInt

/** Every number that describes the hero. Order matters only for display. */
enum class StatType(val label: String, val icon: String, val isPercent: Boolean) {
    ATTACK("Güç", "⚔️", false),
    DEFENSE("Defans", "🛡️", false),
    ATTACK_SPEED("Saldırı Hızı", "⚡", false),
    MAX_HP("Can", "❤️", false),
    CRIT_CHANCE("Kritik Şansı", "🎯", true),
    CRIT_DAMAGE("Kritik Hasarı", "💥", true),
    COIN_BONUS("Altın Bonusu", "💰", true);

    /** Formats a final stat value ("46", "2.40/sn", "%15"). */
    fun format(value: Double): String = when {
        isPercent -> "%" + (value * 100).roundToInt()
        this == ATTACK_SPEED -> String.format(Locale.US, "%.2f/sn", value)
        else -> value.roundToInt().toString()
    }
}

/**
 * A single contribution to a stat.
 * Final value = (base + Σflat) × (1 + Σpercent), then clamped by [Balance.clamp].
 * `flat` for percent stats is a fraction (0.02 = +2 percentage points).
 */
data class StatModifier(val stat: StatType, val flat: Double = 0.0, val percent: Double = 0.0) {
    fun describe(): String {
        val parts = mutableListOf<String>()
        if (flat != 0.0) {
            parts += if (stat.isPercent) "+%" + formatNumber(flat * 100) else "+" + formatNumber(flat)
        }
        if (percent != 0.0) parts += "+%" + formatNumber(percent * 100)
        return parts.joinToString(" ") + " " + stat.label
    }
}

internal fun formatNumber(v: Double): String =
    if (v >= 10 || v == v.roundToInt().toDouble()) v.roundToInt().toString()
    else String.format(Locale.US, "%.1f", v)

/** Immutable, fully resolved stat sheet. */
data class Stats(private val values: Map<StatType, Double>) {
    operator fun get(type: StatType): Double = values[type] ?: 0.0

    val attack get() = get(StatType.ATTACK)
    val defense get() = get(StatType.DEFENSE)
    val attackSpeed get() = get(StatType.ATTACK_SPEED)
    val maxHp get() = get(StatType.MAX_HP)
    val critChance get() = get(StatType.CRIT_CHANCE)
    val critDamage get() = get(StatType.CRIT_DAMAGE)
    val coinBonus get() = get(StatType.COIN_BONUS)
}

object StatCalculator {
    fun compute(base: Map<StatType, Double>, modifiers: List<StatModifier>): Stats {
        val flat = DoubleArray(StatType.entries.size)
        val percent = DoubleArray(StatType.entries.size)
        for (m in modifiers) {
            flat[m.stat.ordinal] += m.flat
            percent[m.stat.ordinal] += m.percent
        }
        val values = StatType.entries.associateWith { type ->
            val raw = ((base[type] ?: 0.0) + flat[type.ordinal]) * (1.0 + percent[type.ordinal])
            Balance.clamp(type, raw)
        }
        return Stats(values)
    }
}
