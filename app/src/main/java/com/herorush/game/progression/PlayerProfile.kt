package com.herorush.game.progression

import kotlinx.serialization.Serializable

/** Everything that survives between runs. Saved as JSON; add fields with defaults only. */
@Serializable
data class PlayerProfile(
    val coins: Long = 0,
    val metaLevels: Map<String, Int> = emptyMap(),
    val inventory: List<OwnedItem> = emptyList(),
    val equipped: Map<ItemSlot, Long> = emptyMap(),
    val highestCleared: Int = -1,
    val nextItemUid: Long = 1,
    val totalKills: Long = 0,
    /** Bought heroes. Free heroes are owned without being listed here. */
    val ownedHeroes: Set<String> = emptySet(),
    val selectedHero: String = HeroCatalog.DEFAULT_ID,
    val capeColor: Int = 0,
) {
    /** The furthest stage the player may start. */
    val nextStage: Int get() = highestCleared + 1

    fun levelOf(def: MetaUpgradeDef): Int = metaLevels[def.id] ?: 0
    fun item(uid: Long): OwnedItem? = inventory.firstOrNull { it.uid == uid }
    fun isEquipped(uid: Long): Boolean = equipped.containsValue(uid)
    fun canPlay(stageIndex: Int): Boolean = stageIndex in 0..nextStage
    fun ownsHero(id: String): Boolean = HeroCatalog.byId(id)?.let { it.isFree || id in ownedHeroes } ?: false

    companion object {
        fun starter() = PlayerProfile(
            coins = 100,
            inventory = listOf(OwnedItem(uid = 1, defId = "sling", rarity = Rarity.COMMON)),
            equipped = mapOf(ItemSlot.WEAPON to 1L),
            nextItemUid = 2,
        )
    }
}

/** What a finished run hands back to the meta layer. */
@Serializable
data class RunResult(
    val stageIndex: Int,
    val victory: Boolean,
    val coinsCollected: Long,
    val clearReward: Long,
    val kills: Int,
    val itemDrop: ItemDrop?,
)
