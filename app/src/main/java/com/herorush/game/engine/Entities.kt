package com.herorush.game.engine

import com.herorush.game.progression.EnemyKind

/** Logical world width. Height depends on the screen aspect ratio. */
const val WORLD_WIDTH = 1000f

interface Poolable {
    var active: Boolean
}

/**
 * Fixed-size object pool. Nothing is allocated during play: obtain() reuses inactive objects and
 * returns null when full (callers must tolerate dropping cosmetic effects).
 */
class Pool<T : Poolable>(capacity: Int, factory: () -> T) {
    val items: List<T> = List(capacity) { factory() }
    private var cursor = 0

    fun obtain(): T? {
        val n = items.size
        var i = cursor
        repeat(n) {
            val item = items[i]
            if (!item.active) {
                item.active = true
                cursor = if (i + 1 == n) 0 else i + 1
                return item
            }
            i = if (i + 1 == n) 0 else i + 1
        }
        return null
    }

    fun countActive(): Int {
        var c = 0
        for (i in items.indices) if (items[i].active) c++
        return c
    }
}

class Hero {
    var x = WORLD_WIDTH / 2f
    var targetX = x
    var y = 0f
    var hp = 0.0
    var maxHp = 0.0
    var fireCooldown = 0f
    /** 1 right after a shot, decays to 0. Drives squash and orb kick. */
    var recoil = 0f
    /** 1 right after taking damage, decays to 0. */
    var hurt = 0f
    /** -1..1 lean while moving. */
    var tilt = 0f
    var alive = true
    val radius = 46f
}

class Enemy : Poolable {
    override var active = false
    var id = 0
    var kind = EnemyKind.SLIME
    var x = 0f
    var y = 0f
    var radius = 0f
    var hp = 0.0
    var maxHp = 0.0
    var speed = 0f
    var damage = 0.0
    var coinValue = 0.0
    var age = 0f
    var hitFlash = 0f
    /** Upward velocity from hits; decays exponentially. */
    var knock = 0f
    var dying = false
    var deathTime = 0f
    /** Random animation offset so enemies don't wobble in sync. */
    var phase = 0f

    val alive get() = active && !dying
}

class Projectile : Poolable {
    override var active = false
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var radius = 0f
    var damage = 0.0
    var pierceLeft = 0
    var age = 0f
    private val hitIds = IntArray(8)
    private var hitCount = 0

    fun resetHits() { hitCount = 0 }
    fun hasHit(id: Int): Boolean {
        for (i in 0 until hitCount) if (hitIds[i] == id) return true
        return false
    }
    fun markHit(id: Int) {
        if (hitCount < hitIds.size) hitIds[hitCount++] = id
    }
}

object ParticleShape {
    const val CIRCLE = 0
    const val SPARK = 1
    const val RING = 2
    const val CONFETTI = 3
}

class Particle : Poolable {
    override var active = false
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var life = 0f
    var maxLife = 1f
    var size = 0f
    var color = 0
    var gravity = 0f
    var drag = 0f
    var shape = ParticleShape.CIRCLE
    var spin = 0f
}

object TextKind {
    const val DAMAGE = 0
    const val CRIT = 1
    const val HURT = 2
    const val HEAL = 3
}

class FloatingText : Poolable {
    override var active = false
    var x = 0f
    var y = 0f
    var vy = 0f
    var age = 0f
    var life = 0f
    var value = 0
    var kind = TextKind.DAMAGE
}

class Coin : Poolable {
    override var active = false
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var startX = 0f
    var startY = 0f
    var age = 0f
    var value = 0.0
}

/** ARGB colours used by effects. Ints so the engine stays free of Compose types. */
object FxColors {
    val ORB = 0xFF7DF9FF.toInt()
    val WHITE = 0xFFFFFFFF.toInt()
    val GOLD = 0xFFFFC94A.toInt()
    val HEAL = 0xFF69F0AE.toInt()
    val HURT = 0xFFFF5A5A.toInt()
    private val CONFETTI = intArrayOf(0xFFFF5A6E.toInt(), 0xFFFFC94A.toInt(), 0xFF4FC3F7.toInt(), 0xFF69F0AE.toInt(), 0xFFB388FF.toInt())

    fun confetti(i: Int) = CONFETTI[i % CONFETTI.size]

    fun main(kind: EnemyKind): Int = when (kind) {
        EnemyKind.SLIME -> 0xFF6BCB77.toInt()
        EnemyKind.RUNNER -> 0xFFFFB347.toInt()
        EnemyKind.TANK -> 0xFF9A88D6.toInt()
        EnemyKind.BOSS -> 0xFFE84A5F.toInt()
    }

    fun dark(kind: EnemyKind): Int = when (kind) {
        EnemyKind.SLIME -> 0xFF2E8B57.toInt()
        EnemyKind.RUNNER -> 0xFFD0661F.toInt()
        EnemyKind.TANK -> 0xFF4B3B8F.toInt()
        EnemyKind.BOSS -> 0xFF8E1F2F.toInt()
    }
}
