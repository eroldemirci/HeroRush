package com.herorush.game.progression

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.random.Random

class StatCalculatorTest {
    @Test
    fun `flat is added before percent multiplies`() {
        val stats = StatCalculator.compute(
            mapOf(StatType.ATTACK to 10.0),
            listOf(StatModifier(StatType.ATTACK, flat = 10.0), StatModifier(StatType.ATTACK, percent = 0.5)),
        )
        assertThat(stats.attack).isWithin(1e-9).of(30.0)
    }

    @Test
    fun `crit chance and attack speed are clamped`() {
        val stats = StatCalculator.compute(
            Balance.BASE_STATS,
            listOf(StatModifier(StatType.CRIT_CHANCE, flat = 5.0), StatModifier(StatType.ATTACK_SPEED, flat = 100.0)),
        )
        assertThat(stats.critChance).isEqualTo(Balance.MAX_CRIT_CHANCE)
        assertThat(stats.attackSpeed).isEqualTo(Balance.MAX_ATTACK_SPEED)
    }

    @Test
    fun `defense has diminishing returns and never reaches 100 percent`() {
        assertThat(Balance.damageReduction(0.0)).isEqualTo(0.0)
        assertThat(Balance.damageReduction(100.0)).isWithin(1e-9).of(0.5)
        assertThat(Balance.damageReduction(1_000_000.0)).isLessThan(1.0)
    }

    @Test
    fun `power score grows with every offensive and defensive stat`() {
        val base = Balance.powerScore(StatCalculator.compute(Balance.BASE_STATS, emptyList()))
        StatType.entries.filter { it != StatType.COIN_BONUS }.forEach { stat ->
            val boosted = Balance.powerScore(StatCalculator.compute(Balance.BASE_STATS, listOf(StatModifier(stat, percent = 0.5, flat = 1.0))))
            assertThat(boosted).isGreaterThan(base)
        }
    }
}

class MetaUpgradeTest {
    @Test
    fun `costs grow strictly with level`() {
        MetaUpgrades.all.forEach { def ->
            (0 until def.maxLevel - 1).forEach { l -> assertThat(def.cost(l + 1)).isGreaterThan(def.cost(l)) }
        }
    }

    @Test
    fun `ids are unique`() {
        assertThat(MetaUpgrades.all.map { it.id }).containsNoDuplicates()
    }

    @Test
    fun `buying spends coins and raises the level`() {
        val p = PlayerProfile(coins = 1000)
        val r = ProgressionService.buyMetaUpgrade(p, "power") as PurchaseResult.Success
        assertThat(r.profile.coins).isEqualTo(1000 - MetaUpgrades.byId("power")!!.cost(0))
        assertThat(r.profile.metaLevels["power"]).isEqualTo(1)
        assertThat(ProgressionService.heroStats(r.profile).attack).isGreaterThan(ProgressionService.heroStats(p).attack)
    }

    @Test
    fun `cannot buy without coins or past max level`() {
        assertThat(ProgressionService.buyMetaUpgrade(PlayerProfile(coins = 0), "power")).isEqualTo(PurchaseResult.NotEnoughCoins)
        val def = MetaUpgrades.byId("greed")!!
        val maxed = PlayerProfile(coins = Long.MAX_VALUE / 2, metaLevels = mapOf("greed" to def.maxLevel))
        assertThat(ProgressionService.buyMetaUpgrade(maxed, "greed")).isEqualTo(PurchaseResult.MaxLevel)
        assertThat(ProgressionService.buyMetaUpgrade(maxed, "nope")).isEqualTo(PurchaseResult.NotFound)
    }
}

class ItemTest {
    private fun profileWith(item: OwnedItem, coins: Long = 10_000) =
        PlayerProfile(coins = coins, inventory = listOf(item), nextItemUid = item.uid + 1)

    @Test
    fun `higher rarity and level give bigger stats`() {
        val common = ItemMath.modifiers(OwnedItem(1, "sling", Rarity.COMMON, 1)).single().flat
        val rare = ItemMath.modifiers(OwnedItem(1, "sling", Rarity.RARE, 1)).single().flat
        val commonL5 = ItemMath.modifiers(OwnedItem(1, "sling", Rarity.COMMON, 5)).single().flat
        assertThat(rare).isGreaterThan(common)
        assertThat(commonL5).isGreaterThan(common)
    }

