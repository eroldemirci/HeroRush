package com.herorush.game.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.herorush.game.anim.Ease
import com.herorush.game.engine.Enemy
import com.herorush.game.engine.FxColors
import com.herorush.game.engine.GameWorld
import com.herorush.game.progression.EnemyKind
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Procedural vector characters. Rules:
 *  - Brushes/paths that do not change per frame are built once, in local coordinates around (0,0),
 *    and positioned with translate/scale. No allocation in draw().
 *  - Motion comes from time-based curves (bob, wobble, blink) plus event-driven values
 *    (recoil, hurt, hitFlash) that the simulation decays.
 */
class HeroPainter {
    private val body = Brush.radialGradient(
        listOf(Color(0xFFBFE9FF), Color(0xFF4A8FE7), Color(0xFF1E3D8F)),
        center = Offset(-14f, -18f), radius = 66f,
    )
    private val orbGlow = Brush.radialGradient(listOf(Color(0xAA7DF9FF), Color(0x007DF9FF)), center = Offset.Zero, radius = 50f)
    private val cape = Path()
    private val capeColor = Color(0xFFB0304A)
    private val capeShade = Color(0xFF7E1F35)
    private val navy = Color(0xFF16306E)
    private val visor = Color(0xFF101A36)
    private val eye = Color(0xFF8FF7FF)
    private val gold = Color(0xFFFFC94A)
    private val plume = Color(0xFFFF5A6E)
    private val orb = Color(0xFF7DF9FF)
    private val sparkle = Color(0xCCFFFFFF)

    fun draw(ds: DrawScope, x: Float, y: Float, time: Float, recoil: Float, hurt: Float, tilt: Float) = with(ds) {
        val bob = sin(time * 5f) * 3f
        drawOval(Color.Black.copy(alpha = 0.28f), topLeft = Offset(x - 42f, y + 34f), size = Size(84f, 22f))

        val squash = recoil * 0.07f
        withTransform({
            translate(x, y + bob)
            rotate(tilt * 12f, pivot = Offset(0f, 40f))
            scale(1f + squash, 1f - squash, pivot = Offset(0f, 40f))
        }) {
            // Cape trails behind the movement direction.
            val sway = sin(time * 3.3f) * 6f - tilt * 16f
            cape.reset()
            cape.moveTo(-28f, -20f)
            cape.lineTo(28f, -20f)
            cape.cubicTo(40f, 10f, 44f + sway, 40f, 38f + sway, 54f)
            cape.lineTo(-38f + sway, 54f)
            cape.cubicTo(-44f + sway, 40f, -40f, 10f, -28f, -20f)
            cape.close()
            drawPath(cape, capeColor)
            drawOval(capeShade, topLeft = Offset(-34f + sway, 44f), size = Size(70f, 12f))

            // Feet step slightly out of phase with the bob.
            val step = sin(time * 10f) * 2f * kotlin.math.abs(tilt)
            drawOval(navy, topLeft = Offset(-30f, 30f + step), size = Size(24f, 15f))
            drawOval(navy, topLeft = Offset(6f, 30f - step), size = Size(24f, 15f))

            drawCircle(body, radius = 42f, center = Offset.Zero)
            drawRoundRect(navy, topLeft = Offset(-38f, 14f), size = Size(76f, 9f), cornerRadius = CornerRadius(4f))
            drawRoundRect(gold, topLeft = Offset(-7f, 11f), size = Size(14f, 14f), cornerRadius = CornerRadius(3f))
            drawCircle(gold, radius = 10f, center = Offset(-38f, -4f))
            drawCircle(gold, radius = 10f, center = Offset(38f, -4f))

            drawRoundRect(visor, topLeft = Offset(-27f, -26f), size = Size(54f, 27f), cornerRadius = CornerRadius(13f))
            val blink = if ((time % 3.7f) < 0.12f) 0.15f else 1f
            val eyeH = 12f * blink
            drawRoundRect(eye, topLeft = Offset(-18f, -19f + (12f - eyeH) / 2f), size = Size(10f, eyeH), cornerRadius = CornerRadius(4f))
            drawRoundRect(eye, topLeft = Offset(8f, -19f + (12f - eyeH) / 2f), size = Size(10f, eyeH), cornerRadius = CornerRadius(4f))

            rotate(sway * 0.6f, pivot = Offset(0f, -40f)) {
                drawOval(plume, topLeft = Offset(-8f, -66f), size = Size(16f, 28f))
            }
            if (hurt > 0f) drawCircle(Color.Red, radius = 43f, center = Offset.Zero, alpha = hurt * 0.55f)
        }

        // Magic orb floats above the head and kicks down when firing.
        val orbY = y - GameWorld.ORB_OFFSET_Y + bob * 1.5f + recoil * 10f
        translate(x, orbY) {
            val glow = 1f + recoil * 0.4f
            scale(glow, glow, pivot = Offset.Zero) { drawCircle(orbGlow, radius = 50f, center = Offset.Zero) }
            drawCircle(orb, radius = 14f + recoil * 3f, center = Offset.Zero)
            drawCircle(Color.White, radius = 6f, center = Offset(-4f, -4f))
            for (i in 0 until 3) {
                val a = time * 3f + i * 2.094f
                drawCircle(sparkle, radius = 3f, center = Offset(cos(a) * 26f, sin(a) * 9f))
            }
        }
    }

}

