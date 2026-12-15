package com.herorush.game.progression

import kotlin.math.max
import kotlin.math.roundToLong

sealed interface PurchaseResult {
    data class Success(val profile: PlayerProfile) : PurchaseResult
    data object NotEnoughCoins : PurchaseResult
    data object MaxLevel : PurchaseResult
    data object NotFound : PurchaseResult
    data object AlreadyOwned : PurchaseResult
}

/**
 * Pure functions over [PlayerProfile]. Every meta-progression rule lives here so it can be unit tested
 * without Android. The UI/ViewModel only calls these and persists the returned profile.
 */
object ProgressionService {

    fun equippedItems(profile: PlayerProfile): List<OwnedItem> =
        profile.equipped.values.mapNotNull { profile.item(it) }

    fun heroStats(profile: PlayerProfile, equippedOverride: List<OwnedItem>? = null): Stats {
        val mods = buildList {
            MetaUpgrades.all.forEach { add(it.modifier(profile.levelOf(it))) }
            (equippedOverride ?: equippedItems(profile)).forEach { addAll(ItemMath.modifiers(it)) }
        }
        return StatCalculator.compute(Balance.BASE_STATS, mods)
    }

    fun power(profile: PlayerProfile): Int = Balance.powerScore(heroStats(profile))

    /** Power if [uid] were equipped instead of the current item in its slot. */
    fun powerIfEquipped(profile: PlayerProfile, uid: Long): Int {
        val item = profile.item(uid) ?: return power(profile)
        val others = equippedItems(profile).filter { it.def.slot != item.def.slot }
        return Balance.powerScore(heroStats(profile, others + item))
    }

    fun buyMetaUpgrade(profile: PlayerProfile, id: String): PurchaseResult {
        val def = MetaUpgrades.byId(id) ?: return PurchaseResult.NotFound
        val level = profile.levelOf(def)
        if (level >= def.maxLevel) return PurchaseResult.MaxLevel
        val cost = def.cost(level)
        if (profile.coins < cost) return PurchaseResult.NotEnoughCoins
        return PurchaseResult.Success(
            profile.copy(coins = profile.coins - cost, metaLevels = profile.metaLevels + (id to level + 1)),
        )
    }

    fun upgradeItem(profile: PlayerProfile, uid: Long): PurchaseResult {
        val item = profile.item(uid) ?: return PurchaseResult.NotFound
        val cost = ItemMath.upgradeCost(item) ?: return PurchaseResult.MaxLevel
        if (profile.coins < cost) return PurchaseResult.NotEnoughCoins
        val upgraded = item.copy(level = item.level + 1)
        return PurchaseResult.Success(
            profile.copy(coins = profile.coins - cost, inventory = profile.inventory.map { if (it.uid == uid) upgraded else it }),
        )
    }

    fun equip(profile: PlayerProfile, uid: Long): PlayerProfile {
        val item = profile.item(uid) ?: return profile
        return profile.copy(equipped = profile.equipped + (item.def.slot to uid))
    }

    /** Sells an unequipped item. Equipped items cannot be sold. */
    fun sell(profile: PlayerProfile, uid: Long): PlayerProfile {
        val item = profile.item(uid) ?: return profile
        if (profile.isEquipped(uid)) return profile
        return profile.copy(coins = profile.coins + ItemMath.sellValue(item), inventory = profile.inventory - item)
    }

    /** Buys a hero and selects it. */
    fun buyHero(profile: PlayerProfile, id: String): PurchaseResult {
        val def = HeroCatalog.byId(id) ?: return PurchaseResult.NotFound
        if (profile.ownsHero(id)) return PurchaseResult.AlreadyOwned
        if (profile.coins < def.cost) return PurchaseResult.NotEnoughCoins
        return PurchaseResult.Success(
            profile.copy(coins = profile.coins - def.cost, ownedHeroes = profile.ownedHeroes + id, selectedHero = id),
        )
    }

    /** Selects an owned hero; anything else leaves the profile unchanged. */
    fun selectHero(profile: PlayerProfile, id: String): PlayerProfile =
        if (profile.ownsHero(id)) profile.copy(selectedHero = id) else profile

    fun selectCapeColor(profile: PlayerProfile, index: Int): PlayerProfile =
        if (index in 0 until HeroCatalog.CAPE_COLOR_COUNT) profile.copy(capeColor = index) else profile

    /** Repairs a loaded profile: unknown heroes (e.g. from a newer build) fall back to the default. */
    fun sanitize(profile: PlayerProfile): PlayerProfile = profile.copy(
        inventory = profile.inventory.filter { ItemCatalog.contains(it.defId) },
        ownedHeroes = profile.ownedHeroes.filter { HeroCatalog.contains(it) }.toSet(),
        selectedHero = if (profile.ownsHero(profile.selectedHero)) profile.selectedHero else HeroCatalog.DEFAULT_ID,
        capeColor = profile.capeColor.coerceIn(0, HeroCatalog.CAPE_COLOR_COUNT - 1),
    )

    fun isFirstClear(profile: PlayerProfile, stageIndex: Int) = stageIndex > profile.highestCleared

    /** Clear reward actually paid: full on first clear, reduced on replays, nothing on defeat. */
    fun clearCoins(result: RunResult, firstClear: Boolean): Long = when {
        !result.victory -> 0
        firstClear -> result.clearReward
        else -> (result.clearReward * Balance.REPLAY_REWARD_FACTOR).roundToLong()
    }

    fun applyRunResult(profile: PlayerProfile, result: RunResult): PlayerProfile {
        val firstClear = isFirstClear(profile, result.stageIndex)
        var inventory = profile.inventory
        var nextUid = profile.nextItemUid
        result.itemDrop?.takeIf { ItemCatalog.contains(it.defId) }?.let {
            inventory = inventory + OwnedItem(nextUid, it.defId, it.rarity)
            nextUid++
        }
        return profile.copy(
            coins = profile.coins + result.coinsCollected + clearCoins(result, firstClear),
            highestCleared = if (result.victory) max(profile.highestCleared, result.stageIndex) else profile.highestCleared,
            inventory = inventory,
            nextItemUid = nextUid,
            totalKills = profile.totalKills + result.kills,
        )
    }
}