    @Test
    fun `upgrade raises level, spends coins and stops at rarity cap`() {
        val item = OwnedItem(1, "sling", Rarity.COMMON, 1)
        val r = ProgressionService.upgradeItem(profileWith(item), 1) as PurchaseResult.Success
        assertThat(r.profile.item(1)!!.level).isEqualTo(2)
        assertThat(r.profile.coins).isEqualTo(10_000 - ItemMath.upgradeCost(item)!!)

        val capped = item.copy(level = Rarity.COMMON.maxLevel)
        assertThat(ItemMath.upgradeCost(capped)).isNull()
        assertThat(ProgressionService.upgradeItem(profileWith(capped), 1)).isEqualTo(PurchaseResult.MaxLevel)
    }

    @Test
    fun `equip replaces the item in the same slot only`() {
        var p = PlayerProfile.starter()
        p = p.copy(inventory = p.inventory + OwnedItem(2, "hunter_bow", Rarity.RARE) + OwnedItem(3, "lucky_ring", Rarity.COMMON), nextItemUid = 4)
        p = ProgressionService.equip(p, 3)
        p = ProgressionService.equip(p, 2)
        assertThat(p.equipped).containsExactly(ItemSlot.WEAPON, 2L, ItemSlot.RING, 3L)
    }

    @Test
    fun `equipped items cannot be sold`() {
        val p = PlayerProfile.starter()
        assertThat(ProgressionService.sell(p, 1)).isEqualTo(p)
    }

    @Test
    fun `every catalog item resolves and has stats`() {
        ItemCatalog.all.forEach { assertThat(it.stats).isNotEmpty() }
        assertThat(ItemCatalog.all.map { it.id }).containsNoDuplicates()
        ItemSlot.entries.forEach { slot -> assertThat(ItemCatalog.all.any { it.slot == slot }).isTrue() }
    }
}

class LootTest {
    @Test
    fun `later stages and bosses drop better rarities`() {
        fun epicPlusRate(stage: Int, boss: Boolean): Double {
            val random = Random(1)
            val n = 20_000
            return (0 until n).count { Loot.rollRarity(random, stage, boss) >= Rarity.EPIC } / n.toDouble()
        }
        assertThat(epicPlusRate(40, false)).isGreaterThan(epicPlusRate(0, false))
        assertThat(epicPlusRate(9, true)).isGreaterThan(epicPlusRate(9, false))
    }
}

class StageGeneratorTest {
    @Test
    fun `stages are deterministic`() {
        assertThat(StageGenerator.generate(17)).isEqualTo(StageGenerator.generate(17))
    }

    @Test
    fun `every tenth stage is a boss with a boss wave last`() {
        (0 until 40).forEach { i ->
            val s = StageGenerator.generate(i)
            assertThat(s.isBoss).isEqualTo(i % 10 == 9)
            assertThat(s.waves.last().hasBoss).isEqualTo(s.isBoss)
            assertThat(s.waves.dropLast(1).none { it.hasBoss }).isTrue()
        }
    }

    @Test
    fun `difficulty and rewards never decrease`() {
        (1 until 60).forEach { i ->
            val prev = StageGenerator.generate(i - 1)
            val cur = StageGenerator.generate(i)
            assertThat(cur.hpMultiplier).isGreaterThan(prev.hpMultiplier)
            assertThat(cur.recommendedPower).isAtLeast(prev.recommendedPower)
            if (!prev.isBoss) assertThat(cur.clearReward).isAtLeast(prev.clearReward)
        }
    }
}

class RunResultTest {
    @Test
    fun `first clear pays full reward, replay pays half, defeat pays none`() {
        val p = PlayerProfile.starter().copy(coins = 0)
        val win = RunResult(0, true, coinsCollected = 10, clearReward = 100, kills = 5, itemDrop = null)

        val first = ProgressionService.applyRunResult(p, win)
        assertThat(first.coins).isEqualTo(110)
        assertThat(first.highestCleared).isEqualTo(0)

        val replay = ProgressionService.applyRunResult(first, win)
        assertThat(replay.coins - first.coins).isEqualTo(60)

        val loss = ProgressionService.applyRunResult(p, win.copy(stageIndex = 0, victory = false))
        assertThat(loss.coins).isEqualTo(10)
        assertThat(loss.highestCleared).isEqualTo(-1)
    }

