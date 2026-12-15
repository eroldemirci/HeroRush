package com.herorush.game.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.herorush.game.anim.Ease
import com.herorush.game.engine.GameWorld
import com.herorush.game.engine.ParticleShape
import com.herorush.game.engine.TextKind
import com.herorush.game.engine.WORLD_WIDTH
import com.herorush.game.progression.ChapterTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a [GameWorld] into a Compose DrawScope. One instance per run (it keeps small caches and
 * the "ghost" HP value). Everything inside the world transform is in world units; texts are drawn
 * afterwards in screen pixels so they keep a constant physical size on every phone.
 */
class GameRenderer(private val textMeasurer: TextMeasurer, heroId: String, capeColor: Int) {
    private val heroLook = HeroLooks.of(heroId)
    private val heroPainter = HeroPainter(heroLook, HeroLooks.cape(capeColor))
    private val enemyPainter = EnemyPainter()

    private var bgTheme: ChapterTheme? = null
    private var bgHeight = 0f
    private var bgBrush: Brush? = null
    private var edgeBrush: Brush? = null
    private var vignette: Brush? = null
    private var lowHpBrush: Brush? = null
    private var vignetteSize = Size.Zero
    private var ghostHp = -1.0

    private val textCache = HashMap<Int, TextLayoutResult>(256)
    private val textStyles = arrayOf(
        style(15, Color.White),
        style(21, Color(0xFFFFD54A)),
        style(19, Color(0xFFFF5A5A)),
        style(19, Color(0xFF69F0AE)),
    )

    private val orbCore = heroLook.orb // projectiles share the hero's orb colour
    private val coinGold = Color(0xFFFFC94A)
    private val coinRim = Color(0xFFB8860B)
    private val danger = Color(0xFFFF5A5A)
    private val hpBack = Color(0xCC0B0F22)
    private val hpGhost = Color(0xFFFFF3C4)

    fun render(ds: DrawScope, world: GameWorld) = with(ds) {
        val s = size.width / WORLD_WIDTH
        val trauma = world.shake * world.shake * 26f
        val ox = trauma * sin(world.time * 91.7f) * s
        val oy = trauma * cos(world.time * 77.3f) * s

        withTransform({
            translate(ox, oy)
            scale(s, s, pivot = Offset.Zero)
        }) {
            drawBackground(world)
            drawDangerLine(world)
            val frost = world.mods.slow > 0.0
            for (e in world.enemies.items) if (e.active) enemyPainter.draw(this, e, frost)
            drawProjectiles(world)
            val h = world.hero
            if (h.alive) {
                heroPainter.draw(this, h.x, h.y, world.time, h.recoil, h.hurt, h.tilt)
                drawHeroHp(world)
            }
            drawParticles(world)
            drawCoins(world)
        }
        drawTexts(world, s, ox, oy)
        drawScreenEffects(world)
    }

    // ------------------------------------------------------------ background

