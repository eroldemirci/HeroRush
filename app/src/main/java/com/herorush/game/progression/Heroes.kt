package com.herorush.game.progression

/**
 * A playable character. Purely cosmetic: every hero has the same stats, so the choice never changes
 * balance. Free heroes ([cost] = 0) are always owned; the others are bought once with coins.
 * Name and tagline: string resources `hero_<id>` / `hero_<id>_tagline`; look: `render/HeroLooks.kt`.
 * Ids are persisted in [PlayerProfile]: add new heroes, never rename or remove one.
 */
data class HeroDef(val id: String, val cost: Long) {
    val isFree: Boolean get() = cost == 0L
}

object HeroCatalog {
    const val DEFAULT_ID = "arin"

    val all: List<HeroDef> = listOf(
        HeroDef("arin", cost = 0),
        HeroDef("lyra", cost = 0),
        HeroDef("kai", cost = 800),
        HeroDef("mira", cost = 2_500),
        HeroDef("zeph", cost = 6_000),
        HeroDef("nova", cost = 15_000),
    )

    /** Number of cape colours the player can pick from (free). Colours live in `render/HeroLooks.kt`. */
    const val CAPE_COLOR_COUNT = 6

    private val byId = all.associateBy { it.id }

    fun byId(id: String): HeroDef? = byId[id]
    fun contains(id: String) = id in byId
}