    @Test
    fun `item drop gets a fresh uid`() {
        val p = PlayerProfile.starter()
        val r = ProgressionService.applyRunResult(p, RunResult(0, true, 0, 0, 0, ItemDrop("lucky_ring", Rarity.EPIC)))
        val added = r.inventory.last()
        assertThat(added.uid).isEqualTo(p.nextItemUid)
        assertThat(r.nextItemUid).isEqualTo(p.nextItemUid + 1)
        assertThat(added.rarity).isEqualTo(Rarity.EPIC)
    }
}

class HeroTest {
    @Test
    fun `ids are unique and the default hero is free`() {
        assertThat(HeroCatalog.all.map { it.id }).containsNoDuplicates()
        assertThat(HeroCatalog.byId(HeroCatalog.DEFAULT_ID)!!.isFree).isTrue()
        assertThat(HeroCatalog.all.count { !it.isFree }).isAtLeast(1)
    }

    @Test
    fun `free heroes are owned, paid heroes are not until bought`() {
        val p = PlayerProfile.starter()
        HeroCatalog.all.forEach { assertThat(p.ownsHero(it.id)).isEqualTo(it.isFree) }
        assertThat(p.ownsHero("no_such_hero")).isFalse()
    }

    @Test
    fun `buying spends coins, owns and selects the hero`() {
        val paid = HeroCatalog.all.first { !it.isFree }
        val p = PlayerProfile.starter().copy(coins = paid.cost + 5)
        val bought = (ProgressionService.buyHero(p, paid.id) as PurchaseResult.Success).profile
        assertThat(bought.coins).isEqualTo(5)
        assertThat(bought.ownsHero(paid.id)).isTrue()
        assertThat(bought.selectedHero).isEqualTo(paid.id)
        assertThat(ProgressionService.buyHero(bought, paid.id)).isEqualTo(PurchaseResult.AlreadyOwned)
    }

    @Test
    fun `cannot buy without coins, unknown or free heroes`() {
        val paid = HeroCatalog.all.first { !it.isFree }
        val poor = PlayerProfile.starter().copy(coins = paid.cost - 1)
        assertThat(ProgressionService.buyHero(poor, paid.id)).isEqualTo(PurchaseResult.NotEnoughCoins)
        assertThat(ProgressionService.buyHero(poor, "no_such_hero")).isEqualTo(PurchaseResult.NotFound)
        assertThat(ProgressionService.buyHero(poor, HeroCatalog.DEFAULT_ID)).isEqualTo(PurchaseResult.AlreadyOwned)
    }

    @Test
    fun `only owned heroes and valid cape colours can be selected`() {
        val p = PlayerProfile.starter()
        val paid = HeroCatalog.all.first { !it.isFree }
        val free = HeroCatalog.all.last { it.isFree }
        assertThat(ProgressionService.selectHero(p, paid.id)).isEqualTo(p)
        assertThat(ProgressionService.selectHero(p, free.id).selectedHero).isEqualTo(free.id)
        assertThat(ProgressionService.selectCapeColor(p, HeroCatalog.CAPE_COLOR_COUNT - 1).capeColor).isEqualTo(HeroCatalog.CAPE_COLOR_COUNT - 1)
        assertThat(ProgressionService.selectCapeColor(p, HeroCatalog.CAPE_COLOR_COUNT)).isEqualTo(p)
        assertThat(ProgressionService.selectCapeColor(p, -1)).isEqualTo(p)
    }

    @Test
    fun `sanitize repairs unknown heroes and old saves`() {
        val broken = PlayerProfile.starter().copy(ownedHeroes = setOf("ghost"), selectedHero = "ghost", capeColor = 99)
        val fixed = ProgressionService.sanitize(broken)
        assertThat(fixed.ownedHeroes).isEmpty()
        assertThat(fixed.selectedHero).isEqualTo(HeroCatalog.DEFAULT_ID)
        assertThat(fixed.capeColor).isEqualTo(HeroCatalog.CAPE_COLOR_COUNT - 1)
    }
}
