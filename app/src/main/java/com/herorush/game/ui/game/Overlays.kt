package com.herorush.game.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herorush.game.R
import com.herorush.game.progression.OwnedItem
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.RunModifiers
import com.herorush.game.progression.RunPerk
import com.herorush.game.progression.RunResult
import com.herorush.game.progression.StageDef
import com.herorush.game.ui.components.CoinIcon
import com.herorush.game.ui.components.GameButton
import com.herorush.game.ui.components.ItemTile
import com.herorush.game.ui.components.ShadowText
import com.herorush.game.ui.components.compact
import com.herorush.game.ui.components.darken
import com.herorush.game.ui.components.rarityColor
import com.herorush.game.ui.i18n.descriptionRes
import com.herorush.game.ui.i18n.itemName
import com.herorush.game.ui.i18n.nameRes
import com.herorush.game.ui.i18n.titleRes
import com.herorush.game.ui.theme.GameColors
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun PerkPicker(wave: Int, choices: List<RunPerk>, mods: RunModifiers, onPick: (RunPerk) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text(stringResource(R.string.wave_cleared), color = GameColors.Gold, fontSize = 30.sp, fontWeight = FontWeight.Black, style = ShadowText)
            Text(stringResource(R.string.pick_a_power), color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(bottom = 20.dp))
            choices.forEachIndexed { i, perk ->
                PerkCard(perk, mods.stacksOf(perk), delayMs = i * 110L, key = wave, onPick = { onPick(perk) })
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun PerkCard(perk: RunPerk, stacks: Int, delayMs: Long, key: Int, onPick: () -> Unit) {
    val appear = remember(key, perk) { Animatable(0f) }
    LaunchedEffect(key, perk) {
        delay(delayMs)
        appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
    }
    val color = Color(perk.color)
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = (1f - appear.value) * 260f
                alpha = appear.value.coerceIn(0f, 1f)
                val s = 0.85f + 0.15f * appear.value
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(color.darken(0.55f), GameColors.Panel)))
            .border(2.dp, color.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .clickable(onClick = onPick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(color, color.darken(0.5f)))),
            contentAlignment = Alignment.Center,
        ) { Text(perk.icon, fontSize = 26.sp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(perk.titleRes()), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, style = ShadowText)
            Text(stringResource(perk.descriptionRes()), color = GameColors.TextDim, fontSize = 14.sp)
        }
        if (stacks > 0) {
            Text("x$stacks", color = color, fontSize = 16.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun ResultPanel(
    result: RunResult,
    stage: StageDef,
    firstClear: Boolean,
    power: Int,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
    onUpgrade: () -> Unit,
) {
    val clearCoins = ProgressionService.clearCoins(result, firstClear)
    val total = result.coinsCollected + clearCoins
    val panel = remember { Animatable(0f) }
    val counter = remember { Animatable(0f) }
    val itemReveal = remember { Animatable(0f) }
    LaunchedEffect(result) {
        panel.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f))
        counter.animateTo(total.toFloat(), tween(900, easing = FastOutSlowInEasing))
        if (result.itemDrop != null) {
            delay(150)
            itemReveal.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 220f))
        }
    }
    val transition = rememberInfiniteTransition(label = "rays")
    val rayAngle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "rayAngle")
    val accent = if (result.victory) GameColors.Gold else GameColors.Red

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        if (result.victory) {
            val rays = remember { Path() }
            Canvas(Modifier.size(520.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                rotate(rayAngle, pivot = c) {
                    for (i in 0 until 12) {
                        val a0 = Math.toRadians(i * 30.0).toFloat()
                        val a1 = Math.toRadians(i * 30.0 + 13.0).toFloat()
                        rays.reset()
                        rays.moveTo(c.x, c.y)
                        rays.lineTo(c.x + cos(a0) * r, c.y + sin(a0) * r)
                        rays.lineTo(c.x + cos(a1) * r, c.y + sin(a1) * r)
                        rays.close()
                        drawPath(rays, Brush.radialGradient(listOf(GameColors.Gold.copy(alpha = 0.35f), Color.Transparent), center = c, radius = r))
                    }
                }
            }
        }
        Column(
            Modifier
                .padding(24.dp)
                .graphicsLayer {
                    val s = 0.6f + 0.4f * panel.value
                    scaleX = s; scaleY = s
                    alpha = panel.value.coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(24.dp))
                .background(GameColors.Panel)
                .border(3.dp, accent, RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(if (result.victory) R.string.victory else R.string.defeat),
                color = accent, fontSize = 40.sp, fontWeight = FontWeight.Black, style = ShadowText,
            )
            Text(stringResource(R.string.result_summary, stage.label, pluralStringResource(R.plurals.enemy_count, result.kills, result.kills)), color = GameColors.TextDim, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinIcon(30.dp)
                Spacer(Modifier.width(8.dp))
                Text("+" + counter.value.toLong().compact(), color = GameColors.Gold, fontSize = 32.sp, fontWeight = FontWeight.Black, style = ShadowText)
            }
            if (clearCoins > 0) {
                Text(
                    stringResource(if (firstClear) R.string.first_clear_bonus else R.string.replay_reward, clearCoins.compact()),
                    color = GameColors.TextDim, fontSize = 13.sp,
                )
            }
            result.itemDrop?.let { drop ->
                Spacer(Modifier.height(16.dp))
                val item = OwnedItem(0, drop.defId, drop.rarity)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        scaleX = itemReveal.value; scaleY = itemReveal.value
                        rotationZ = (1f - itemReveal.value) * -25f
                    },
                ) {
                    Text(stringResource(R.string.new_item), color = rarityColor(drop.rarity), fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(6.dp))
                    ItemTile(item, size = 84.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${itemName(drop.defId)} · ${stringResource(drop.rarity.nameRes())}",
                        color = rarityColor(drop.rarity), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (!result.victory) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.power_compare, stage.recommendedPower.toLong().compact(), power.toLong().compact()),
                    color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.width(240.dp)) {
                if (result.victory) {
                    GameButton(stringResource(R.string.next_stage), onNext, Modifier.fillMaxWidth())
                } else {
                    GameButton(stringResource(R.string.power_up), onUpgrade, Modifier.fillMaxWidth(), color = GameColors.Gold, shade = GameColors.GoldDark)
                }
                GameButton(stringResource(R.string.play_again), onRetry, Modifier.fillMaxWidth(), color = GameColors.Blue, shade = GameColors.BlueDark)
                GameButton(stringResource(R.string.main_menu), onMenu, Modifier.fillMaxWidth(), color = GameColors.PanelLight, shade = GameColors.Night)
            }
        }
    }
}
