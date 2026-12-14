package com.herorush.game.testing

import com.herorush.game.engine.GameWorld
import com.herorush.game.progression.RunPerk
import com.herorush.game.progression.RunResult
import com.herorush.game.progression.StageDef
import com.herorush.game.progression.Stats

/**
 * Simple auto-player for balance tests: chases the enemy closest to the hero line and takes perks by
 * a fixed priority. It is deliberately "average", not optimal; balance targets assume this skill level.
 */
object Bot {
    private val perkPriority = listOf(
        RunPerk.MULTISHOT, RunPerk.POWER_SHOT, RunPerk.RAPID_FIRE, RunPerk.PIERCE,
        RunPerk.LUCKY, RunPerk.FROST, RunPerk.SECOND_WIND,
    )

    fun steer(world: GameWorld) {
        world.mostDangerousEnemyX()?.let { world.setHeroTarget(it) }
        if (world.phase == GameWorld.Phase.PERK_CHOICE) {
            val pick = if (world.hero.hp < world.hero.maxHp * 0.4 && RunPerk.SECOND_WIND in world.perkChoices) RunPerk.SECOND_WIND
            else perkPriority.first { it in world.perkChoices }
            world.choosePerk(pick)
        }
    }

    fun play(stage: StageDef, stats: Stats, seed: Long, firstClear: Boolean = true, maxSeconds: Float = 600f): RunResult {
        val world = GameWorld(stage, stats, worldHeight = 1800f, seed = seed, firstClear = firstClear)
        var t = 0f
        while (world.result == null && t < maxSeconds) {
            steer(world)
            world.update(GameWorld.STEP)
            t += GameWorld.STEP
        }
        return world.result ?: error("Run did not finish in $maxSeconds s (stage ${stage.label})")
    }
}
