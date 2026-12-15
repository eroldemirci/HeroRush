package com.herorush.game.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herorush.game.R
import com.herorush.game.progression.ItemMath
import com.herorush.game.progression.ItemSlot
import com.herorush.game.progression.OwnedItem
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.ui.components.CoinIcon
import com.herorush.game.ui.components.GameButton
import com.herorush.game.ui.components.ItemTile
import com.herorush.game.ui.components.ShadowText
import com.herorush.game.ui.components.compact
import com.herorush.game.ui.components.rarityColor
import com.herorush.game.ui.i18n.describeModifier
import com.herorush.game.ui.i18n.itemName
import com.herorush.game.ui.i18n.nameRes
import com.herorush.game.ui.theme.GameColors

@Composable
fun InventoryTab(
    profile: PlayerProfile,
    onEquip: (Long) -> Unit,
    onUpgrade: (Long) -> Boolean,
    onSell: (Long) -> Unit,
) {
    var selectedUid by remember { mutableStateOf<Long?>(null) }
    val selected = selectedUid?.let { profile.item(it) }
    val sorted = remember(profile.inventory, profile.equipped) {
        profile.inventory.sortedWith(
            compareByDescending<OwnedItem> { profile.isEquipped(it.uid) }
                .thenByDescending { it.rarity }
                .thenByDescending { it.level },
        )
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.equipped_title), color = GameColors.Gold, fontSize = 16.sp, fontWeight = FontWeight.Black, style = ShadowText)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ItemSlot.entries.forEach { slot ->
                val item = profile.equipped[slot]?.let { profile.item(it) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (item != null) {
                        ItemTile(item, Modifier.clickable { selectedUid = item.uid }, selected = item.uid == selectedUid, size = 80.dp)
                    } else {
                        Box(
                            Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(2.dp, GameColors.Stroke, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text("+", color = GameColors.Stroke, fontSize = 30.sp) }
                    }
                    Text(stringResource(slot.nameRes()), color = GameColors.TextDim, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.bag_title, profile.inventory.size), color = GameColors.Gold, fontSize = 16.sp, fontWeight = FontWeight.Black, style = ShadowText)
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(76.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 6.dp, start = 4.dp, end = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(sorted, key = { it.uid }) { item ->
                ItemTile(
                    item,
                    Modifier
                        .animateItem()
                        .clickable { selectedUid = if (selectedUid == item.uid) null else item.uid },
                    equipped = profile.isEquipped(item.uid),
                    selected = item.uid == selectedUid,
                )
            }
        }
        AnimatedVisibility(
            visible = selected != null,
            enter = slideInVertically(spring(dampingRatio = 0.7f, stiffness = 400f)) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            if (selected != null) {
                ItemDetail(
                    item = selected,
                    profile = profile,
                    onEquip = { onEquip(selected.uid) },
                    onUpgrade = { onUpgrade(selected.uid) },
                    onSell = {
                        onSell(selected.uid)
                        selectedUid = null
                    },
                )
            }
        }
    }
}

@Composable
private fun ItemDetail(item: OwnedItem, profile: PlayerProfile, onEquip: () -> Unit, onUpgrade: () -> Unit, onSell: () -> Unit) {
    val color = rarityColor(item.rarity)
    val equipped = profile.isEquipped(item.uid)
    val upgradeCost = ItemMath.upgradeCost(item)
    val powerNow = ProgressionService.power(profile)
    val powerWith = ProgressionService.powerIfEquipped(profile, item.uid)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(GameColors.Panel)
            .border(2.dp, color, RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemTile(item, size = 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(itemName(item.defId), color = color, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text(stringResource(R.string.item_meta, stringResource(item.rarity.nameRes()), stringResource(item.def.slot.nameRes()), item.level, item.rarity.maxLevel), color = GameColors.TextDim, fontSize = 13.sp)
                if (!equipped) {
                    val diff = powerWith - powerNow
                    Text(
                        stringResource(R.string.power_diff, if (diff >= 0) "+$diff" else "$diff"),
                        color = if (diff >= 0) GameColors.Green else GameColors.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val now = ItemMath.modifiers(item)
        val next = if (item.isMaxLevel) null else ItemMath.modifiers(item, item.level + 1)
        now.forEachIndexed { i, m ->
            Row {
                Text(describeModifier(m), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                next?.get(i)?.let { Text("→ " + describeModifier(it), color = GameColors.Green, fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!equipped) {
                GameButton(stringResource(R.string.equip), onEquip, Modifier.weight(1f), color = GameColors.Blue, shade = GameColors.BlueDark)
            }
            if (upgradeCost != null) {
                GameButton(
                    upgradeCost.compact(), onUpgrade, Modifier.weight(1f),
                    enabled = profile.coins >= upgradeCost, color = GameColors.Gold, shade = GameColors.GoldDark,
                    leading = { CoinIcon(16.dp) },
                )
            }
            if (!equipped) {
                GameButton(stringResource(R.string.sell, ItemMath.sellValue(item).compact()), onSell, Modifier.weight(1f), color = GameColors.Red, shade = GameColors.RedDark, fontSize = 13.sp)
            }
        }
    }
}
