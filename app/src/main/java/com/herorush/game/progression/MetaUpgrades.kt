package com.herorush.game.progression

import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Permanent (out-of-run) upgrade bought with coins: the "meta progression" layer.
 * Display name: string resource `upgrade_<id>`.
 * Value grows linearly per level, cost grows exponentially: cost(L) = baseCost × growth^L.
 */
data class MetaUpgradeDef(
    val id: String,
    val stat: StatType,
    val flatPerLevel: Double = 0.0,
    val percentPerLevel: Double = 0.0,
    val baseCost: Long,
    val costGrowth: Double,
    val maxLevel: Int,
) {
    fun cost(level: Int): Long = (baseCost * costGrowth.pow(level)).roundToLong()

    fun modifier(level: Int) = StatModifier(stat, flat = flatPerLevel * level, percent = percentPerLevel * level)

    /** Total coins needed to go from level 0 to [level]. */
    fun totalCost(level: Int): Long = (0 until level).sumOf { cost(it) }
}

object MetaUpgrades {
    val all: List<MetaUpgradeDef> = listOf(
        MetaUpgradeDef("power", StatType.ATTACK, flatPerLevel = 3.0, baseCost = 50, costGrowth = 1.15, maxLevel = 100),
        MetaUpgradeDef("defense", StatType.DEFENSE, flatPerLevel = 4.0, baseCost = 60, costGrowth = 1.16, maxLevel = 100),
        MetaUpgradeDef("attack_speed", StatType.ATTACK_SPEED, percentPerLevel = 0.04, baseCost = 80, costGrowth = 1.20, maxLevel = 40),
        MetaUpgradeDef("vitality", StatType.MAX_HP, flatPerLevel = 20.0, baseCost = 50, costGrowth = 1.15, maxLevel = 100),
        MetaUpgradeDef("crit_chance", StatType.CRIT_CHANCE, flatPerLevel = 0.01, baseCost = 120, costGrowth = 1.22, maxLevel = 30),
        MetaUpgradeDef("crit_damage", StatType.CRIT_DAMAGE, flatPerLevel = 0.05, baseCost = 100, costGrowth = 1.18, maxLevel = 50),
        MetaUpgradeDef("greed", StatType.COIN_BONUS, flatPerLevel = 0.05, baseCost = 150, costGrowth = 1.25, maxLevel = 20),
    )

    private val byId = all.associateBy { it.id }

    fun byId(id: String): MetaUpgradeDef? = byId[id]
}
