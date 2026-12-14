package com.herorush.game.progression

import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Single source of truth for every balance number and formula.
 * Change numbers here (never inline them elsewhere) and re-run the balance simulation:
 * `./gradlew :app:testDebugUnitTest -Pbalance --tests "*Balance*"`.
 */
object Balance {
    val BASE_STATS: Map<StatType, Double> = mapOf(
        StatType.ATTACK to 10.0,
        StatType.DEFENSE to 0.0,
        StatType.ATTACK_SPEED to 2.0,
        StatType.MAX_HP to 100.0,
        StatType.CRIT_CHANCE to 0.05,
        StatType.CRIT_DAMAGE to 1.5,
        StatType.COIN_BONUS to 0.0,
    )

    const val MAX_CRIT_CHANCE = 0.75
    const val MIN_ATTACK_SPEED = 0.5
    const val MAX_ATTACK_SPEED = 12.0

    /** Defense with diminishing returns: reduction = def / (def + K). 100 def = 50%. Never reaches 100%. */
    const val DEFENSE_K = 100.0

    // --- Enemy scaling per global stage index (0-based) -------------------------------------
    const val ENEMY_HP_GROWTH = 1.12
    const val ENEMY_DAMAGE_GROWTH = 1.08
    const val ENEMY_COIN_GROWTH = 1.07

    // --- Rewards ------------------------------------------------------------------------------
    const val STAGE_CLEAR_COINS = 40.0
    const val STAGE_CLEAR_GROWTH = 1.10
    const val BOSS_CLEAR_MULTIPLIER = 3.0
    const val REPLAY_REWARD_FACTOR = 0.5

    /** Power needed grows with sqrt(hpGrowth × dmgGrowth) because power = sqrt(dps × ehp). */
    val POWER_GROWTH = sqrt(ENEMY_HP_GROWTH * ENEMY_DAMAGE_GROWTH)

    fun clamp(type: StatType, value: Double): Double = when (type) {
        StatType.CRIT_CHANCE -> value.coerceIn(0.0, MAX_CRIT_CHANCE)
        StatType.ATTACK_SPEED -> value.coerceIn(MIN_ATTACK_SPEED, MAX_ATTACK_SPEED)
        StatType.CRIT_DAMAGE -> value.coerceAtLeast(1.0)
        else -> value.coerceAtLeast(0.0)
    }

    fun damageReduction(defense: Double): Double = defense / (defense + DEFENSE_K)

    fun dps(stats: Stats): Double =
        stats.attack * stats.attackSpeed * (1.0 + stats.critChance * (stats.critDamage - 1.0))

    fun effectiveHp(stats: Stats): Double = stats.maxHp / (1.0 - damageReduction(stats.defense))

    /** One number that summarises offence and defence; shown in UI and compared to [recommendedPower]. */
    fun powerScore(stats: Stats): Int = (sqrt(dps(stats) * effectiveHp(stats)) * 10.0).roundToInt()

    fun enemyHpMultiplier(stageIndex: Int) = ENEMY_HP_GROWTH.pow(stageIndex)
    fun enemyDamageMultiplier(stageIndex: Int) = ENEMY_DAMAGE_GROWTH.pow(stageIndex)
    fun enemyCoinMultiplier(stageIndex: Int) = ENEMY_COIN_GROWTH.pow(stageIndex)

    fun clearReward(stageIndex: Int, isBoss: Boolean): Long =
        (STAGE_CLEAR_COINS * STAGE_CLEAR_GROWTH.pow(stageIndex) * (if (isBoss) BOSS_CLEAR_MULTIPLIER else 1.0)).roundToLong()

    private val basePower by lazy { powerScore(StatCalculator.compute(BASE_STATS, emptyList())) }

    fun recommendedPower(stageIndex: Int): Int = (basePower * POWER_GROWTH.pow(stageIndex)).roundToInt()
}
