package com.herorush.game.progression

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class EnemyKind(
    val displayName: String,
    val baseHp: Double,
    val baseDamage: Double,
    val speed: Float,
    val radius: Float,
    val coins: Double,
) {
    SLIME("Balçık", 30.0, 10.0, 70f, 38f, 2.0),
    RUNNER("Koşucu", 18.0, 8.0, 135f, 30f, 2.0),
    TANK("Kaya Dev", 110.0, 25.0, 42f, 58f, 5.0),
    BOSS("Bölüm Patronu", 1400.0, 40.0, 26f, 105f, 60.0),
}

/** Colours are ARGB longs so this file stays free of Android/Compose imports. */
enum class ChapterTheme(
    val label: String,
    val far: Long,
    val near: Long,
    val detail: Long,
    val accent: Long,
) {
    MEADOW("Yeşil Çayır", 0xFF2E6B45, 0xFF6DBA5F, 0xFF3F8C44, 0xFFD8F7A0),
    DESERT("Kızıl Çöl", 0xFF9C5A22, 0xFFE8BE72, 0xFFC08A43, 0xFFFFE7A8),
    GLACIER("Buz Vadisi", 0xFF34598C, 0xFFBFE3F2, 0xFF86B8DA, 0xFFFFFFFF),
    VOLCANO("Lav Dağı", 0xFF22090D, 0xFF6E2A1F, 0xFF3A1714, 0xFFFF7A3D),
}

data class SpawnGroup(val kind: EnemyKind, val count: Int)

data class WaveDef(val groups: List<SpawnGroup>, val spawnInterval: Double) {
    val enemyCount: Int get() = groups.sumOf { it.count }
    val hasBoss: Boolean get() = groups.any { it.kind == EnemyKind.BOSS }
}

data class StageDef(
    val index: Int,
    val chapter: Int,
    val number: Int,
    val theme: ChapterTheme,
    val waves: List<WaveDef>,
    val isBoss: Boolean,
    val hpMultiplier: Double,
    val damageMultiplier: Double,
    val coinMultiplier: Double,
    val clearReward: Long,
    val recommendedPower: Int,
) {
    val label: String get() = "$chapter-$number"
}

/**
 * Level structure: chapters of [STAGES_PER_CHAPTER] stages, stage 10 of every chapter is a boss.
 * Generation is deterministic per index so a stage always plays the same way.
 */
object StageGenerator {
    const val STAGES_PER_CHAPTER = 10

    fun chapterOf(index: Int) = index / STAGES_PER_CHAPTER + 1
    fun firstIndexOf(chapter: Int) = (chapter - 1) * STAGES_PER_CHAPTER
    fun themeOf(chapter: Int) = ChapterTheme.entries[(chapter - 1) % ChapterTheme.entries.size]

    fun generate(index: Int): StageDef {
        require(index >= 0) { "stage index must be >= 0" }
        val chapter = chapterOf(index)
        val number = index % STAGES_PER_CHAPTER + 1
        val isBoss = number == STAGES_PER_CHAPTER
        val random = Random(index * 7919L + 17)
        val waveCount = 3 + min(chapter - 1, 2)

        val waves = List(waveCount) { w ->
            if (isBoss && w == waveCount - 1) {
                WaveDef(listOf(SpawnGroup(EnemyKind.BOSS, 1), SpawnGroup(EnemyKind.SLIME, 2 + chapter)), spawnInterval = 1.6)
            } else {
                val total = 5 + w * 2 + number / 3 + min(chapter, 4)
                val tanks = if (number >= 4 || chapter > 1) {
                    max((total * (0.1 + 0.02 * w)).toInt(), if (w >= 1) 1 else 0)
                } else 0
                val runners = if (number >= 2 || chapter > 1) (total * (0.2 + random.nextDouble() * 0.15)).toInt() else 0
                val slimes = max(total - tanks - runners, 1)
                val groups = buildList {
                    add(SpawnGroup(EnemyKind.SLIME, slimes))
                    if (runners > 0) add(SpawnGroup(EnemyKind.RUNNER, runners))
                    if (tanks > 0) add(SpawnGroup(EnemyKind.TANK, tanks))
                }
                val interval = max(0.35, 1.0 - 0.06 * w - 0.02 * number - 0.03 * (chapter - 1))
                WaveDef(groups, interval)
            }
        }

        return StageDef(
            index = index,
            chapter = chapter,
            number = number,
            theme = themeOf(chapter),
            waves = waves,
            isBoss = isBoss,
            hpMultiplier = Balance.enemyHpMultiplier(index),
            damageMultiplier = Balance.enemyDamageMultiplier(index),
            coinMultiplier = Balance.enemyCoinMultiplier(index),
            clearReward = Balance.clearReward(index, isBoss),
            recommendedPower = Balance.recommendedPower(index),
        )
    }
}
