package com.herorush.game.progression

/**
 * In-run upgrades picked between waves. They reset after every run (roguelite layer).
 * Title/description live in string resources (`ui/i18n/GameText.kt`); keep them in step with `GameWorld.applyPerk`.
 */
enum class RunPerk(val icon: String, val color: Long, val maxStacks: Int) {
    POWER_SHOT("🗡️", 0xFFFF7043, 10),
    RAPID_FIRE("⚡", 0xFFFFD54F, 10),
    MULTISHOT("✴️", 0xFF4FC3F7, 3),
    PIERCE("➶", 0xFFB388FF, 3),
    LUCKY("🎯", 0xFFFF8A80, 5),
    SECOND_WIND("💚", 0xFF69F0AE, 99),
    FROST("❄️", 0xFF80D8FF, 3),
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
