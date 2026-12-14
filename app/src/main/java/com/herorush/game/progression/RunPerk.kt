package com.herorush.game.progression

/** In-run upgrades picked between waves. They reset after every run (roguelite layer). */
enum class RunPerk(val title: String, val description: String, val icon: String, val color: Long, val maxStacks: Int) {
    POWER_SHOT("Keskin Atış", "+%25 hasar", "🗡️", 0xFFFF7043, 10),
    RAPID_FIRE("Seri Atış", "+%20 saldırı hızı", "⚡", 0xFFFFD54F, 10),
    MULTISHOT("Çoklu Atış", "+1 mermi", "✴️", 0xFF4FC3F7, 3),
    PIERCE("Delici Ok", "Mermiler +1 düşmanı deler", "➶", 0xFFB388FF, 3),
    LUCKY("Şanslı Göz", "+%10 kritik şansı", "🎯", 0xFFFF8A80, 5),
    SECOND_WIND("İkinci Nefes", "%40 can yenile, +%10 maks can", "💚", 0xFF69F0AE, 99),
    FROST("Buz Aurası", "Düşmanlar %15 yavaşlar", "❄️", 0xFF80D8FF, 3),
}

/** Mutable bag of run-only bonuses; owned by the GameWorld. */
class RunModifiers {
    var damageMult = 1.0
    var fireRateMult = 1.0
    var extraShots = 0
    var pierce = 0
    var bonusCritChance = 0.0
    var slow = 0.0
    val stacks = IntArray(RunPerk.entries.size)

    fun stacksOf(perk: RunPerk) = stacks[perk.ordinal]
    fun canTake(perk: RunPerk) = stacks[perk.ordinal] < perk.maxStacks
}
