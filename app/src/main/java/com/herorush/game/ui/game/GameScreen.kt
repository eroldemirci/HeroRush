package com.herorush.game.ui.game

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herorush.game.BuildConfig
import com.herorush.game.R
import com.herorush.game.engine.GameWorld
import com.herorush.game.engine.WORLD_WIDTH
import com.herorush.game.perf.FrameStats
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.RunPerk
import com.herorush.game.progression.RunResult
import com.herorush.game.progression.StageGenerator
import com.herorush.game.render.GameRenderer
import com.herorush.game.ui.components.CoinBadge
import com.herorush.game.ui.components.GameButton
import com.herorush.game.ui.components.ShadowText
import com.herorush.game.ui.theme.GameColors
import kotlin.math.roundToLong

/** Compose-observable copy of the few world values the HUD shows. Setting an equal value is free. */
@Stable
private class HudState {
    var coins by mutableLongStateOf(0L)
    var wave by mutableIntStateOf(0)
    var waveCount by mutableIntStateOf(1)
    var phase by mutableStateOf(GameWorld.Phase.WAVE_INTRO)
    var bossWave by mutableStateOf(false)
    var perkChoices by mutableStateOf<List<RunPerk>>(emptyList())
    var result by mutableStateOf<RunResult?>(null)
    var showResult by mutableStateOf(false)
    var heroHits by mutableIntStateOf(0)
    var coinPulse by mutableIntStateOf(0)
    var perfText by mutableStateOf("")

    fun sync(w: GameWorld) {
        val newCoins = w.coinsCollected.roundToLong()
        if (newCoins != coins) {
            coins = newCoins
            coinPulse++
        }
        wave = w.waveIndex
        waveCount = w.waveCount
        phase = w.phase
        bossWave = w.isBossWave
        perkChoices = w.perkChoices
        result = w.result
        showResult = w.result != null && w.phaseTime > 1.2f
        heroHits = w.heroHits
    }
}

