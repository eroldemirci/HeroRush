package com.herorush.game.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herorush.game.R
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.StageGenerator
import com.herorush.game.render.HeroLooks
import com.herorush.game.render.HeroPainter
import com.herorush.game.ui.components.GameButton
import com.herorush.game.ui.components.ShadowText
import com.herorush.game.ui.components.compact
import com.herorush.game.ui.components.darken
import com.herorush.game.ui.components.rememberAnimationTime
import com.herorush.game.ui.components.rememberPulse
import com.herorush.game.ui.i18n.nameRes
import com.herorush.game.ui.theme.GameColors
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun BattleTab(profile: PlayerProfile, onPlay: (Int) -> Unit) {
    val maxChapter = StageGenerator.chapterOf(profile.nextStage)
    var chapter by remember(maxChapter) { mutableIntStateOf(maxChapter) }
    var selected by remember(profile.nextStage) { mutableIntStateOf(profile.nextStage) }
    if (StageGenerator.chapterOf(selected) != chapter) {
        selected = if (chapter == maxChapter) profile.nextStage else StageGenerator.firstIndexOf(chapter) + 9
    }
    val theme = StageGenerator.themeOf(chapter)
    val stage = remember(selected) { StageGenerator.generate(selected) }
    val power = ProgressionService.power(profile)
    val pulse by rememberPulse()

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
    Column(
        Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeroShowcase(Color(theme.far), Color(theme.near), profile.selectedHero, profile.capeColor)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            ChapterArrow("◀", enabled = chapter > 1) { chapter-- }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.chapter_title, chapter), color = GameColors.Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, style = ShadowText)
                Text(stringResource(theme.nameRes()), color = GameColors.TextDim, fontSize = 14.sp)
            }
            ChapterArrow("▶", enabled = chapter < maxChapter) { chapter++ }
        }
        StagePath(
            chapter = chapter,
            nextStage = profile.nextStage,
            highestCleared = profile.highestCleared,
            selected = selected,
            nodeColor = Color(theme.near),
            onSelect = { selected = it },
        )
        val ratio = power.toFloat() / stage.recommendedPower
        val powerColor = when {
            ratio >= 1f -> GameColors.Green
            ratio >= 0.75f -> GameColors.Gold
            else -> GameColors.Red
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(GameColors.Panel)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.stage_title, stage.label) + if (stage.isBoss) "  " + stringResource(R.string.boss_tag) else "", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                Text(stringResource(R.string.stage_info, pluralStringResource(R.plurals.wave_count, stage.waves.size, stage.waves.size), stage.clearReward.compact()), color = GameColors.TextDim, fontSize = 13.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.recommended), color = GameColors.TextDim, fontSize = 12.sp)
                Text("⚔️ ${stage.recommendedPower.toLong().compact()}", color = powerColor, fontWeight = FontWeight.Black, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
        Spacer(Modifier.height(10.dp))
        GameButton(
            text = stringResource(R.string.fight),
            onClick = { onPlay(selected) },
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .graphicsLayer {
                    val s = 1f + 0.04f * pulse
                    scaleX = s; scaleY = s
                },
            color = GameColors.Gold,
            shade = GameColors.GoldDark,
            fontSize = 24.sp,
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ChapterArrow(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (enabled) GameColors.PanelLight else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(symbol, color = if (enabled) Color.White else Color.White.copy(alpha = 0.2f), fontSize = 16.sp) }
}

/** Animated hero on a glowing pedestal, drawn with the same painter as in-game. */
@Composable
private fun HeroShowcase(far: Color, near: Color, heroId: String, capeColor: Int) {
    val time by rememberAnimationTime()
    val painter = remember(heroId, capeColor) { HeroPainter(HeroLooks.of(heroId), HeroLooks.cape(capeColor)) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(far.darken(0.3f), near.darken(0.2f)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.62f
            val s = size.height / 300f
            // pedestal glow
            drawOval(
                Brush.radialGradient(listOf(GameColors.Gold.copy(alpha = 0.55f), Color.Transparent), center = Offset(cx, cy + 50f * s), radius = 120f * s),
                topLeft = Offset(cx - 120f * s, cy + 20f * s), size = Size(240f * s, 60f * s),
            )
            // floating motes
            for (i in 0 until 10) {
                val x = cx + sin(i * 1.7f + time * 0.6f) * 150f * s
                val y = cy - ((time * 30f + i * 40f) % 260f) * s
                drawCircle(Color.White, radius = 3f * s, center = Offset(x, y), alpha = 0.5f)
            }
            val recoil = ((1.2f - (time % 1.2f) * 4f)).coerceIn(0f, 1f)
            withTransform({ scale(s, s, pivot = Offset.Zero) }) {
                painter.draw(this, cx / s, cy / s, time, recoil, 0f, sin(time * 0.8f) * 0.25f)
            }
        }
    }
}

private fun nodeCenter(i: Int, width: Float, height: Float, pad: Float): Offset {
    val y = height - pad - i * (height - 2 * pad) / 9f
    val x = width * (0.5f + 0.3f * sin(i * 1.25f))
    return Offset(x, y)
}

@Composable
private fun StagePath(
    chapter: Int,
    nextStage: Int,
    highestCleared: Int,
    selected: Int,
    nodeColor: Color,
    onSelect: (Int) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val time by rememberAnimationTime()
    val first = StageGenerator.firstIndexOf(chapter)
    val road = remember { Path() }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(400.dp)
            .pointerInput(chapter, nextStage) {
                detectTapGestures { pos ->
                    val pad = 34.dp.toPx()
                    for (i in 0 until 10) {
                        val c = nodeCenter(i, size.width.toFloat(), size.height.toFloat(), pad)
                        if (hypot(pos.x - c.x, pos.y - c.y) < 36.dp.toPx() && first + i <= nextStage) {
                            onSelect(first + i)
                            return@detectTapGestures
                        }
                    }
                }
            },
    ) {
        val pad = 34.dp.toPx()
        val nodes = List(10) { nodeCenter(it, size.width, size.height, pad) }
        road.reset()
        road.moveTo(nodes[0].x, nodes[0].y)
        for (i in 1 until nodes.size) {
            val a = nodes[i - 1]
            val b = nodes[i]
            val midY = (a.y + b.y) / 2f
            road.cubicTo(a.x, midY, b.x, midY, b.x, b.y)
        }
        drawPath(road, Color.Black.copy(alpha = 0.35f), style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round))
        drawPath(
            road, Color.White.copy(alpha = 0.35f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 16f), -time * 30f)),
        )

        nodes.forEachIndexed { i, c ->
            val index = first + i
            val boss = i == 9
            val cleared = index <= highestCleared
            val current = index == nextStage
            val locked = index > nextStage
            val r = (if (boss) 30.dp else 22.dp).toPx()
            if (current) {
                val p = (time * 1.2f) % 1f
                drawCircle(GameColors.Gold, radius = r + p * 18.dp.toPx(), center = c, alpha = (1f - p) * 0.6f)
            }
            if (index == selected) {
                drawCircle(Color.White, radius = r + 6.dp.toPx(), center = c, style = Stroke(width = 3.dp.toPx()))
            }
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = r, center = c + Offset(0f, 4.dp.toPx()))
            val fill = when {
                locked -> Color(0xFF3B4058)
                cleared -> GameColors.Gold
                else -> nodeColor
            }
            drawCircle(Brush.verticalGradient(listOf(fill.copy(alpha = 1f), fill.darken(0.3f)), startY = c.y - r, endY = c.y + r), radius = r, center = c)
            drawCircle(Color.White.copy(alpha = if (locked) 0.15f else 0.6f), radius = r, center = c, style = Stroke(width = 2.dp.toPx()))
            val label = if (boss) "👑" else "${i + 1}"
            val layout = measurer.measure(
                label,
                TextStyle(color = if (locked) Color.White.copy(alpha = 0.4f) else Color.White, fontSize = if (boss) 22.sp else 16.sp, fontWeight = FontWeight.Black),
            )
            drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
            if (cleared && !boss) {
                drawCircle(GameColors.Green, radius = 8.dp.toPx(), center = c + Offset(r * 0.8f, -r * 0.8f))
            }
        }
    }
}
