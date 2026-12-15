package com.herorush.game.progression

import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToLong

@Serializable
enum class Rarity(
    val color: Long,
    val statMultiplier: Double,
    val maxLevel: Int,
    val costMultiplier: Double,
    val dropWeight: Int,
) {
    COMMON(0xFFB0BEC5, 1.0, 10, 1.0, 60),
    RARE(0xFF4FC3F7, 1.5, 20, 1.6, 28),
    EPIC(0xFFB388FF, 2.2, 30, 2.5, 10),
    LEGENDARY(0xFFFFC94A, 3.2, 40, 4.0, 2),
}

@Serializable
enum class ItemSlot { WEAPON, ARMOR, RING }

/** Stat a item gives at rarity COMMON, level 1. */
data class ItemStatLine(val stat: StatType, val flat: Double = 0.0, val percent: Double = 0.0)

/** Display name: string resource `item_<id>` (see `ui/i18n/GameText.kt`). */
data class ItemDef(val id: String, val icon: String, val slot: ItemSlot, val stats: List<ItemStatLine>)

/** An item instance the player owns. Only ids and numbers are saved; definitions live in code. */
@Serializable
data class OwnedItem(val uid: Long, val defId: String, val rarity: Rarity, val level: Int = 1) {
    val def: ItemDef get() = ItemCatalog.byId(defId)
    val isMaxLevel: Boolean get() = level >= rarity.maxLevel
}

object ItemCatalog {
    val all: List<ItemDef> = listOf(
        ItemDef("sling", "🪃", ItemSlot.WEAPON, listOf(ItemStatLine(StatType.ATTACK, flat = 4.0))),
        ItemDef("hunter_bow", "🏹", ItemSlot.WEAPON, listOf(
            ItemStatLine(StatType.ATTACK, flat = 3.0), ItemStatLine(StatType.ATTACK_SPEED, percent = 0.05),
        )),
        ItemDef("star_staff", "🪄", ItemSlot.WEAPON, listOf(
            ItemStatLine(StatType.ATTACK, flat = 5.0), ItemStatLine(StatType.CRIT_DAMAGE, flat = 0.05),
        )),
        ItemDef("leather_vest", "🦺", ItemSlot.ARMOR, listOf(
            ItemStatLine(StatType.DEFENSE, flat = 4.0), ItemStatLine(StatType.MAX_HP, flat = 15.0),
        )),
        ItemDef("iron_plate", "🛡️", ItemSlot.ARMOR, listOf(ItemStatLine(StatType.DEFENSE, flat = 7.0))),
        ItemDef("dragon_scale", "🐉", ItemSlot.ARMOR, listOf(
            ItemStatLine(StatType.MAX_HP, flat = 30.0), ItemStatLine(StatType.DEFENSE, flat = 3.0),
        )),
        ItemDef("lucky_ring", "💍", ItemSlot.RING, listOf(ItemStatLine(StatType.CRIT_CHANCE, flat = 0.02))),
        ItemDef("gold_seal", "🪙", ItemSlot.RING, listOf(ItemStatLine(StatType.COIN_BONUS, flat = 0.05))),
        ItemDef("fury_band", "🔥", ItemSlot.RING, listOf(
            ItemStatLine(StatType.CRIT_DAMAGE, flat = 0.08), ItemStatLine(StatType.ATTACK, percent = 0.02),
        )),
    )

    private val byId = all.associateBy { it.id }

    fun byId(id: String): ItemDef = byId[id] ?: error("Unknown item id: $id")
    fun contains(id: String) = id in byId
}

object ItemMath {
    /** Each level adds 15% of the level-1 value. */
    const val LEVEL_STAT_GROWTH = 0.15
    const val UPGRADE_BASE_COST = 30.0
    const val UPGRADE_COST_GROWTH = 1.2
    const val SELL_BASE = 15.0

    fun scale(rarity: Rarity, level: Int): Double = rarity.statMultiplier * (1.0 + LEVEL_STAT_GROWTH * (level - 1))

    fun modifiers(item: OwnedItem, level: Int = item.level): List<StatModifier> {
        val k = scale(item.rarity, level)
        return item.def.stats.map { StatModifier(it.stat, flat = it.flat * k, percent = it.percent * k) }
    }

    /** Cost to go from the current level to the next, or null at max level. */
    fun upgradeCost(item: OwnedItem): Long? =
        if (item.isMaxLevel) null
        else (UPGRADE_BASE_COST * item.rarity.costMultiplier * UPGRADE_COST_GROWTH.pow(item.level - 1)).roundToLong()

    fun sellValue(item: OwnedItem): Long = (SELL_BASE * item.rarity.costMultiplier * item.level).roundToLong()
}
