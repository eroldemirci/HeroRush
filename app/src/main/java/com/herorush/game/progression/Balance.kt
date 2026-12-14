package com.herorush.game.progression

import kotlin.math.min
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
    // Growth per stage, by chapter (index 0 = chapter 1; the last value repeats for later chapters).
    // Steep early, where the player's power also grows fast (cheap first upgrade levels), then gentle,
    // because meta/item value is linear while costs are exponential, so late player power grows only
    // ~1.04-1.05x/stage; enemy HP must not outgrow that or a wall appears (old flat 1.12 walled at 4-6).
    // Damage growth ≈ 1 + 0.65 × (HP growth − 1).
    val ENEMY_HP_GROWTH_BY_CHAPTER = listOf(1.16, 1.14, 1.11, 1.085, 1.07, 1.055, 1.05, 1.045)
    val ENEMY_DAMAGE_GROWTH_BY_CHAPTER = listOf(1.104, 1.091, 1.072, 1.055, 1.046, 1.036, 1.033, 1.029)
    const val ENEMY_COIN_GROWTH = 1.10

    // --- Rewards ------------------------------------------------------------------------------
    const val STAGE_CLEAR_COINS = 40.0
    const val STAGE_CLEAR_GROWTH = 1.11
    const val BOSS_CLEAR_MULTIPLIER = 3.0
    const val REPLAY_REWARD_FACTOR = 0.5

    // --- Recommended power: recommended = BASE × enemyHpMultiplier^EXPONENT ---------------------
    // Calibrated from the bot simulation (BalanceSimulationTest): the greedy bot wins at a median of
    // ~0.93-1.19x this value in chapters 1-5. Power tracks enemy HP sub-linearly (exponent < 1) because
    // power = sqrt(dps × ehp) and enemy damage grows slower than enemy HP.
    const val RECOMMENDED_POWER_BASE = 550.0
    const val RECOMMENDED_POWER_HP_EXPONENT = 0.68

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

    private fun byChapter(table: List<Double>, stageIndex: Int) =
        table[min(stageIndex / StageGenerator.STAGES_PER_CHAPTER, table.size - 1)]

    /** Enemy HP growth applied when going from [stageIndex] to the next stage. */
    fun hpGrowthAt(stageIndex: Int) = byChapter(ENEMY_HP_GROWTH_BY_CHAPTER, stageIndex)
    fun damageGrowthAt(stageIndex: Int) = byChapter(ENEMY_DAMAGE_GROWTH_BY_CHAPTER, stageIndex)

    fun enemyHpMultiplier(stageIndex: Int) = (0 until stageIndex).fold(1.0) { m, i -> m * hpGrowthAt(i) }
    fun enemyDamageMultiplier(stageIndex: Int) = (0 until stageIndex).fold(1.0) { m, i -> m * damageGrowthAt(i) }
    fun enemyCoinMultiplier(stageIndex: Int) = ENEMY_COIN_GROWTH.pow(stageIndex)

    fun clearReward(stageIndex: Int, isBoss: Boolean): Long =
        (STAGE_CLEAR_COINS * STAGE_CLEAR_GROWTH.pow(stageIndex) * (if (isBoss) BOSS_CLEAR_MULTIPLIER else 1.0)).roundToLong()

    fun recommendedPower(stageIndex: Int): Int =
        (RECOMMENDED_POWER_BASE * enemyHpMultiplier(stageIndex).pow(RECOMMENDED_POWER_HP_EXPONENT)).roundToInt()
}
