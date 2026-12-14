package com.herorush.game.balance

import com.google.common.collect.Range
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.herorush.game.progression.Balance
import com.herorush.game.progression.ItemMath
import com.herorush.game.progression.MetaUpgrades
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.PurchaseResult
import com.herorush.game.progression.StageGenerator
import com.herorush.game.testing.Bot
import org.junit.Test
import java.util.Locale

/**
 * Plays the whole meta loop with the bot: play next stage → bank rewards → spend coins greedily →
 * equip best items → repeat. Guards the progression curve against accidental balance breaks.
 *
 * Detailed report: ./gradlew :app:testDebugUnitTest -Pbalance --tests "*BalanceSimulation*"
 */
class BalanceSimulationTest {
    private val report = System.getProperty("balance.report") == "true"

    private data class RunRecord(
        val run: Int, val stageIndex: Int, val chapter: Int, val victory: Boolean, val power: Int, val recommended: Int,
        /** profile.highestCleared after this run. */
        val clearedAfter: Int,
    ) {
        val ratio: Double get() = power.toDouble() / recommended
    }

    private data class Sim(val profile: PlayerProfile, val runs: Int, val records: List<RunRecord>, val log: List<String>) {
        val losses: Int get() = records.count { !it.victory }
        val highestCleared: Int get() = records.lastOrNull()?.clearedAfter ?: -1
        val firstLoss: RunRecord? get() = records.firstOrNull { !it.victory }

        /** The same simulation cut after the first [n] runs. */
        fun firstRuns(n: Int) = copy(runs = n, records = records.take(n), log = log.take(n))

        val longestLossStreak: Int
            get() {
                var best = 0; var cur = 0
                records.forEach { cur = if (it.victory) 0 else cur + 1; best = maxOf(best, cur) }
                return best
            }

        /** Median power/recommended at wins, per chapter: how honest the recommendation is. */
        fun winRatioByChapter(): Map<Int, Double> = records.filter { it.victory }.groupBy { it.chapter }
            .mapValues { (_, rs) -> rs.map { it.ratio }.sorted().let { it[it.size / 2] } }

        fun summary(): List<String> = records.groupBy { it.chapter }.toSortedMap().map { (ch, rs) ->
            val wins = rs.filter { it.victory }.map { it.ratio }.sorted()
            String.format(Locale.ROOT, "chapter=%d runs=%3d losses=%2d winRatio min=%.2f median=%.2f max=%.2f",
                ch, rs.size, rs.count { !it.victory },
                wins.firstOrNull() ?: 0.0, wins.getOrNull(wins.size / 2) ?: 0.0, wins.lastOrNull() ?: 0.0,
            )
        }
    }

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
        val records = mutableListOf<RunRecord>()
        val log = mutableListOf<String>()
        for (run in 1..maxRuns) {
            val stage = StageGenerator.generate(p.nextStage)
            val stats = ProgressionService.heroStats(p)
            val result = Bot.play(stage, stats, seed = run.toLong(), firstClear = true)
            p = ProgressionService.applyRunResult(p, result)
            records += RunRecord(run, stage.index, stage.chapter, result.victory, Balance.powerScore(stats), stage.recommendedPower, p.highestCleared)
            log += "run=%3d stage=%-5s %-4s power=%6d rec=%6d coins=%7d".format(
                run, stage.label, if (result.victory) "WIN" else "LOSS", Balance.powerScore(stats), stage.recommendedPower, p.coins,
            )
            p = spendGreedily(p)
        }
        return Sim(p, maxRuns, records, log)
    }

    private fun Sim.reportLine() =
        "Runs ${runs}: reached stage ${highestCleared + 2} (${StageGenerator.generate(highestCleared + 1).label}), " +
            "losses $losses/$runs, longest loss streak $longestLossStreak, first loss ${firstLoss?.let { StageGenerator.generate(it.stageIndex).label }}"

    @Test
    fun `meta loop keeps the player progressing`() {
        val long = simulate(maxRuns = 100)
        val sim = long.firstRuns(60)
        if (report) {
            long.log.forEach(::println)
            sim.summary().forEach(::println)
            println(sim.reportLine())
            println(long.reportLine() + ", levels ${long.profile.metaLevels}")
        }
        // Targets for the 60-run "average player" (tune Balance.kt, not these, unless the design changes):
        // - steady progress: well into chapter 5 (old balance walled at 4-6..4-8)
        assertThat(sim.highestCleared).isAtLeast(43)
        // - non-trivial but not grindy: roughly 10-40% of runs lost, the first losses by chapter 3-4
        assertThat(sim.losses).isIn(6..24)
        assertThat(sim.firstLoss!!.chapter).isAtMost(4)
        // - no wall: upgrades break every losing streak quickly...
        assertThat(sim.longestLossStreak).isAtMost(5)
        // ...and beyond the window the late-game soft cap slows the bot but does not stop it
        assertThat(long.longestLossStreak).isAtMost(10)
        assertThat(long.highestCleared).isAtLeast(sim.highestCleared + 5)
        // - recommendedPower is honest: the bot wins at 0.8-1.25x of it (median per chapter)
        sim.winRatioByChapter().filterKeys { it <= 5 }.forEach { (chapter, ratio) ->
            assertWithMessage("chapter $chapter median power/recommended at wins").that(ratio).isIn(Range.closed(0.8, 1.25))
        }
    }
}
