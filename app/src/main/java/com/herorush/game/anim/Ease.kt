package com.herorush.game.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Allocation-free easing curves for per-frame game animation (t in 0..1).
 * Compose UI animations should use Compose's animate*AsState / Animatable with springs instead.
 */
object Ease {
    fun clamp01(t: Float) = if (t < 0f) 0f else if (t > 1f) 1f else t

    fun outCubic(t: Float): Float { val u = 1f - clamp01(t); return 1f - u * u * u }
    fun inCubic(t: Float): Float { val x = clamp01(t); return x * x * x }
    fun inOutSine(t: Float): Float = (-(cos(PI * clamp01(t)) - 1.0) / 2.0).toFloat()

    /** Overshoots then settles; great for "pop in" (spawns, damage numbers, rewards). */
    fun outBack(t: Float, overshoot: Float = 1.70158f): Float {
        val x = clamp01(t) - 1f
        return 1f + (overshoot + 1f) * x * x * x + overshoot * x * x
    }

    fun outElastic(t: Float): Float {
        val x = clamp01(t)
        if (x == 0f || x == 1f) return x
        val c4 = (2.0 * PI / 3.0)
        return (2.0.pow(-10.0 * x) * sin((x * 10.0 - 0.75) * c4) + 1.0).toFloat()
    }
}

fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