    private fun DrawScope.drawBackground(world: GameWorld) {
        val theme = world.stage.theme
        val h = world.worldHeight + 80f
        if (theme != bgTheme || h != bgHeight) {
            bgTheme = theme
            bgHeight = h
            bgBrush = Brush.verticalGradient(listOf(Color(theme.far), Color(theme.near)), startY = 0f, endY = h)
            edgeBrush = Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 0.35f), 0.08f to Color.Transparent,
                0.92f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f),
                startX = 0f, endX = WORLD_WIDTH,
            )
        }
        drawRect(bgBrush!!, topLeft = Offset(0f, -40f), size = Size(WORLD_WIDTH, h))

        // Scrolling ground bands give a sense of marching forward.
        val band = 160f
        val shift = world.scroll % (band * 2f)
        var y = -band * 2f + shift
        while (y < h) {
            drawRect(Color.White, topLeft = Offset(0f, y), size = Size(WORLD_WIDTH, band), alpha = 0.035f)
            y += band * 2f
        }

        // Deterministic decorations per tile row (no stored state, no allocation).
        val detail = Color(theme.detail)
        val accent = Color(theme.accent)
        val tile = 180f
        val first = floor((-tile - world.scroll) / tile).toInt()
        val last = ceil((h + tile - world.scroll) / tile).toInt()
        for (row in first..last) {
            val baseY = row * tile + world.scroll
            for (k in 0 until 3) {
                val dx = hash01(row, k) * WORLD_WIDTH
                val dy = baseY + hash01(row, k + 11) * tile
                when ((hash01(row, k + 23) * 3f).toInt()) {
                    0 -> { // tuft
                        drawOval(detail, topLeft = Offset(dx - 10f, dy - 14f), size = Size(8f, 22f))
                        drawOval(detail, topLeft = Offset(dx - 2f, dy - 20f), size = Size(8f, 28f))
                        drawOval(detail, topLeft = Offset(dx + 6f, dy - 13f), size = Size(8f, 20f))
                    }
                    1 -> { // stone
                        drawOval(detail, topLeft = Offset(dx - 18f, dy - 9f), size = Size(36f, 20f))
                        drawOval(accent, topLeft = Offset(dx - 10f, dy - 7f), size = Size(12f, 6f), alpha = 0.45f)
                    }
                    else -> { // sparkle dots
                        drawCircle(accent, radius = 4f, center = Offset(dx, dy), alpha = 0.55f)
                        drawCircle(accent, radius = 3f, center = Offset(dx + 14f, dy + 8f), alpha = 0.4f)
                        drawCircle(accent, radius = 2.5f, center = Offset(dx - 10f, dy + 12f), alpha = 0.35f)
                    }
                }
            }
        }
        drawRect(edgeBrush!!, topLeft = Offset(0f, -40f), size = Size(WORLD_WIDTH, h))
    }

    private fun DrawScope.drawDangerLine(world: GameWorld) {
        val y = world.hero.y - world.hero.radius * 0.4f - 20f
        val pulse = 0.25f + 0.15f * sin(world.time * 4f)
        val dash = 46f
        var x = -dash + (world.time * 40f) % dash
        while (x < WORLD_WIDTH) {
            drawRoundRect(danger, topLeft = Offset(x, y), size = Size(dash * 0.55f, 6f), cornerRadius = CornerRadius(3f), alpha = pulse)
            x += dash
        }
    }

    // ------------------------------------------------------------ entities

    private fun DrawScope.drawProjectiles(world: GameWorld) {
        for (p in world.projectiles.items) {
            if (!p.active) continue
            val speed = 1f / GameWorld.PROJECTILE_SPEED
            val nx = p.vx * speed
            val ny = p.vy * speed
            for (i in 3 downTo 1) {
                drawCircle(orbCore, radius = p.radius * (1f - i * 0.18f), center = Offset(p.x - nx * i * 16f, p.y - ny * i * 16f), alpha = 0.5f / i)
            }
            drawCircle(orbCore, radius = p.radius * 2.1f, center = Offset(p.x, p.y), alpha = 0.22f)
            drawCircle(orbCore, radius = p.radius, center = Offset(p.x, p.y))
            drawCircle(Color.White, radius = p.radius * 0.55f, center = Offset(p.x, p.y))
        }
    }

    private fun DrawScope.drawHeroHp(world: GameWorld) {
        val h = world.hero
        val frac = (h.hp / h.maxHp).toFloat().coerceIn(0f, 1f)
        if (ghostHp < 0) ghostHp = h.hp
        ghostHp = if (ghostHp > h.hp) ghostHp - max(0.4, (ghostHp - h.hp) * 0.04) else h.hp
        val ghostFrac = (ghostHp / h.maxHp).toFloat().coerceIn(0f, 1f)
        val w = 130f
        val top = h.y + 66f
        val left = h.x - w / 2f
        drawRoundRect(hpBack, topLeft = Offset(left - 3f, top - 3f), size = Size(w + 6f, 18f), cornerRadius = CornerRadius(9f))
        drawRoundRect(hpGhost, topLeft = Offset(left, top), size = Size(w * ghostFrac, 12f), cornerRadius = CornerRadius(6f))
        val color = when {
            frac > 0.5f -> Color(0xFF4CD964)
            frac > 0.25f -> Color(0xFFFFC94A)
            else -> Color(0xFFFF5A5A)
        }
        drawRoundRect(color, topLeft = Offset(left, top), size = Size(w * frac, 12f), cornerRadius = CornerRadius(6f))
    }

    private fun DrawScope.drawParticles(world: GameWorld) {
        for (p in world.particles.items) {
            if (!p.active) continue
            val f = p.life / p.maxLife
            val color = Color(p.color)
            when (p.shape) {
                ParticleShape.CIRCLE ->
                    drawCircle(color, radius = p.size * (0.4f + 0.6f * f), center = Offset(p.x, p.y), alpha = f)
                ParticleShape.SPARK ->
                    drawLine(color, Offset(p.x, p.y), Offset(p.x - p.vx * 0.035f, p.y - p.vy * 0.035f),
                        strokeWidth = p.size * f + 1f, cap = StrokeCap.Round, alpha = f)
                ParticleShape.RING ->
                    drawCircle(color, radius = p.size * Ease.outCubic(1f - f), center = Offset(p.x, p.y),
                        alpha = f * 0.8f, style = Stroke(width = 7f * f + 1f))
                ParticleShape.CONFETTI -> {
                    val w = p.size * abs(cos(p.spin))
                    drawRect(color, topLeft = Offset(p.x - w / 2f, p.y - p.size * 0.35f), size = Size(w, p.size * 0.7f), alpha = min(1f, f * 2f))
                }
            }
        }
    }

    private fun DrawScope.drawCoins(world: GameWorld) {
        for (c in world.coins.items) {
            if (!c.active) continue
            val spin = abs(cos(c.age * 9f)) * 0.75f + 0.25f
            withTransform({ scale(spin, 1f, pivot = Offset(c.x, c.y)) }) {
                drawCircle(coinRim, radius = 15f, center = Offset(c.x, c.y))
                drawCircle(coinGold, radius = 12f, center = Offset(c.x, c.y))
                drawCircle(Color.White, radius = 4f, center = Offset(c.x - 4f, c.y - 4f), alpha = 0.7f)
            }
        }
    }

    // ------------------------------------------------------------ screen space

    private fun DrawScope.drawTexts(world: GameWorld, s: Float, ox: Float, oy: Float) {
        if (textCache.size > 400) textCache.clear()
        for (t in world.texts.items) {
            if (!t.active) continue
            val layout = layoutFor(t.value, t.kind)
            val sx = t.x * s + ox
            val sy = t.y * s + oy
            val pop = if (t.age < 0.18f) Ease.outBack(t.age / 0.18f, 3f) else 1f
            val alpha = min(1f, t.life / 0.3f)
            withTransform({ scale(pop, pop, pivot = Offset(sx, sy)) }) {
                drawText(layout, topLeft = Offset(sx - layout.size.width / 2f, sy - layout.size.height / 2f), alpha = alpha)
            }
        }
    }

    private fun DrawScope.drawScreenEffects(world: GameWorld) {
        if (vignette == null || vignetteSize != size) {
            vignetteSize = size
            vignette = Brush.radialGradient(
                0f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f),
                center = Offset(size.width / 2f, size.height / 2f), radius = size.maxDimension * 0.72f,
            )
            lowHpBrush = Brush.radialGradient(
                0f to Color.Transparent, 0.55f to Color.Transparent, 1f to danger,
                center = Offset(size.width / 2f, size.height / 2f), radius = size.maxDimension * 0.7f,
            )
        }
        drawRect(vignette!!)
        val h = world.hero
        if (h.hurt > 0f) drawRect(danger, alpha = h.hurt * 0.18f)
        val hpFrac = (h.hp / h.maxHp).toFloat()
        if (h.alive && hpFrac < 0.3f) {
            val pulse = 0.5f + 0.5f * sin(world.time * 6f)
            drawRect(lowHpBrush!!, alpha = 0.25f + 0.25f * pulse)
        }
    }

    private fun layoutFor(value: Int, kind: Int): TextLayoutResult {
        val key = value * 4 + kind
        return textCache.getOrPut(key) {
            val text = when (kind) {
                TextKind.CRIT -> compact(value) + "!"
                TextKind.HURT -> "-" + compact(value)
                TextKind.HEAL -> "+" + compact(value)
                else -> compact(value)
            }
            textMeasurer.measure(text, textStyles[kind])
        }
    }

    private companion object {
        fun style(size: Int, color: Color) = TextStyle(
            color = color, fontSize = size.sp, fontWeight = FontWeight.Black,
            shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(2f, 3f), 4f),
        )

        fun compact(v: Int): String = when {
            v >= 1_000_000 -> "%.1fM".format(v / 1_000_000f)
            v >= 10_000 -> "${v / 1000}K"
            v >= 1_000 -> "%.1fK".format(v / 1000f)
            else -> v.toString()
        }

        fun hash01(a: Int, b: Int): Float {
            var h = a * 374761393 + b * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            return (h and 0xFFFFFF) / 16777215f
        }
    }
}