class EnemyPainter {
    private class Look(kind: EnemyKind) {
        val r = kind.radius
        val main = Color(FxColors.main(kind))
        val dark = Color(FxColors.dark(kind))
        val body = Brush.radialGradient(
            listOf(lerp(main, Color.White, 0.45f), main, dark),
            center = Offset(-r * 0.35f, -r * 0.4f), radius = r * 1.5f,
        )
        val wobbleSpeed = when (kind) { EnemyKind.RUNNER -> 14f; EnemyKind.TANK -> 5f; EnemyKind.BOSS -> 3.5f; else -> 8f }
        val angry = kind == EnemyKind.TANK || kind == EnemyKind.BOSS
        val mouthStroke = Stroke(width = r * 0.09f, cap = StrokeCap.Round)
        val horns: Path? = if (kind == EnemyKind.TANK) Path().apply {
            moveTo(-r * 0.75f, -r * 0.45f); lineTo(-r * 0.95f, -r * 1.05f); lineTo(-r * 0.4f, -r * 0.75f); close()
            moveTo(r * 0.75f, -r * 0.45f); lineTo(r * 0.95f, -r * 1.05f); lineTo(r * 0.4f, -r * 0.75f); close()
        } else null
        val crown: Path? = if (kind == EnemyKind.BOSS) Path().apply {
            moveTo(-r * 0.5f, -r * 0.78f)
            lineTo(-r * 0.55f, -r * 1.25f); lineTo(-r * 0.27f, -r * 1.0f)
            lineTo(0f, -r * 1.38f); lineTo(r * 0.27f, -r * 1.0f)
            lineTo(r * 0.55f, -r * 1.25f); lineTo(r * 0.5f, -r * 0.78f); close()
        } else null
    }

    private val looks = EnemyKind.entries.map { Look(it) }
    private val shadow = Color.Black.copy(alpha = 0.22f)
    private val highlight = Color.White.copy(alpha = 0.42f)
    private val pupil = Color(0xFF1B1B2F)
    private val horn = Color(0xFFE8E2D0)
    private val gold = Color(0xFFFFC94A)
    private val frostTint = Color(0xFF9FE8FF)
    private val barBack = Color(0xAA000000)
    private val barFill = Color(0xFFFF5A5A)

    fun draw(ds: DrawScope, e: Enemy, frost: Boolean) = with(ds) {
        val look = looks[e.kind.ordinal]
        val r = look.r
        var scale = Ease.outBack(min(1f, e.age / 0.35f))
        var alpha = 1f
        if (e.dying) {
            val t = e.deathTime / GameWorld.DEATH_TIME
            scale = 1f + 0.5f * Ease.outCubic(t)
            alpha = 1f - t
        }
        val wob = sin(e.age * look.wobbleSpeed + e.phase)
        val sx = scale * (1f + 0.08f * wob)
        val sy = scale * (1f - 0.08f * wob)

        drawOval(shadow, topLeft = Offset(e.x - r * 0.9f * scale, e.y + r * 0.62f), size = Size(r * 1.8f * scale, r * 0.5f * scale), alpha = alpha)
        withTransform({
            translate(e.x, e.y)
            scale(sx, sy, pivot = Offset(0f, r * 0.8f)) // squash from the feet, not the centre
        }) {
            look.horns?.let { drawPath(it, horn, alpha = alpha) }
            drawCircle(look.body, radius = r, center = Offset.Zero, alpha = alpha)
            look.crown?.let { drawPath(it, gold, alpha = alpha) }
            drawOval(highlight, topLeft = Offset(-r * 0.58f, -r * 0.66f), size = Size(r * 0.5f, r * 0.3f), alpha = alpha)

            // Eyes look down at the hero and blink at random-ish intervals.
            val blink = if (((e.age + e.phase) % 3.3f) < 0.12f) 0.12f else 1f
            val er = r * 0.24f
            for (side in -1..1 step 2) {
                val cx = side * r * 0.33f
                val cy = -r * 0.1f
                drawOval(Color.White, topLeft = Offset(cx - er, cy - er * blink), size = Size(er * 2f, er * 2f * blink), alpha = alpha)
                if (blink > 0.5f) drawCircle(pupil, radius = er * 0.5f, center = Offset(cx, cy + er * 0.35f), alpha = alpha)
                if (look.angry) {
                    drawLine(look.dark, Offset(cx - side * er * 1.1f, cy - er * 1.5f), Offset(cx + side * er * 0.9f, cy - er * 0.9f),
                        strokeWidth = r * 0.1f, cap = StrokeCap.Round, alpha = alpha)
                }
            }
            val mouthTop = if (look.angry) r * 0.35f else r * 0.18f
            drawArc(look.dark, startAngle = if (look.angry) 200f else 20f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(-r * 0.22f, mouthTop), size = Size(r * 0.44f, r * 0.26f), alpha = alpha, style = look.mouthStroke)

            if (frost) drawCircle(frostTint, radius = r, center = Offset.Zero, alpha = 0.28f * alpha)
            if (e.hitFlash > 0f) drawCircle(Color.White, radius = r, center = Offset.Zero, alpha = (e.hitFlash / 0.1f) * 0.85f * alpha)
        }

        if (!e.dying && e.hp < e.maxHp) {
            val w = r * 1.6f
            val top = e.y - r * (if (e.kind == EnemyKind.BOSS) 1.55f else 1.25f) - 10f
            val h = if (e.kind == EnemyKind.BOSS) 14f else 8f
            drawRoundRect(barBack, topLeft = Offset(e.x - w / 2f, top), size = Size(w, h), cornerRadius = CornerRadius(h / 2f))
            val frac = (e.hp / e.maxHp).toFloat().coerceIn(0f, 1f)
            drawRoundRect(barFill, topLeft = Offset(e.x - w / 2f, top), size = Size(w * frac, h), cornerRadius = CornerRadius(h / 2f))
        }
    }
}
