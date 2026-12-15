package com.herorush.game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herorush.game.R
import com.herorush.game.progression.OwnedItem
import com.herorush.game.progression.Rarity
import com.herorush.game.ui.theme.GameColors
import java.util.Locale

val ShadowText = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 3f), 3f))

fun Color.lighten(f: Float) = lerp(this, Color.White, f)
fun Color.darken(f: Float) = lerp(this, Color.Black, f)

fun Long.compact(): String = when {
    this >= 1_000_000_000 -> String.format(Locale.US, "%.1fB", this / 1e9)
    this >= 1_000_000 -> String.format(Locale.US, "%.1fM", this / 1e6)
    this >= 10_000 -> String.format(Locale.US, "%.1fK", this / 1e3)
    else -> toString()
}

/** Seconds since first composition, updated every frame. Use for idle animations in Canvas. */
@Composable
fun rememberAnimationTime(): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = (it - start) / 1e9f }
    }
    return time
}

/** Chunky 3D game button: darker "base" + lighter face that sinks and squashes on press. */
@Composable
fun GameButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = GameColors.Green,
    shade: Color = GameColors.GreenDark,
    fontSize: TextUnit = 16.sp,
    leading: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.45f, stiffness = 900f), label = "buttonScale")
    val face = if (enabled) color else Color(0xFF59607A)
    val base = if (enabled) shade else Color(0xFF3B4058)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(base)
            .padding(bottom = if (pressed) 1.dp else 4.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(face.lighten(0.18f), face)))
            .clickable(interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(6.dp))
            }
            Text(text, color = Color.White, fontWeight = FontWeight.Black, fontSize = fontSize, style = ShadowText)
        }
    }
}

@Composable
fun CoinIcon(size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2f
        drawCircle(Color(0xFFB8860B), radius = r)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9A3), Color(0xFFFFC94A)), center = Offset(r * 0.7f, r * 0.7f), radius = r), radius = r * 0.8f)
        drawCircle(Color(0xFFB8860B), radius = r * 0.45f, style = Stroke(width = r * 0.14f))
        drawCircle(Color.White.copy(alpha = 0.7f), radius = r * 0.18f, center = Offset(r * 0.65f, r * 0.6f))
    }
}

/** Pill with a coin and a number that rolls to new values and bounces on [pulse] changes. */
@Composable
fun CoinBadge(amount: Long, modifier: Modifier = Modifier, pulseKey: Any? = null) {
    val shown by animateFloatAsState(amount.toFloat(), tween(650), label = "coins")
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(pulseKey ?: amount) {
        bounce.snapTo(1.18f)
        bounce.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 700f))
    }
    Row(
        modifier
            .graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.5.dp, GameColors.Gold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinIcon(20.dp)
        Spacer(Modifier.width(6.dp))
        Text(shown.toLong().compact(), color = GameColors.Gold, fontWeight = FontWeight.Black, fontSize = 16.sp, style = ShadowText)
    }
}

@Composable
fun PowerBadge(power: Int, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(power.toFloat(), tween(650), label = "power")
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.5.dp, GameColors.Red.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("⚔️", fontSize = 15.sp)
        Spacer(Modifier.width(6.dp))
        Text(shown.toLong().compact(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, style = ShadowText)
    }
}

fun rarityColor(r: Rarity) = Color(r.color)

/**
 * Square item tile: rarity gradient, icon, level badge. Epic+ items get a rotating sweep-gradient
 * border so the rarity reads at a glance.
 */
@Composable
fun ItemTile(item: OwnedItem, modifier: Modifier = Modifier, equipped: Boolean = false, selected: Boolean = false, size: Dp = 72.dp) {
    val color = rarityColor(item.rarity)
    val shiny = item.rarity >= Rarity.EPIC
    val transition = rememberInfiniteTransition(label = "tile")
    val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(if (item.rarity == Rarity.LEGENDARY) 1800 else 3200, easing = LinearEasing)), label = "angle")
    val selectScale by animateFloatAsState(if (selected) 1.08f else 1f, spring(dampingRatio = 0.5f), label = "select")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .size(size)
            .graphicsLayer { scaleX = selectScale; scaleY = selectScale }
            .clip(shape)
            .drawBehind {
                if (shiny) {
                    rotate(angle) {
                        drawCircle(Brush.sweepGradient(listOf(color, Color.White, color, color.darken(0.4f), color)), radius = this.size.maxDimension)
                    }
                } else {
                    drawRect(color.darken(0.2f))
                }
            }
            .padding(if (selected) 3.dp else 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(color.darken(0.35f), color.darken(0.65f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(item.def.icon, fontSize = (size.value * 0.45f).sp)
        Text(
            stringResource(R.string.level_short, item.level),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 3.dp),
            color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, style = ShadowText,
        )
        if (equipped) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(GameColors.Green),
                contentAlignment = Alignment.Center,
            ) { Text("✓", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black) }
        }
    }
}

/** Repeating 0..1 pulse for "tap me" affordances. */
@Composable
fun rememberPulse(periodMs: Int = 900): State<Float> {
    val transition = rememberInfiniteTransition(label = "pulse")
    return transition.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs), RepeatMode.Reverse), label = "pulseValue")
}
