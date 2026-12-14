package com.herorush.game.balance

import com.google.common.truth.Truth.assertThat
import com.herorush.game.progression.Balance
import com.herorush.game.progression.ItemMath
import com.herorush.game.progression.MetaUpgrades
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.PurchaseResult
import com.herorush.game.progression.StageGenerator
import com.herorush.game.testing.Bot
import org.junit.Test

/**
 * Plays the whole meta loop with the bot: play next stage → bank rewards → spend coins greedily →
 * equip best items → repeat. Guards the progression curve against accidental balance breaks.
 *
 * Detailed report: ./gradlew :app:testDebugUnitTest -Pbalance --tests "*BalanceSimulation*"
 */
class BalanceSimulationTest {
    private val report = System.getProperty("balance.report") == "true"

    private data class Sim(val profile: PlayerProfile, val runs: Int, val losses: Int, val log: List<String>)

    private fun spendGreedily(start: PlayerProfile): PlayerProfile {
        var p = start
        // Equip whatever gives the most power per slot.
        p.inventory.forEach { item ->
            if (ProgressionService.powerIfEquipped(p, item.uid) > ProgressionService.power(p)) p = ProgressionService.equip(p, item.uid)
        }
        while (true) {
            // Cheapest option among meta upgrades and equipped item upgrades.
            val metaOptions = MetaUpgrades.all.filter { p.levelOf(it) < it.maxLevel }.map { it.cost(p.levelOf(it)) to { ProgressionService.buyMetaUpgrade(p, it.id) } }
            val itemOptions = ProgressionService.equippedItems(p).mapNotNull { item ->
                ItemMath.upgradeCost(item)?.let { it to { ProgressionService.upgradeItem(p, item.uid) } }
            }
            val best = (metaOptions + itemOptions).minByOrNull { it.first } ?: return p
            if (best.first > p.coins) return p
            p = (best.second() as PurchaseResult.Success).profile
        }
    }

    private fun simulate(maxRuns: Int): Sim {
        var p = PlayerProfile.starter()
        var losses = 0
        val log = mutableListOf<String>()
        for (run in 1..maxRuns) {
            val stage = StageGenerator.generate(p.nextStage)
            val stats = ProgressionService.heroStats(p)
            val result = Bot.play(stage, stats, seed = run.toLong(), firstClear = true)
            if (!result.victory) losses++
            p = ProgressionService.applyRunResult(p, result)
            log += "run=%3d stage=%-5s %-4s power=%6d rec=%6d coins=%7d".format(
                run, stage.label, if (result.victory) "WIN" else "LOSS", Balance.powerScore(stats), stage.recommendedPower, p.coins,
            )
            p = spendGreedily(p)
        }
        return Sim(p, maxRuns, losses, log)
    }

    @Test
    fun `meta loop keeps the player progressing`() {
        val sim = simulate(maxRuns = 60)
        if (report) {
            sim.log.forEach(::println)
            println("Reached stage ${sim.profile.nextStage + 1}, losses ${sim.losses}/${sim.runs}, levels ${sim.profile.metaLevels}")
        }
        // Targets (tune Balance.kt, not these, unless the design changes):
        // - the first chapter is clearable within 60 runs
        assertThat(sim.profile.highestCleared).isAtLeast(9)
        // - the game is not trivial: the bot must lose sometimes
        assertThat(sim.losses).isGreaterThan(0)
    }
}
