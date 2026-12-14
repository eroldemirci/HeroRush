package com.herorush.game.progression

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** An item reward that has not been given a uid yet. */
@Serializable
data class ItemDrop(val defId: String, val rarity: Rarity)

object Loot {
    /** Later stages and bosses shift weight from COMMON to the better rarities. */
    fun rarityWeights(stageIndex: Int, isBoss: Boolean): DoubleArray {
        val luck = 1.0 + stageIndex * 0.05 + if (isBoss) 1.5 else 0.0
        return DoubleArray(Rarity.entries.size) { i ->
            val r = Rarity.entries[i]
            if (r == Rarity.COMMON) r.dropWeight.toDouble() else r.dropWeight * luck
        }
    }

    fun rollRarity(random: Random, stageIndex: Int, isBoss: Boolean): Rarity {
        val weights = rarityWeights(stageIndex, isBoss)
        var roll = random.nextDouble() * weights.sum()
        for (i in weights.indices) {
            roll -= weights[i]
            if (roll < 0) return Rarity.entries[i]
        }
        return Rarity.entries.last()
    }

    fun roll(random: Random, stageIndex: Int, isBoss: Boolean): ItemDrop {
        val def = ItemCatalog.all[random.nextInt(ItemCatalog.all.size)]
        return ItemDrop(def.id, rollRarity(random, stageIndex, isBoss))
    }
}
