package com.herorush.game.ui.i18n

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.herorush.game.R
import com.herorush.game.progression.ChapterTheme
import com.herorush.game.progression.ItemSlot
import com.herorush.game.progression.Rarity
import com.herorush.game.progression.RunPerk
import com.herorush.game.progression.StatModifier
import com.herorush.game.progression.StatType
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Maps game data (pure-Kotlin tables in `progression/`) to string resources.
 * Enums use exhaustive `when`, so a new entry fails to compile until it has a name.
 * Id tables are checked against their catalogs by `GameTextTest`.
 */
object GameText {
    val itemNames: Map<String, Int> = mapOf(
        "sling" to R.string.item_sling,
        "hunter_bow" to R.string.item_hunter_bow,
        "star_staff" to R.string.item_star_staff,
        "leather_vest" to R.string.item_leather_vest,
        "iron_plate" to R.string.item_iron_plate,
        "dragon_scale" to R.string.item_dragon_scale,
        "lucky_ring" to R.string.item_lucky_ring,
        "gold_seal" to R.string.item_gold_seal,
        "fury_band" to R.string.item_fury_band,
    )

    val upgradeNames: Map<String, Int> = mapOf(
        "power" to R.string.upgrade_power,
        "defense" to R.string.upgrade_defense,
        "attack_speed" to R.string.upgrade_attack_speed,
        "vitality" to R.string.upgrade_vitality,
        "crit_chance" to R.string.upgrade_crit_chance,
        "crit_damage" to R.string.upgrade_crit_damage,
        "greed" to R.string.upgrade_greed,
    )

    val heroNames: Map<String, Int> = mapOf(
        "arin" to R.string.hero_arin,
        "lyra" to R.string.hero_lyra,
        "kai" to R.string.hero_kai,
        "mira" to R.string.hero_mira,
        "zeph" to R.string.hero_zeph,
        "nova" to R.string.hero_nova,
    )

    val heroTaglines: Map<String, Int> = mapOf(
        "arin" to R.string.hero_arin_tagline,
        "lyra" to R.string.hero_lyra_tagline,
        "kai" to R.string.hero_kai_tagline,
        "mira" to R.string.hero_mira_tagline,
        "zeph" to R.string.hero_zeph_tagline,
        "nova" to R.string.hero_nova_tagline,
    )
}

@StringRes
fun StatType.nameRes(): Int = when (this) {
    StatType.ATTACK -> R.string.stat_attack
    StatType.DEFENSE -> R.string.stat_defense
    StatType.ATTACK_SPEED -> R.string.stat_attack_speed
    StatType.MAX_HP -> R.string.stat_max_hp
    StatType.CRIT_CHANCE -> R.string.stat_crit_chance
    StatType.CRIT_DAMAGE -> R.string.stat_crit_damage
    StatType.COIN_BONUS -> R.string.stat_coin_bonus
}

@StringRes
fun Rarity.nameRes(): Int = when (this) {
    Rarity.COMMON -> R.string.rarity_common
    Rarity.RARE -> R.string.rarity_rare
    Rarity.EPIC -> R.string.rarity_epic
    Rarity.LEGENDARY -> R.string.rarity_legendary
}

@StringRes
fun ItemSlot.nameRes(): Int = when (this) {
    ItemSlot.WEAPON -> R.string.slot_weapon
    ItemSlot.ARMOR -> R.string.slot_armor
    ItemSlot.RING -> R.string.slot_ring
}

@StringRes
fun ChapterTheme.nameRes(): Int = when (this) {
    ChapterTheme.MEADOW -> R.string.theme_meadow
    ChapterTheme.DESERT -> R.string.theme_desert
    ChapterTheme.GLACIER -> R.string.theme_glacier
    ChapterTheme.VOLCANO -> R.string.theme_volcano
}

@StringRes
fun RunPerk.titleRes(): Int = when (this) {
    RunPerk.POWER_SHOT -> R.string.perk_power_shot
    RunPerk.RAPID_FIRE -> R.string.perk_rapid_fire
    RunPerk.MULTISHOT -> R.string.perk_multishot
    RunPerk.PIERCE -> R.string.perk_pierce
    RunPerk.LUCKY -> R.string.perk_lucky
    RunPerk.SECOND_WIND -> R.string.perk_second_wind
    RunPerk.FROST -> R.string.perk_frost
}

@StringRes
fun RunPerk.descriptionRes(): Int = when (this) {
    RunPerk.POWER_SHOT -> R.string.perk_power_shot_desc
    RunPerk.RAPID_FIRE -> R.string.perk_rapid_fire_desc
    RunPerk.MULTISHOT -> R.string.perk_multishot_desc
    RunPerk.PIERCE -> R.string.perk_pierce_desc
    RunPerk.LUCKY -> R.string.perk_lucky_desc
    RunPerk.SECOND_WIND -> R.string.perk_second_wind_desc
    RunPerk.FROST -> R.string.perk_frost_desc
}

/** Name for an id-keyed table; falls back to the raw id so a missing entry is visible, not a crash. */
@Composable
private fun nameFrom(table: Map<String, Int>, id: String): String = table[id]?.let { stringResource(it) } ?: id

@Composable fun itemName(id: String) = nameFrom(GameText.itemNames, id)
@Composable fun upgradeName(id: String) = nameFrom(GameText.upgradeNames, id)
@Composable fun heroName(id: String) = nameFrom(GameText.heroNames, id)
@Composable fun heroTagline(id: String) = nameFrom(GameText.heroTaglines, id)

/** "15%" in English, "%15" in Turkish. */
@Composable
fun percentText(number: String): String = stringResource(R.string.percent_value, number)

/** Formats a final stat value: "46", "2.40/s", "15%". */
@Composable
fun formatStat(type: StatType, value: Double): String = when {
    type.isPercent -> percentText((value * 100).roundToInt().toString())
    type == StatType.ATTACK_SPEED -> stringResource(R.string.per_second_value, String.format(Locale.US, "%.2f", value))
    else -> value.roundToInt().toString()
}

/** "+4 Attack", "+2% Crit Chance", "+3 +5% Attack". */
@Composable
fun describeModifier(m: StatModifier): String {
    val parts = ArrayList<String>(2)
    if (m.flat != 0.0) {
        parts += "+" + if (m.stat.isPercent) percentText(formatNumber(m.flat * 100)) else formatNumber(m.flat)
    }
    if (m.percent != 0.0) parts += "+" + percentText(formatNumber(m.percent * 100))
    return stringResource(R.string.bonus_line, parts.joinToString(" "), stringResource(m.stat.nameRes()))
}

fun formatNumber(v: Double): String =
    if (v >= 10 || v == v.roundToInt().toDouble()) v.roundToInt().toString()
    else String.format(Locale.US, "%.1f", v)
