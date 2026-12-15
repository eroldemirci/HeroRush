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
import com.herorush.game.progression.HeroCatalog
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
class HeroPainter(
    private val look: HeroLook = HeroLooks.of(HeroCatalog.DEFAULT_ID),
    private val cape: CapeColor = HeroLooks.cape(0),
) {
    private val body = Brush.radialGradient(
        listOf(look.bodyLight, look.bodyMid, look.bodyDark),
        center = Offset(-14f, -18f), radius = 66f,
    )
    private val orbGlow = Brush.radialGradient(listOf(look.orb.copy(alpha = 0.67f), look.orb.copy(alpha = 0f)), center = Offset.Zero, radius = 50f)
    private val capePath = Path()
    private val swayPath = Path() // wizard hat / headband tails: rebuilt per frame, never reallocated
    private val sparkle = Color(0xCCFFFFFF)
    private val blush = Color(0x55FF6F91)
    private val mouth = Color(0xFF8A3A3A)
    private val mouthStroke = Stroke(width = 2.5f, cap = StrokeCap.Round)

    // Static shapes, built once in local coordinates (body centre = 0,0; body radius 42).
    private val hairBack: Path? = if (look.hair == HairStyle.LONG) Path().apply {
        moveTo(-36f, -30f)
        cubicTo(-58f, -10f, -54f, 30f, -42f, 48f)
        lineTo(42f, 48f)
        cubicTo(54f, 30f, 58f, -10f, 36f, -30f)
        close()
    } else null
    private val fringe: Path? = if (look.hair != HairStyle.NONE && !look.visor) Path().apply {
        moveTo(-38f, -14f)
        cubicTo(-44f, -54f, 44f, -54f, 38f, -14f)
        lineTo(30f, -22f); lineTo(22f, -16f); lineTo(14f, -26f); lineTo(4f, -19f)
        lineTo(-6f, -27f); lineTo(-16f, -19f); lineTo(-26f, -25f)
        close()
    } else null
    private val hood: Path? = if (look.headwear == Headwear.HOOD) Path().apply {
        moveTo(-46f, -2f)
        cubicTo(-52f, -66f, 52f, -66f, 46f, -2f)
        lineTo(34f, -6f)
        cubicTo(36f, -46f, -36f, -46f, -34f, -6f)
        close()
    } else null
    private val helmCap: Path? = if (look.headwear == Headwear.WINGED_HELM) Path().apply {
        moveTo(-37f, -18f)
        cubicTo(-42f, -60f, 42f, -60f, 37f, -18f)
        close()
    } else null
    /** Right wing around its root; the left one is mirrored. */
    private val wing: Path? = if (look.headwear == Headwear.WINGED_HELM) Path().apply {
        moveTo(0f, 0f)
        quadraticTo(12f, -30f, 34f, -36f)
        quadraticTo(24f, -24f, 28f, -16f)
        quadraticTo(16f, -15f, 22f, -5f)
        quadraticTo(10f, -4f, 0f, 0f)
        close()
    } else null
    private val tiara: Path? = if (look.headwear == Headwear.TIARA) Path().apply {
        moveTo(-18f, -38f); lineTo(-21f, -53f); lineTo(-10f, -45f); lineTo(0f, -60f)
        lineTo(10f, -45f); lineTo(21f, -53f); lineTo(18f, -38f)
        close()
    } else null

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
            capePath.reset()
            capePath.moveTo(-28f, -20f)
            capePath.lineTo(28f, -20f)
            capePath.cubicTo(40f, 10f, 44f + sway, 40f, 38f + sway, 54f)
            capePath.lineTo(-38f + sway, 54f)
            capePath.cubicTo(-44f + sway, 40f, -40f, 10f, -28f, -20f)
            capePath.close()
            drawPath(capePath, cape.main)
            drawOval(cape.shade, topLeft = Offset(-34f + sway, 44f), size = Size(70f, 12f))

            // Hair that sits behind the body.
            hairBack?.let { drawPath(it, look.hairColor) }
            if (look.hair == HairStyle.BUNS) {
                drawCircle(look.hairColor, radius = 15f, center = Offset(-30f, -38f))
                drawCircle(look.hairColor, radius = 15f, center = Offset(30f, -38f))
                drawCircle(sparkle, radius = 4f, center = Offset(-34f, -43f), alpha = 0.5f)
                drawCircle(sparkle, radius = 4f, center = Offset(26f, -43f), alpha = 0.5f)
            }

            // Feet step slightly out of phase with the bob.
            val step = sin(time * 10f) * 2f * kotlin.math.abs(tilt)
            drawOval(look.boots, topLeft = Offset(-30f, 30f + step), size = Size(24f, 15f))
            drawOval(look.boots, topLeft = Offset(6f, 30f - step), size = Size(24f, 15f))

            drawCircle(body, radius = 42f, center = Offset.Zero)
            drawRoundRect(look.boots, topLeft = Offset(-38f, 14f), size = Size(76f, 9f), cornerRadius = CornerRadius(4f))
            drawRoundRect(look.trim, topLeft = Offset(-7f, 11f), size = Size(14f, 14f), cornerRadius = CornerRadius(3f))
            if (look.shoulderPads) {
                drawCircle(look.trim, radius = 10f, center = Offset(-38f, -4f))
                drawCircle(look.trim, radius = 10f, center = Offset(38f, -4f))
            }

            val blink = if ((time % 3.7f) < 0.12f) 0.15f else 1f
            if (look.visor) drawVisor(blink) else drawFace(blink)
            fringe?.let { drawPath(it, look.hairColor) }
            if (look.hair == HairStyle.BRAIDS) {
                for (side in -1..1 step 2) {
                    val bx = side * 38f + sway * 0.2f
                    drawCircle(look.hairColor, radius = 9f, center = Offset(bx, -6f))
                    drawCircle(look.hairColor, radius = 8f, center = Offset(bx + sway * 0.1f, 9f))
                    drawCircle(look.hairColor, radius = 7f, center = Offset(bx + sway * 0.2f, 23f))
                    drawCircle(look.trim, radius = 3.5f, center = Offset(bx + sway * 0.25f, 32f))
                }
            }
            drawHeadwear(time, sway)

            if (hurt > 0f) drawCircle(Color.Red, radius = 43f, center = Offset.Zero, alpha = hurt * 0.55f)
        }

        // Magic orb floats above the head and kicks down when firing.
        val orbY = y - GameWorld.ORB_OFFSET_Y + bob * 1.5f + recoil * 10f
        translate(x, orbY) {
            val glow = 1f + recoil * 0.4f
            scale(glow, glow, pivot = Offset.Zero) { drawCircle(orbGlow, radius = 50f, center = Offset.Zero) }
            drawCircle(look.orb, radius = 14f + recoil * 3f, center = Offset.Zero)
            drawCircle(Color.White, radius = 6f, center = Offset(-4f, -4f))
            for (i in 0 until 3) {
                val a = time * 3f + i * 2.094f
                drawCircle(sparkle, radius = 3f, center = Offset(cos(a) * 26f, sin(a) * 9f))
            }
        }
    }

    private fun DrawScope.drawVisor(blink: Float) {
        drawRoundRect(look.headColor, topLeft = Offset(-27f, -26f), size = Size(54f, 27f), cornerRadius = CornerRadius(13f))
        val eyeH = 12f * blink
        drawRoundRect(look.eyes, topLeft = Offset(-18f, -19f + (12f - eyeH) / 2f), size = Size(10f, eyeH), cornerRadius = CornerRadius(4f))
        drawRoundRect(look.eyes, topLeft = Offset(8f, -19f + (12f - eyeH) / 2f), size = Size(10f, eyeH), cornerRadius = CornerRadius(4f))
    }

    private fun DrawScope.drawFace(blink: Float) {
        drawRoundRect(look.skin, topLeft = Offset(-27f, -31f), size = Size(54f, 34f), cornerRadius = CornerRadius(16f))
        val eyeH = 11f * blink
        for (side in -1..1 step 2) {
            val cx = side * 11f
            drawOval(look.eyes, topLeft = Offset(cx - 4.5f, -15f + (11f - eyeH) / 2f), size = Size(9f, eyeH))
            if (blink > 0.5f) drawCircle(Color.White, radius = 2f, center = Offset(cx + 1.5f, -12f))
        }
        if (look.mask) {
            drawRoundRect(look.bodyDark, topLeft = Offset(-28f, -5f), size = Size(56f, 11f), cornerRadius = CornerRadius(5f))
        } else {
            drawCircle(blush, radius = 5f, center = Offset(-19f, -2f))
            drawCircle(blush, radius = 5f, center = Offset(19f, -2f))
            drawArc(mouth, startAngle = 20f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(-5f, -7f), size = Size(10f, 7f), style = mouthStroke)
        }
    }

    private fun DrawScope.drawHeadwear(time: Float, sway: Float) {
        when (look.headwear) {
            Headwear.PLUME_HELM -> rotate(sway * 0.6f, pivot = Offset(0f, -40f)) {
                drawOval(look.headAccent, topLeft = Offset(-8f, -66f), size = Size(16f, 28f))
            }
            Headwear.WIZARD_HAT -> {
                // The tip bends sideways so it never pokes into the orb floating above the head.
                val tipX = 30f + sway * 0.8f
                swayPath.reset()
                swayPath.moveTo(-26f, -40f)
                swayPath.quadraticTo(-14f, -80f, tipX, -84f)
                swayPath.quadraticTo(14f, -66f, 26f, -40f)
                swayPath.close()
                drawPath(swayPath, look.headColor)
                drawOval(look.headColor, topLeft = Offset(-44f, -47f), size = Size(88f, 16f))
                drawRoundRect(look.headAccent, topLeft = Offset(-24f, -50f), size = Size(48f, 6f), cornerRadius = CornerRadius(3f))
                drawCircle(look.headAccent, radius = 4.5f, center = Offset(-2f, -62f))
                drawCircle(look.headAccent, radius = 3.5f, center = Offset(tipX, -84f))
            }
            Headwear.HOOD -> {
                hood?.let { drawPath(it, look.headColor) }
                drawCircle(look.headAccent, radius = 4f, center = Offset(0f, -44f))
            }
            Headwear.WINGED_HELM -> {
                helmCap?.let { drawPath(it, look.headColor) }
                drawRoundRect(look.trim, topLeft = Offset(-38f, -22f), size = Size(76f, 6f), cornerRadius = CornerRadius(3f))
                drawCircle(look.trim, radius = 5f, center = Offset(0f, -36f))
                val flap = sin(time * 6f) * 8f
                wing?.let { w ->
                    withTransform({ translate(30f, -30f); rotate(-flap, pivot = Offset.Zero) }) { drawPath(w, look.headAccent) }
                    withTransform({ translate(-30f, -30f); scale(-1f, 1f, pivot = Offset.Zero); rotate(-flap, pivot = Offset.Zero) }) {
                        drawPath(w, look.headAccent)
                    }
                }
            }
            Headwear.NINJA_BAND -> {
                drawRoundRect(look.headColor, topLeft = Offset(-33f, -31f), size = Size(66f, 9f), cornerRadius = CornerRadius(4f))
                val t = sway * 1.5f
                swayPath.reset()
                swayPath.moveTo(32f, -30f)
                swayPath.quadraticTo(44f + sway, -38f, 56f + t, -26f)
                swayPath.lineTo(52f + t, -21f)
                swayPath.quadraticTo(42f + sway, -30f, 32f, -24f)
                swayPath.close()
                swayPath.moveTo(32f, -26f)
                swayPath.quadraticTo(42f + sway, -24f, 50f + t, -10f)
                swayPath.lineTo(45f + t, -8f)
                swayPath.quadraticTo(38f + sway, -18f, 31f, -21f)
                swayPath.close()
                drawPath(swayPath, look.headAccent)
                drawCircle(look.headAccent, radius = 5f, center = Offset(33f, -26f))
            }
            Headwear.TIARA -> {
                tiara?.let { drawPath(it, look.headColor) }
                drawCircle(look.headAccent, radius = 4f, center = Offset(0f, -47f))
                drawCircle(sparkle, radius = 1.6f, center = Offset(-1.2f, -48.5f))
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