@Composable
fun GameScreen(
    stageIndex: Int,
    profile: PlayerProfile,
    onRunFinished: (RunResult) -> Unit,
    onExit: () -> Unit,
    onNextStage: () -> Unit,
    onUpgrade: () -> Unit,
) {
    var runId by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val aspect = constraints.maxHeight.toFloat() / constraints.maxWidth.toFloat()
        val world = remember(stageIndex, runId) {
            GameWorld(
                stage = StageGenerator.generate(stageIndex),
                heroStats = ProgressionService.heroStats(profile),
                worldHeight = WORLD_WIDTH * aspect,
                seed = System.nanoTime(),
                firstClear = ProgressionService.isFirstClear(profile, stageIndex),
            )
        }
        val textMeasurer = rememberTextMeasurer(cacheSize = 64)
        val renderer = remember(world) { GameRenderer(textMeasurer, profile.selectedHero, profile.capeColor) }
        val hud = remember(world) { HudState() }
        val frameStats = remember(world) { FrameStats() }
        var frame by remember { mutableLongStateOf(0L) }
        var paused by remember(world) { mutableStateOf(false) }
        var showPerf by remember { mutableStateOf(BuildConfig.DEBUG) }
        val haptics = LocalHapticFeedback.current

        BackHandler { paused = !paused }

        // Game loop: fixed-step simulation, render once per vsync.
        LaunchedEffect(world) {
            var last = 0L
            var acc = 0f
            var lastReport = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L && !paused) {
                        val t0 = System.nanoTime()
                        acc += ((now - last) / 1e9f).coerceAtMost(0.1f)
                        while (acc >= GameWorld.STEP) {
                            world.update(GameWorld.STEP)
                            acc -= GameWorld.STEP
                        }
                        frameStats.recordUpdate(System.nanoTime() - t0)
                    }
                    last = now
                    frameStats.onFrame(now)
                    hud.sync(world)
                    frame = now
                    if (now - lastReport > 2_000_000_000L && frameStats.samples > 30) {
                        lastReport = now
                        val counts = "enemies=${world.enemies.countActive()} projectiles=${world.projectiles.countActive()} particles=${world.particles.countActive()}"
                        hud.perfText = frameStats.report().replace(" ", "\n") + "\n" + counts.replace(" ", "\n")
                        Log.i("HeroRushPerf", "stage=${world.stage.label} ${frameStats.report()} $counts")
                    }
                }
            }
        }

        LaunchedEffect(hud.heroHits) {
            if (hud.heroHits > 0) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        LaunchedEffect(hud.result) {
            hud.result?.let(onRunFinished)
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(world) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        if (!paused) world.moveHeroBy(drag.x * WORLD_WIDTH / size.width * 1.15f)
                    }
                },
        ) {
            frame // read so the canvas redraws every frame (draw-phase only, no recomposition)
            renderer.render(this, world)
        }

        TopHud(
            stageLabel = world.stage.label,
            wave = hud.wave,
            waveCount = hud.waveCount,
            coins = hud.coins,
            coinPulse = hud.coinPulse,
            onPause = { paused = true },
            onTogglePerf = { showPerf = !showPerf },
        )

        if (showPerf && hud.perfText.isNotEmpty()) {
            Text(
                hud.perfText,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(6.dp),
                color = Color(0xFF9CFF9C), fontSize = 10.sp, fontFamily = FontFamily.Monospace, lineHeight = 12.sp,
            )
        }

        AnimatedVisibility(
            visible = hud.phase == GameWorld.Phase.WAVE_INTRO,
            modifier = Modifier.align(Alignment.Center),
            enter = scaleIn(initialScale = 0.3f, animationSpec = spring(dampingRatio = 0.45f, stiffness = 400f)) + fadeIn(),
            exit = scaleOut(targetScale = 1.6f, animationSpec = tween(250)) + fadeOut(tween(250)),
        ) {
            WaveBanner(hud.wave + 1, hud.waveCount, hud.bossWave)
        }

        AnimatedVisibility(
            visible = hud.phase == GameWorld.Phase.PERK_CHOICE,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
        ) {
            PerkPicker(wave = hud.wave, choices = hud.perkChoices, mods = world.mods, onPick = world::choosePerk)
        }

        val result = hud.result
        AnimatedVisibility(visible = hud.showResult && result != null, enter = fadeIn(tween(300))) {
            if (result != null) {
                ResultPanel(
                    result = result,
                    stage = world.stage,
                    firstClear = world.firstClear,
                    power = ProgressionService.power(profile),
                    onNext = onNextStage,
                    onRetry = { runId++ },
                    onMenu = onExit,
                    onUpgrade = onUpgrade,
                )
            }
        }

        if (paused) {
            PauseOverlay(onResume = { paused = false }, onQuit = onExit)
        }
    }
}

@Composable
private fun TopHud(
    stageLabel: String,
    wave: Int,
    waveCount: Int,
    coins: Long,
    coinPulse: Int,
    onPause: () -> Unit,
    onTogglePerf: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(onClick = onPause),
            contentAlignment = Alignment.Center,
        ) { Text("II", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp) }
        Spacer(Modifier.width(10.dp))
        CoinBadge(coins, pulseKey = coinPulse)
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(onClick = onTogglePerf)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(stringResource(R.string.stage_title, stageLabel), color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, style = ShadowText)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                repeat(waveCount) { i ->
                    Box(
                        Modifier
                            .size(width = 16.dp, height = 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                when {
                                    i < wave -> GameColors.Gold
                                    i == wave -> Color.White
                                    else -> Color.White.copy(alpha = 0.25f)
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun WaveBanner(wave: Int, waveCount: Int, boss: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (boss) stringResource(R.string.boss_incoming) else stringResource(R.string.wave_banner, wave, waveCount),
            color = if (boss) GameColors.Red else Color.White,
            fontSize = 40.sp, fontWeight = FontWeight.Black, style = ShadowText,
        )
        if (boss) Text(stringResource(R.string.get_ready), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, style = ShadowText)
    }
}

@Composable
private fun PauseOverlay(onResume: () -> Unit, onQuit: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.paused), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black, style = ShadowText)
            Spacer(Modifier.height(24.dp))
            GameButton(stringResource(R.string.resume), onResume, Modifier.width(220.dp))
            Spacer(Modifier.height(12.dp))
            GameButton(stringResource(R.string.main_menu), onQuit, Modifier.width(220.dp), color = GameColors.Red, shade = GameColors.RedDark)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.quit_warning), color = GameColors.TextDim, fontSize = 12.sp)
        }
    }
}
