package com.herorush.game.ui.heroes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herorush.game.R
import com.herorush.game.progression.HeroCatalog
import com.herorush.game.progression.HeroDef
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.render.HeroLooks
import com.herorush.game.render.HeroPainter
import com.herorush.game.ui.components.CoinIcon
import com.herorush.game.ui.components.GameButton
import com.herorush.game.ui.components.ShadowText
import com.herorush.game.ui.components.compact
import com.herorush.game.ui.components.rememberAnimationTime
import com.herorush.game.ui.i18n.heroName
import com.herorush.game.ui.i18n.heroTagline
import com.herorush.game.ui.theme.GameColors
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Character customisation: pick a hero (some are bought with coins) and a free cape colour.
 * Tapping a card previews that hero; owned heroes are also selected right away.
 */
@Composable
fun HeroesTab(
    profile: PlayerProfile,
    onBuy: (String) -> Boolean,
    onSelect: (String) -> Unit,
    onCape: (Int) -> Unit,
) {
    var previewId by rememberSaveable { mutableStateOf(profile.selectedHero) }
    val preview = HeroCatalog.byId(previewId) ?: HeroCatalog.all.first()
    val painters = remember(profile.capeColor) {
        HeroCatalog.all.associate { it.id to HeroPainter(HeroLooks.of(it.id), HeroLooks.cape(profile.capeColor)) }
    }
    val time by rememberAnimationTime()
    val bounce = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.heroes_title), color = GameColors.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black, style = ShadowText)
        Spacer(Modifier.height(8.dp))

        // Big preview on a pedestal.
        val owned = profile.ownsHero(preview.id)
        Box(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(GameColors.PanelLight, GameColors.Panel))),
        ) {
            val painter = painters.getValue(preview.id)
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = if (owned) 1f else LOCKED_ALPHA }) {
                val cx = size.width / 2f
                val cy = size.height * 0.64f
                val s = size.height / 290f
                drawOval(
                    Brush.radialGradient(listOf(GameColors.Gold.copy(alpha = 0.5f), Color.Transparent), center = Offset(cx, cy + 50f * s), radius = 120f * s),
                    topLeft = Offset(cx - 120f * s, cy + 20f * s), size = Size(240f * s, 60f * s),
                )
                drawHero(painter, cx, cy, s, time)
            }
            if (!owned) {
                Text("🔒", fontSize = 26.sp, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(heroName(preview.id), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, style = ShadowText)
        Text(heroTagline(preview.id), color = GameColors.TextDim, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        HeroAction(
            def = preview,
            owned = owned,
            selected = profile.selectedHero == preview.id,
            coins = profile.coins,
            onSelect = { onSelect(preview.id) },
            onBuy = {
                if (onBuy(preview.id)) {
                    scope.launch {
                        bounce.snapTo(1.08f)
                        bounce.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
                    }
                }
            },
        )

        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.cape_color), color = GameColors.TextDim, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroLooks.capes.forEachIndexed { i, cape ->
                val chosen = i == profile.capeColor
                val scale by animateFloatAsState(if (chosen) 1.15f else 1f, spring(dampingRatio = 0.45f), label = "cape")
                Box(
                    Modifier
                        .size(36.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(cape.main, cape.shade)))
                        .border(if (chosen) 3.dp else 1.5.dp, if (chosen) GameColors.Gold else Color.White.copy(alpha = 0.3f), CircleShape)
                        .clickable { onCape(i) },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        HeroCatalog.all.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { def ->
                    HeroCard(
                        def = def,
                        painter = painters.getValue(def.id),
                        time = { time },
                        owned = profile.ownsHero(def.id),
                        selected = profile.selectedHero == def.id,
                        previewed = previewId == def.id,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            previewId = def.id
                            if (profile.ownsHero(def.id)) onSelect(def.id)
                        },
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(stringResource(R.string.heroes_note), color = GameColors.TextDim, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HeroAction(def: HeroDef, owned: Boolean, selected: Boolean, coins: Long, onSelect: () -> Unit, onBuy: () -> Unit) {
    val modifier = Modifier.fillMaxWidth(0.6f)
    when {
        selected -> GameButton(stringResource(R.string.selected), {}, modifier, enabled = false)
        owned -> GameButton(stringResource(R.string.select), onSelect, modifier)
        else -> GameButton(
            def.cost.compact(), onBuy, modifier,
            enabled = coins >= def.cost, color = GameColors.Gold, shade = GameColors.GoldDark,
            leading = { CoinIcon(18.dp) },
        )
    }
}

@Composable
private fun HeroCard(
    def: HeroDef,
    painter: HeroPainter,
    time: () -> Float,
    owned: Boolean,
    selected: Boolean,
    previewed: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(if (previewed) 1.05f else 1f, spring(dampingRatio = 0.5f), label = "heroCard")
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (previewed) GameColors.PanelLight else GameColors.Panel)
            .border(2.dp, if (selected) GameColors.Gold else if (previewed) Color.White.copy(alpha = 0.5f) else GameColors.Stroke, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(96.dp)) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = if (owned) 1f else LOCKED_ALPHA }) {
                val s = size.height / 230f
                // Only the selected or previewed hero moves; the rest stand still (cheaper, calmer grid).
                val t = if (selected || previewed) time() else STILL_TIME
                drawHero(painter, size.width / 2f, size.height * 0.70f, s, t)
            }
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 6.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(GameColors.Green),
                    contentAlignment = Alignment.Center,
                ) { Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black) }
            }
        }
        Text(heroName(def.id), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
        if (owned) {
            Spacer(Modifier.height(18.dp))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(18.dp)) {
                Text("🔒", fontSize = 11.sp)
                Spacer(Modifier.width(3.dp))
                CoinIcon(13.dp)
                Spacer(Modifier.width(3.dp))
                Text(def.cost.compact(), color = GameColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private const val LOCKED_ALPHA = 0.5f

/** Animation time for heroes that stand still: eyes open, cape at rest. */
private const val STILL_TIME = 1f

/** Draws [painter] at screen point (x, y) with world scale [s]. */
private fun DrawScope.drawHero(painter: HeroPainter, x: Float, y: Float, s: Float, time: Float) {
    withTransform({ scale(s, s, pivot = Offset.Zero) }) {
        painter.draw(this, x / s, y / s, time, recoil = 0f, hurt = 0f, tilt = sin(time * 0.8f) * 0.25f)
    }
}
