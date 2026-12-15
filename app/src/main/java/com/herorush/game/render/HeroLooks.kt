package com.herorush.game.render

import androidx.compose.ui.graphics.Color
import com.herorush.game.progression.HeroCatalog

enum class HairStyle { NONE, SHORT, LONG, BRAIDS, BUNS }
enum class Headwear { PLUME_HELM, WIZARD_HAT, HOOD, WINGED_HELM, NINJA_BAND, TIARA }

/** How one hero is drawn by [HeroPainter]. Every hero shares the round body, cape, feet and orb. */
class HeroLook(
    val bodyLight: Color,
    val bodyMid: Color,
    val bodyDark: Color,
    /** Belt, buckle and shoulder pads. */
    val trim: Color,
    val boots: Color,
    val shoulderPads: Boolean,
    /** true = closed helmet with glowing eyes, false = a visible face. */
    val visor: Boolean,
    val skin: Color = Color(0xFFFFD9B8),
    val eyes: Color,
    val hair: HairStyle = HairStyle.NONE,
    val hairColor: Color = Color.Transparent,
    val headwear: Headwear,
    val headColor: Color,
    val headAccent: Color,
    /** Ninja-style cloth over the lower face. */
    val mask: Boolean = false,
    val orb: Color,
)

class CapeColor(val main: Color, val shade: Color)

object HeroLooks {
    /** Free cape palette, index = [com.herorush.game.progression.PlayerProfile.capeColor]. */
    val capes: List<CapeColor> = listOf(
        CapeColor(Color(0xFFB0304A), Color(0xFF7E1F35)), // crimson
        CapeColor(Color(0xFF2F5FD0), Color(0xFF1F3F8F)), // royal blue
        CapeColor(Color(0xFF2E9E5B), Color(0xFF1E6B3D)), // emerald
        CapeColor(Color(0xFF7B3FC4), Color(0xFF52288A)), // violet
        CapeColor(Color(0xFFE0A526), Color(0xFF9C6F12)), // gold
        CapeColor(Color(0xFF2B2D3A), Color(0xFF15161E)), // night
    ).also { check(it.size == HeroCatalog.CAPE_COLOR_COUNT) }

    private val gold = Color(0xFFFFC94A)

    val byId: Map<String, HeroLook> = mapOf(
        // Boy, orb knight: the original hero.
        "arin" to HeroLook(
            bodyLight = Color(0xFFBFE9FF), bodyMid = Color(0xFF4A8FE7), bodyDark = Color(0xFF1E3D8F),
            trim = gold, boots = Color(0xFF16306E), shoulderPads = true,
            visor = true, eyes = Color(0xFF8FF7FF),
            headwear = Headwear.PLUME_HELM, headColor = Color(0xFF101A36), headAccent = Color(0xFFFF5A6E),
            orb = Color(0xFF7DF9FF),
        ),
        // Girl, apprentice mage.
        "lyra" to HeroLook(
            bodyLight = Color(0xFFE6CCFF), bodyMid = Color(0xFF8E5BD9), bodyDark = Color(0xFF4A2690),
            trim = gold, boots = Color(0xFF3A1F70), shoulderPads = false,
            visor = false, eyes = Color(0xFF3B2160),
            hair = HairStyle.LONG, hairColor = Color(0xFFC2563F),
            headwear = Headwear.WIZARD_HAT, headColor = Color(0xFF3A1F70), headAccent = gold,
            orb = Color(0xFFFF9BF5),
        ),
        // Boy, forest ranger.
        "kai" to HeroLook(
            bodyLight = Color(0xFFC8F2B0), bodyMid = Color(0xFF4E9F45), bodyDark = Color(0xFF235A27),
            trim = Color(0xFF8A5A2B), boots = Color(0xFF4A2F17), shoulderPads = false,
            visor = false, skin = Color(0xFFE3A878), eyes = Color(0xFF2A1B10),
            hair = HairStyle.SHORT, hairColor = Color(0xFF5B3A1E),
            headwear = Headwear.HOOD, headColor = Color(0xFF2F6B31), headAccent = Color(0xFF1E4A20),
            orb = Color(0xFFB2FF59),
        ),
        // Girl, winged guardian.
        "mira" to HeroLook(
            bodyLight = Color(0xFFFFFFFF), bodyMid = Color(0xFFB8C4D6), bodyDark = Color(0xFF5E6B82),
            trim = gold, boots = Color(0xFF39445C), shoulderPads = true,
            visor = false, eyes = Color(0xFF1F4E8C),
            hair = HairStyle.BRAIDS, hairColor = Color(0xFFFFD86B),
            headwear = Headwear.WINGED_HELM, headColor = Color(0xFFD7DEEA), headAccent = Color(0xFFFFFFFF),
            orb = Color(0xFFFFF59D),
        ),
        // Boy, shadow ninja.
        "zeph" to HeroLook(
            bodyLight = Color(0xFF7A7FA8), bodyMid = Color(0xFF34385A), bodyDark = Color(0xFF15172A),
            trim = Color(0xFFE53950), boots = Color(0xFF0E0F1C), shoulderPads = false,
            visor = false, skin = Color(0xFFF1C49C), eyes = Color(0xFF111111),
            hair = HairStyle.SHORT, hairColor = Color(0xFF16161E),
            headwear = Headwear.NINJA_BAND, headColor = Color(0xFFE53950), headAccent = Color(0xFFB0213A),
            mask = true,
            orb = Color(0xFFFF5A8A),
        ),
        // Girl, star princess.
        "nova" to HeroLook(
            bodyLight = Color(0xFFFFFFFF), bodyMid = Color(0xFFFFB3D9), bodyDark = Color(0xFFC2558E),
            trim = gold, boots = Color(0xFF8A2E62), shoulderPads = false,
            visor = false, eyes = Color(0xFF5A2048),
            hair = HairStyle.BUNS, hairColor = Color(0xFFFF8FC8),
            headwear = Headwear.TIARA, headColor = gold, headAccent = Color(0xFF7DF9FF),
            orb = Color(0xFFFFE066),
        ),
    )

    fun of(id: String): HeroLook = byId[id] ?: byId.getValue(HeroCatalog.DEFAULT_ID)
    fun cape(index: Int): CapeColor = capes[index.coerceIn(0, capes.size - 1)]
}
