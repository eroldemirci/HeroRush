package com.herorush.game.engine

import com.google.common.truth.Truth.assertThat
import com.herorush.game.progression.Balance
import com.herorush.game.progression.EnemyKind
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.RunPerk
import com.herorush.game.progression.StageGenerator
import com.herorush.game.progression.StatCalculator
import com.herorush.game.progression.StatModifier
import com.herorush.game.progression.StatType
import com.herorush.game.testing.Bot
import org.junit.Test

class GameWorldTest {
    private val baseStats = ProgressionService.heroStats(PlayerProfile.starter())

    private fun world(stage: Int = 0, stats: com.herorush.game.progression.Stats = baseStats, seed: Long = 1) =
        GameWorld(StageGenerator.generate(stage), stats, worldHeight = 1800f, seed = seed)

    /** Runs the simulation; with [aim] the hero follows the most dangerous enemy (no perk picking). */
    private fun GameWorld.run(seconds: Float, aim: Boolean = false, until: (GameWorld) -> Boolean = { false }) {
        repeat((seconds / GameWorld.STEP).toInt()) {
            if (until(this)) return
            if (aim) mostDangerousEnemyX()?.let { setHeroTarget(it) }
            update(GameWorld.STEP)
        }
    }

    @Test
    fun `run starts with a wave intro and then fights`() {
        val w = world()
        assertThat(w.phase).isEqualTo(GameWorld.Phase.WAVE_INTRO)
        w.run(GameWorld.WAVE_INTRO_TIME + 0.1f)
        assertThat(w.phase).isEqualTo(GameWorld.Phase.FIGHTING)
    }

    @Test
    fun `hero fires at its attack speed`() {
        val w = world()
        w.run(GameWorld.WAVE_INTRO_TIME + 0.05f)
        assertThat(w.projectiles.countActive()).isEqualTo(1) // first shot is immediate
        w.run(0.52f) // 2 shots/s → exactly one more shot
        assertThat(w.projectiles.countActive()).isEqualTo(2)
    }

    @Test
    fun `projectile kills an enemy straight above the hero and drops coins`() {
        val w = world()
        w.debugSpawn(EnemyKind.RUNNER, 1)
        w.setHeroTarget(500f)
        w.run(0.5f)
        val coinsBefore = w.coinsCollected
        repeat(200) {
            val e = w.enemies.items.firstOrNull { it.alive }
            if (e != null) e.x = w.hero.x
            w.update(GameWorld.STEP)
        }
        assertThat(w.kills).isGreaterThan(0)
        w.run(1.5f)
        assertThat(w.coinsCollected).isGreaterThan(coinsBefore)
    }

    @Test
    fun `enemy reaching the line damages the hero, reduced by defense`() {
        fun damageTaken(defense: Double): Double {
            val stats = StatCalculator.compute(Balance.BASE_STATS, listOf(StatModifier(StatType.DEFENSE, flat = defense), StatModifier(StatType.ATTACK, percent = -1.0), StatModifier(StatType.MAX_HP, flat = 1e6)))
            val w = world(stats = stats)
            w.run(GameWorld.WAVE_INTRO_TIME + 0.05f)
            val start = w.hero.hp
            w.run(40f)
            return start - w.hero.hp
        }
        val unarmored = damageTaken(0.0)
        val armored = damageTaken(100.0)
        assertThat(unarmored).isGreaterThan(0.0)
        assertThat(armored).isLessThan(unarmored)
    }

    @Test
    fun `clearing a wave offers three distinct perks and picking one starts the next wave`() {
        val w = world()
        w.run(60f, aim = true) { it.phase == GameWorld.Phase.PERK_CHOICE }
        assertThat(w.phase).isEqualTo(GameWorld.Phase.PERK_CHOICE)
        assertThat(w.perkChoices).hasSize(3)
        assertThat(w.perkChoices.toSet()).hasSize(3)
        w.choosePerk(w.perkChoices.first())
        assertThat(w.waveIndex).isEqualTo(1)
        assertThat(w.phase).isEqualTo(GameWorld.Phase.WAVE_INTRO)
    }

    @Test
    fun `multishot fires more projectiles`() {
        val w = world()
        w.debugGrantPerk(RunPerk.MULTISHOT)
        w.debugGrantPerk(RunPerk.MULTISHOT)
        w.run(GameWorld.WAVE_INTRO_TIME + 0.05f)
        assertThat(w.projectiles.countActive()).isEqualTo(3)
    }

    @Test
    fun `base hero clears the first stage with the bot`() {
        val result = Bot.play(StageGenerator.generate(0), baseStats, seed = 7)
        assertThat(result.victory).isTrue()
        assertThat(result.coinsCollected).isGreaterThan(0)
        assertThat(result.itemDrop).isNotNull() // first clear always drops
    }

    @Test
    fun `base hero cannot clear a late stage`() {
        val result = Bot.play(StageGenerator.generate(29), baseStats, seed = 7)
        assertThat(result.victory).isFalse()
    }

    @Test
    fun `same seed gives the same run`() {
        val a = Bot.play(StageGenerator.generate(3), baseStats, seed = 99)
        val b = Bot.play(StageGenerator.generate(3), baseStats, seed = 99)
        assertThat(a).isEqualTo(b)
    }

    @Test
    fun `pools never overflow under heavy load`() {
        val w = world(stage = 20)
        w.debugGrantPerk(RunPerk.MULTISHOT); w.debugGrantPerk(RunPerk.MULTISHOT); w.debugGrantPerk(RunPerk.MULTISHOT)
        w.debugSpawn(EnemyKind.SLIME, 400) // more than the pool holds
        w.run(5f)
        assertThat(w.enemies.countActive()).isAtMost(w.enemies.items.size)
    }
}
