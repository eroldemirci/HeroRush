package com.herorush.game.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.herorush.game.R
import com.herorush.game.progression.ProgressionService
import com.herorush.game.ui.components.CoinBadge
import com.herorush.game.ui.components.GameButton
import com.herorush.game.ui.components.PowerBadge
import com.herorush.game.ui.components.ShadowText
import com.herorush.game.ui.game.GameScreen
import com.herorush.game.ui.home.BattleTab
import com.herorush.game.ui.heroes.HeroesTab
import com.herorush.game.ui.home.HeroTab
import com.herorush.game.ui.home.InventoryTab
import com.herorush.game.ui.i18n.AppLanguage
import com.herorush.game.ui.i18n.ProvideAppLanguage
import com.herorush.game.ui.theme.GameColors

private sealed interface Screen {
    data object Menu : Screen
    data class Battle(val stageIndex: Int) : Screen
}

enum class MenuTab(@StringRes val label: Int, val icon: String) {
    BATTLE(R.string.tab_battle, "⚔️"),
    HEROES(R.string.tab_heroes, "🎭"),
    HERO(R.string.tab_upgrades, "💪"),
    INVENTORY(R.string.tab_bag, "🎒"),
}

@Composable
fun HeroRushApp(vm: AppViewModel = viewModel()) {
    val language by vm.language.collectAsStateWithLifecycle()
    ProvideAppLanguage(language) { AppContent(vm) }
}

@Composable
private fun AppContent(vm: AppViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    var screen by remember { mutableStateOf<Screen>(Screen.Menu) }
    var tab by rememberSaveable { mutableStateOf(MenuTab.BATTLE) }

    AnimatedContent(
        targetState = screen,
        transitionSpec = { (fadeIn(tween(350)) + scaleIn(initialScale = 1.06f, animationSpec = tween(350))) togetherWith fadeOut(tween(250)) },
        label = "screen",
    ) { current ->
        when (current) {
            Screen.Menu -> MenuScreen(
                tab = tab,
                onTab = { tab = it },
                vm = vm,
                onPlay = { screen = Screen.Battle(it) },
            )
            is Screen.Battle -> GameScreen(
                stageIndex = current.stageIndex,
                profile = profile,
                onRunFinished = vm::applyRunResult,
                onExit = { screen = Screen.Menu },
                onNextStage = { screen = Screen.Battle(current.stageIndex + 1) },
                onUpgrade = {
                    tab = MenuTab.HERO
                    screen = Screen.Menu
                },
            )
        }
    }
}

@Composable
private fun MenuScreen(tab: MenuTab, onTab: (MenuTab) -> Unit, vm: AppViewModel, onPlay: (Int) -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(GameColors.NightLight, GameColors.Night))),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PowerBadge(ProgressionService.power(profile))
            Spacer(Modifier.weight(1f))
            CoinBadge(profile.coins)
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { showSettings = true },
                contentAlignment = Alignment.Center,
            ) { Text("⚙️", fontSize = 17.sp) }
        }
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(280)) { it / 4 * dir } + fadeIn(tween(280))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 4 * dir } + fadeOut(tween(200)))
                },
                label = "tab",
            ) { t ->
                when (t) {
                    MenuTab.BATTLE -> BattleTab(profile, onPlay)
                    MenuTab.HEROES -> HeroesTab(profile, onBuy = vm::buyHero, onSelect = vm::selectHero, onCape = vm::selectCapeColor)
                    MenuTab.HERO -> HeroTab(profile, onBuy = vm::buyUpgrade)
                    MenuTab.INVENTORY -> InventoryTab(profile, onEquip = vm::equip, onUpgrade = vm::upgradeItem, onSell = vm::sell)
                }
            }
        }
        BottomTabs(tab, onTab)
    }
    if (showSettings) {
        SettingsDialog(language, onLanguage = vm::setLanguage, onClose = { showSettings = false })
    }
}

@Composable
private fun SettingsDialog(current: AppLanguage, onLanguage: (AppLanguage) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(GameColors.Panel)
                .border(2.dp, GameColors.Stroke, RoundedCornerShape(22.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.settings_title), color = GameColors.Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, style = ShadowText)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.language), color = GameColors.TextDim, fontSize = 14.sp, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            AppLanguage.entries.forEach { lang ->
                val label = when (lang) {
                    AppLanguage.SYSTEM -> R.string.language_system
                    AppLanguage.ENGLISH -> R.string.language_english
                    AppLanguage.TURKISH -> R.string.language_turkish
                }
                val selected = lang == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) GameColors.PanelLight else Color.Transparent)
                        .border(1.5.dp, if (selected) GameColors.Gold else GameColors.Stroke, RoundedCornerShape(12.dp))
                        .clickable { onLanguage(lang) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(label), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (selected) Text("✓", color = GameColors.Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }
            Spacer(Modifier.height(14.dp))
            GameButton(stringResource(R.string.close), onClose, Modifier.fillMaxWidth(0.7f), color = GameColors.Blue, shade = GameColors.BlueDark)
        }
    }
}

@Composable
private fun BottomTabs(selected: MenuTab, onSelect: (MenuTab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(GameColors.Panel)
            .navigationBarsPadding()
            .height(72.dp),
    ) {
        MenuTab.entries.forEach { t ->
            val isSelected = t == selected
            val scale by animateFloatAsState(if (isSelected) 1.2f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "tabScale")
            val lift by animateFloatAsState(if (isSelected) -6f else 0f, spring(dampingRatio = 0.5f), label = "tabLift")
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(t) }
                    .background(if (isSelected) GameColors.PanelLight else Color.Transparent),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .padding(top = 0.dp)
                        .fillMaxWidth(0.5f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                        .background(if (isSelected) GameColors.Gold else Color.Transparent),
                )
                Spacer(Modifier.height(8.dp))
                Text(t.icon, fontSize = 22.sp, modifier = Modifier.graphicsLayer {
                    scaleX = scale; scaleY = scale; translationY = lift * density
                })
                Spacer(Modifier.size(2.dp))
                Text(
                    stringResource(t.label),
                    color = if (isSelected) GameColors.Gold else GameColors.TextDim,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
