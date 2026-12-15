package com.herorush.game.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herorush.game.R
import com.herorush.game.progression.Balance
import com.herorush.game.progression.MetaUpgradeDef
import com.herorush.game.progression.MetaUpgrades
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.StatType
import com.herorush.game.ui.components.CoinIcon
import com.herorush.game.ui.components.GameButton
import com.herorush.game.ui.components.ShadowText
import com.herorush.game.ui.components.compact
import com.herorush.game.ui.components.darken
import com.herorush.game.ui.i18n.describeModifier
import com.herorush.game.ui.i18n.formatStat
import com.herorush.game.ui.i18n.nameRes
import com.herorush.game.ui.i18n.percentText
import com.herorush.game.ui.i18n.upgradeName
import com.herorush.game.ui.theme.GameColors
import kotlinx.coroutines.launch

fun statColor(stat: StatType): Color = when (stat) {
    StatType.ATTACK -> Color(0xFFFF7043)
    StatType.DEFENSE -> Color(0xFF90A4AE)
    StatType.ATTACK_SPEED -> Color(0xFFFFD54F)
    StatType.MAX_HP -> Color(0xFFFF5A6E)
    StatType.CRIT_CHANCE -> Color(0xFFFF8A80)
    StatType.CRIT_DAMAGE -> Color(0xFFB388FF)
    StatType.COIN_BONUS -> Color(0xFFFFC94A)
}

@Composable
fun HeroTab(profile: PlayerProfile, onBuy: (String) -> Boolean) {
    val stats = remember(profile) { ProgressionService.heroStats(profile) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GameColors.Panel)
                    .padding(14.dp),
            ) {
                Text(stringResource(R.string.hero_stats_title), color = GameColors.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black, style = ShadowText)
                Text(
                    stringResource(R.string.hero_summary, Balance.dps(stats).toLong().compact(), Balance.effectiveHp(stats).toLong().compact()),
                    color = GameColors.TextDim, fontSize = 13.sp,
                )
                Spacer(Modifier.size(8.dp))
                StatType.entries.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { stat ->
                            Row(Modifier.weight(1f).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stat.icon, fontSize = 14.sp)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(stat.nameRes()), color = GameColors.TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(formatStat(stat, stats[stat]), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(12.dp))
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text(
                    stringResource(R.string.defense_reduction, percentText((Balance.damageReduction(stats.defense) * 100).toInt().toString())),
                    color = GameColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        items(MetaUpgrades.all, key = { it.id }) { def ->
            UpgradeCard(def, profile.levelOf(def), profile.coins, onBuy = { onBuy(def.id) })
        }
    }
}

@Composable
private fun UpgradeCard(def: MetaUpgradeDef, level: Int, coins: Long, onBuy: () -> Boolean) {
    val bounce = remember { Animatable(1f) }
    val flash = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val color = statColor(def.stat)
    val maxed = level >= def.maxLevel
    val cost = def.cost(level)
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(GameColors.Panel, GameColors.Panel, color.copy(alpha = 0.15f + 0.45f * flash.value))))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(color, color.darken(0.55f)))),
            contentAlignment = Alignment.Center,
        ) { Text(def.stat.icon, fontSize = 24.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(upgradeName(def.id), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.level_short, level), color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            val now = if (level == 0) "—" else describeModifier(def.modifier(level))
            val next = if (maxed) stringResource(R.string.max_level) else describeModifier(def.modifier(level + 1))
            Text(now, color = GameColors.TextDim, fontSize = 12.sp)
            if (!maxed) Text("→ $next", color = GameColors.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        if (maxed) {
            Text(stringResource(R.string.max_level), color = GameColors.Gold, fontWeight = FontWeight.Black)
        } else {
            GameButton(
                text = cost.compact(),
                enabled = coins >= cost,
                color = GameColors.Gold,
                shade = GameColors.GoldDark,
                leading = { CoinIcon(16.dp) },
                onClick = {
                    if (onBuy()) {
                        scope.launch {
                            bounce.snapTo(1.05f)
                            bounce.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 600f))
                        }
                        scope.launch {
                            flash.snapTo(1f)
                            flash.animateTo(0f, spring(stiffness = 200f))
                        }
                    }
                },
            )
        }
    }
}
