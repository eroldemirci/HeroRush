package com.herorush.game.progression

/**
 * Every number that describes the hero. Order matters only for display.
 * Names and number formatting are UI concerns: see `ui/i18n/GameText.kt`.
 */
enum class StatType(val icon: String, val isPercent: Boolean) {
    ATTACK("⚔️", false),
    DEFENSE("🛡️", false),
    ATTACK_SPEED("⚡", false),
    MAX_HP("❤️", false),
    CRIT_CHANCE("🎯", true),
    CRIT_DAMAGE("💥", true),
    COIN_BONUS("💰", true),
}

/**
 * A single contribution to a stat.
 * Final value = (base + Σflat) × (1 + Σpercent), then clamped by [Balance.clamp].
 * `flat` for percent stats is a fraction (0.02 = +2 percentage points).
 */
data class StatModifier(val stat: StatType, val flat: Double = 0.0, val percent: Double = 0.0)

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
