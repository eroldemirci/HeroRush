package com.herorush.game.perf

import com.google.common.truth.Truth.assertThat
import com.herorush.game.engine.GameWorld
import com.herorush.game.progression.Balance
import com.herorush.game.progression.EnemyKind
import com.herorush.game.progression.RunPerk
import com.herorush.game.progression.StageGenerator
import com.herorush.game.progression.StatCalculator
import com.herorush.game.progression.StatModifier
import com.herorush.game.progression.StatType
import org.junit.Test
import java.util.Locale

/**
 * JVM micro-benchmark of the simulation step under worst-case load. Excluded from normal test runs;
 * run with: ./gradlew :app:testDebugUnitTest -Pperf --tests "*Benchmark*"
 *
 * Budget: a 60 Hz frame is 16.6 ms and rendering needs most of it, so update() must stay far below.
 * Desktop JVM is ~3-5x faster than a mid-range phone, hence the 1 ms desktop budget.
 */
class SimulationBenchmark {
    private val budgetMs = System.getProperty("perf.budgetMs")?.toDouble() ?: 1.0

    private fun stressWorld(): GameWorld {
        val stats = StatCalculator.compute(
            Balance.BASE_STATS,
            listOf(StatModifier(StatType.ATTACK_SPEED, flat = 10.0), StatModifier(StatType.ATTACK, flat = 1.0), StatModifier(StatType.MAX_HP, flat = 1e9)),
        )
        val w = GameWorld(StageGenerator.generate(40), stats, worldHeight = 1900f, seed = 3)
        repeat(3) { w.debugGrantPerk(RunPerk.MULTISHOT) }
        repeat(3) { w.debugGrantPerk(RunPerk.PIERCE) }
        w.debugSpawn(EnemyKind.SLIME, 120)
        w.debugSpawn(EnemyKind.RUNNER, 80)
        w.debugSpawn(EnemyKind.TANK, 40)
        return w
    }

    /** Keeps the world in a heavy FIGHTING state: picks perks and tops up enemies. */
    private fun keepFighting(w: GameWorld) {
        if (w.phase == GameWorld.Phase.PERK_CHOICE) w.choosePerk(w.perkChoices.first())
        if (w.enemies.countActive() < 150) w.debugSpawn(EnemyKind.SLIME, 60)
    }

    @Test
    fun `update step stays within budget under heavy load`() {
        val w = stressWorld()
        repeat(600) { keepFighting(w); w.update(GameWorld.STEP) } // JIT warm-up
        val samples = LongArray(1200)
        var projectileSum = 0L
        var enemySum = 0L
        for (i in samples.indices) {
            keepFighting(w)
            val t0 = System.nanoTime()
            w.update(GameWorld.STEP)
            samples[i] = System.nanoTime() - t0
            projectileSum += w.projectiles.countActive()
            enemySum += w.enemies.countActive()
        }
        assertThat(w.phase).isEqualTo(GameWorld.Phase.FIGHTING) // measured real combat, not an idle screen
        println(String.format(Locale.US, "[SimulationBenchmark] mean load: enemies=%d projectiles=%d", enemySum / samples.size, projectileSum / samples.size))
        samples.sort()
        val avg = samples.average() / 1e6
        val p95 = samples[(samples.size * 0.95).toInt()] / 1e6
        val p99 = samples[(samples.size * 0.99).toInt()] / 1e6
        println(
            String.format(
                Locale.US, "[SimulationBenchmark] avg=%.3fms p95=%.3fms p99=%.3fms enemies=%d projectiles=%d particles=%d budget=%.2fms",
                avg, p95, p99, w.enemies.countActive(), w.projectiles.countActive(), w.particles.countActive(), budgetMs,
            ),
        )
        assertThat(avg).isLessThan(budgetMs)
    }

    @Test
    fun `update step does not allocate per frame`() {
        val w = stressWorld()
        // Top up with enemies first so the measured loop below never spawns (spawning is not per-frame work).
        repeat(600) { keepFighting(w); w.update(GameWorld.STEP) }
        w.debugSpawn(EnemyKind.TANK, 100)
        // Reflection: java.lang.management is not on the Android unit-test compile classpath,
        // but it exists in the desktop JVM the tests run on.
        val allocated: () -> Long = runCatching {
            val bean = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
            val method = Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", Long::class.javaPrimitiveType)
            val tid = Thread.currentThread().id
            { method.invoke(bean, tid) as Long }
        }.getOrNull() ?: return // not a HotSpot JVM; skip
        val before = allocated()
        repeat(600) { w.update(GameWorld.STEP) }
        val perStep = (allocated() - before) / 600.0
        println(String.format(Locale.US, "[SimulationBenchmark] allocated %.1f bytes/step", perStep))
        // Small slack for boxing in rare paths (perk choice lists, results).
        assertThat(perStep).isLessThan(2048.0)
    }
}
