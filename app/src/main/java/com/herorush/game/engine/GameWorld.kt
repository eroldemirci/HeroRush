package com.herorush.game.engine

import com.herorush.game.anim.Ease
import com.herorush.game.anim.lerpF
import com.herorush.game.progression.Balance
import com.herorush.game.progression.EnemyKind
import com.herorush.game.progression.Loot
import com.herorush.game.progression.RunModifiers
import com.herorush.game.progression.RunPerk
import com.herorush.game.progression.RunResult
import com.herorush.game.progression.StageDef
import com.herorush.game.progression.Stats
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.random.Random

/**
 * The whole run simulation. Pure Kotlin, no Android/Compose: it is driven by [update] with a fixed
 * step, which makes it deterministic for a given seed and runnable in JVM unit tests/benchmarks.
 * The renderer only reads public state.
 */
class GameWorld(
    val stage: StageDef,
    val heroStats: Stats,
    val worldHeight: Float,
    seed: Long = 42L,
    val firstClear: Boolean = true,
) {
    enum class Phase { WAVE_INTRO, FIGHTING, PERK_CHOICE, VICTORY, DEFEAT }

    companion object {
        const val STEP = 1f / 60f
        const val WAVE_INTRO_TIME = 1.3f
        const val PROJECTILE_SPEED = 1500f
        const val PROJECTILE_RADIUS = 13f
        const val MULTISHOT_SPREAD = 0.11f
        const val ORB_OFFSET_Y = 98f
        const val COIN_TARGET_X = 150f
        const val COIN_TARGET_Y = 70f
        const val COIN_POP_TIME = 0.45f
        const val COIN_FLY_TIME = 0.5f
        const val DEATH_TIME = 0.3f
        const val REPLAY_DROP_CHANCE = 0.35
        const val HERO_MARGIN = 60f
        const val BOSS_PUSHBACK = 700f
    }

    private val random = Random(seed)

    val hero = Hero()
    val enemies = Pool(256) { Enemy() }
    val projectiles = Pool(512) { Projectile() }
    val particles = Pool(1200) { Particle() }
    val texts = Pool(96) { FloatingText() }
    val coins = Pool(192) { Coin() }
    val mods = RunModifiers()

    var phase = Phase.WAVE_INTRO; private set
    var phaseTime = 0f; private set
    var waveIndex = 0; private set
    val waveCount get() = stage.waves.size
    val isBossWave get() = stage.waves[waveIndex].hasBoss

    /** Seconds since start; drives idle animations. */
    var time = 0f; private set
    /** Background scroll offset in world units. */
    var scroll = 0f; private set
    /** Screen-shake trauma 0..1 (renderer uses trauma²). */
    var shake = 0f; private set
    var coinsCollected = 0.0; private set
    /** 1 when a coin lands in the HUD, decays; drives the counter bounce. */
    var coinPulse = 0f; private set
    var kills = 0; private set
    var heroHits = 0; private set
    var steps = 0L; private set
    var perkChoices: List<RunPerk> = emptyList(); private set
    var result: RunResult? = null; private set

    val heroLineY = worldHeight - 260f

    private var hitStop = 0f
    private val spawnQueue = ArrayDeque<EnemyKind>()
    private var spawnTimer = 0f
    private var nextEnemyId = 1
    private var pendingCoinValue = 0.0
    private val grid = SpatialGrid(WORLD_WIDTH, worldHeight, 125f, 400f, 4096)

    private val critChance get() = min(heroStats.critChance + mods.bonusCritChance, Balance.MAX_CRIT_CHANCE)

    init {
        hero.y = heroLineY
        hero.maxHp = heroStats.maxHp
        hero.hp = hero.maxHp
        startWave(0)
    }

    // ---------------------------------------------------------------- input

    fun moveHeroBy(dx: Float) {
        hero.targetX = (hero.targetX + dx).coerceIn(HERO_MARGIN, WORLD_WIDTH - HERO_MARGIN)
    }

    fun setHeroTarget(x: Float) {
        hero.targetX = x.coerceIn(HERO_MARGIN, WORLD_WIDTH - HERO_MARGIN)
    }

    fun choosePerk(perk: RunPerk) {
        if (phase != Phase.PERK_CHOICE || perk !in perkChoices) return
        applyPerk(perk)
        perkChoices = emptyList()
        startWave(waveIndex + 1)
    }

    // ---------------------------------------------------------------- loop

    fun update(dt: Float) {
        steps++
        time += dt
        if (hitStop > 0f) {
            hitStop -= dt
            return
        }
        phaseTime += dt
        shake = max(0f, shake - dt * 1.6f)
        coinPulse = max(0f, coinPulse - dt * 4f)
        scroll += dt * if (phase == Phase.FIGHTING) 70f else 30f

        updateHero(dt)
        when (phase) {
            Phase.WAVE_INTRO -> if (phaseTime >= WAVE_INTRO_TIME) setPhase(Phase.FIGHTING)
            Phase.FIGHTING -> {
                updateSpawner(dt)
                updateFiring(dt)
            }
            else -> Unit
        }
        updateProjectiles(dt)
        rebuildGrid()
        resolveHits()
        updateEnemies(dt)
        updateCoins(dt)
        updateParticles(dt)
        updateTexts(dt)

        if (phase == Phase.FIGHTING && spawnQueue.isEmpty() && aliveEnemies() == 0) onWaveCleared()
    }

    fun aliveEnemies(): Int {
        var n = 0
        for (e in enemies.items) if (e.alive) n++
        return n
    }

    // ---------------------------------------------------------------- hero

    private fun updateHero(dt: Float) {
        hero.recoil = max(0f, hero.recoil - dt * 6f)
        hero.hurt = max(0f, hero.hurt - dt * 3f)
        if (!hero.alive) return
        val prev = hero.x
        hero.x += (hero.targetX - hero.x) * min(1f, dt * 16f)
        val velocity = (hero.x - prev) / dt
        val targetTilt = (velocity / 900f).coerceIn(-1f, 1f)
        hero.tilt += (targetTilt - hero.tilt) * min(1f, dt * 10f)
    }

    private fun updateFiring(dt: Float) {
        if (!hero.alive) return
        hero.fireCooldown -= dt
        if (hero.fireCooldown <= 0f) {
            val rate = heroStats.attackSpeed * mods.fireRateMult
            hero.fireCooldown = max(0f, hero.fireCooldown + (1.0 / rate).toFloat())
            shoot()
        }
    }

    private fun shoot() {
        val count = 1 + mods.extraShots
        val damage = heroStats.attack * mods.damageMult
        val originY = hero.y - ORB_OFFSET_Y
        for (i in 0 until count) {
            val p = projectiles.obtain() ?: break
            val offset = i - (count - 1) / 2f
            val angle = offset * MULTISHOT_SPREAD
            p.x = hero.x + offset * 10f
            p.y = originY
            p.vx = sin(angle) * PROJECTILE_SPEED
            p.vy = -cos(angle) * PROJECTILE_SPEED
            p.radius = PROJECTILE_RADIUS
            p.damage = damage
            p.pierceLeft = mods.pierce
            p.age = 0f
            p.resetHits()
        }
        hero.recoil = 1f
        repeat(3) {
            val a = (-PI / 2 + (random.nextFloat() - 0.5f) * 1.6f).toFloat()
            val s = 200f + random.nextFloat() * 250f
            emit(hero.x, originY, cos(a) * s, sin(a) * s, 0.18f, 3f, FxColors.ORB, ParticleShape.SPARK, drag = 4f)
        }
    }

    // ---------------------------------------------------------------- waves

    private fun setPhase(p: Phase) {
        phase = p
        phaseTime = 0f
    }

    private fun startWave(index: Int) {
        waveIndex = index
        spawnQueue.clear()
        val wave = stage.waves[index]
        val kinds = mutableListOf<EnemyKind>()
        var hasBoss = false
        for (g in wave.groups) {
            if (g.kind == EnemyKind.BOSS) hasBoss = true else repeat(g.count) { kinds += g.kind }
        }
        kinds.shuffle(random)
        if (hasBoss) kinds.add(min(2, kinds.size), EnemyKind.BOSS)
        spawnQueue.addAll(kinds)
        spawnTimer = 0f
        setPhase(Phase.WAVE_INTRO)
    }

    private fun updateSpawner(dt: Float) {
        spawnTimer -= dt
        if (spawnTimer <= 0f && spawnQueue.isNotEmpty()) {
            spawnEnemy(spawnQueue.removeFirst())
            val interval = stage.waves[waveIndex].spawnInterval.toFloat()
            spawnTimer = interval * (0.7f + random.nextFloat() * 0.6f)
        }
    }

    private fun spawnEnemy(kind: EnemyKind, x: Float? = null, y: Float? = null): Enemy? {
        val e = enemies.obtain() ?: return null
        e.id = nextEnemyId++
        e.kind = kind
        e.radius = kind.radius
        e.maxHp = kind.baseHp * stage.hpMultiplier
        e.hp = e.maxHp
        e.damage = kind.baseDamage * stage.damageMultiplier
        e.speed = kind.speed * (0.9f + random.nextFloat() * 0.2f)
        e.coinValue = kind.coins * stage.coinMultiplier * (1.0 + heroStats.coinBonus)
        e.x = x ?: if (kind == EnemyKind.BOSS) WORLD_WIDTH / 2f
        else e.radius + 30f + random.nextFloat() * (WORLD_WIDTH - 2f * (e.radius + 30f))
        e.y = y ?: (-e.radius - 10f)
        e.age = 0f
        e.hitFlash = 0f
        e.knock = 0f
        e.dying = false
        e.deathTime = 0f
        e.phase = random.nextFloat() * 6.283f
        return e
    }

    private fun onWaveCleared() {
        if (waveIndex >= waveCount - 1) {
            victory()
        } else {
            perkChoices = RunPerk.entries.filter { mods.canTake(it) }.shuffled(random).take(3)
            setPhase(Phase.PERK_CHOICE)
        }
    }

    private fun applyPerk(perk: RunPerk) {
        mods.stacks[perk.ordinal]++
        when (perk) {
            RunPerk.POWER_SHOT -> mods.damageMult += 0.25
            RunPerk.RAPID_FIRE -> mods.fireRateMult += 0.20
            RunPerk.MULTISHOT -> mods.extraShots += 1
            RunPerk.PIERCE -> mods.pierce += 1
            RunPerk.LUCKY -> mods.bonusCritChance += 0.10
            RunPerk.FROST -> mods.slow = min(0.45, mods.slow + 0.15)
            RunPerk.SECOND_WIND -> {
                hero.maxHp *= 1.10
                val heal = hero.maxHp * 0.40
                hero.hp = min(hero.maxHp, hero.hp + heal)
                spawnText(hero.x, hero.y - 130f, heal.roundToInt(), TextKind.HEAL)
                burst(hero.x, hero.y, FxColors.HEAL, FxColors.WHITE, 18, 380f)
            }
        }
    }

    private fun victory() {
        setPhase(Phase.VICTORY)
        val clear = (stage.clearReward * (1.0 + heroStats.coinBonus)).roundToLong()
        val drop = if (firstClear || random.nextDouble() < REPLAY_DROP_CHANCE) Loot.roll(random, stage.index, stage.isBoss) else null
        result = RunResult(stage.index, true, (coinsCollected + pendingCoinValue).roundToLong(), clear, kills, drop)
        repeat(90) { i ->
            val x = random.nextFloat() * WORLD_WIDTH
            emit(
                x, -20f - random.nextFloat() * 300f, (random.nextFloat() - 0.5f) * 120f, 200f + random.nextFloat() * 260f,
                2.2f + random.nextFloat(), 14f + random.nextFloat() * 8f, FxColors.confetti(i), ParticleShape.CONFETTI,
                gravity = 60f, drag = 0.5f,
            )
        }
    }

    private fun defeat() {
        hero.alive = false
        setPhase(Phase.DEFEAT)
        result = RunResult(stage.index, false, (coinsCollected + pendingCoinValue).roundToLong(), 0, kills, null)
        burst(hero.x, hero.y, 0xFF4A8FE7.toInt(), FxColors.WHITE, 40, 600f)
        ring(hero.x, hero.y, 220f, FxColors.HURT)
        shake = 1f
    }

    // ---------------------------------------------------------------- projectiles & hits

    private fun updateProjectiles(dt: Float) {
        for (p in projectiles.items) {
            if (!p.active) continue
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.age += dt
            if (p.y < -80f || p.x < -60f || p.x > WORLD_WIDTH + 60f) p.active = false
        }
    }

    private fun rebuildGrid() {
        grid.clear()
        val list = enemies.items
        for (i in list.indices) {
            val e = list[i]
            if (e.alive) grid.insert(i, e.x, e.y, e.radius + PROJECTILE_RADIUS)
        }
    }

    private fun resolveHits() {
        val list = enemies.items
        for (p in projectiles.items) {
            if (!p.active) continue
            var entry = grid.first(grid.cellAt(p.x, p.y))
            while (entry != -1) {
                val e = list[grid.value(entry)]
                entry = grid.next(entry)
                if (!e.alive || p.hasHit(e.id)) continue
                val dx = e.x - p.x
                val dy = e.y - p.y
                val rr = e.radius + p.radius
                if (dx * dx + dy * dy > rr * rr) continue
                hitEnemy(e, p)
                if (p.pierceLeft > 0) {
                    p.pierceLeft--
                    p.markHit(e.id)
                } else {
                    p.active = false
                    break
                }
            }
        }
    }

    private fun hitEnemy(e: Enemy, p: Projectile) {
        val crit = random.nextDouble() < critChance
        val damage = p.damage * if (crit) heroStats.critDamage else 1.0
        e.hp -= damage
        e.hitFlash = 0.1f
        e.knock = max(e.knock, if (e.kind == EnemyKind.BOSS) 25f else 110f)
        spawnText(e.x + (random.nextFloat() - 0.5f) * 30f, e.y - e.radius * 0.6f, damage.roundToInt(), if (crit) TextKind.CRIT else TextKind.DAMAGE)
        val color = FxColors.main(e.kind)
        repeat(if (crit) 7 else 4) {
            val a = (-PI / 2 + (random.nextFloat() - 0.5f) * 2.4f).toFloat()
            val s = 250f + random.nextFloat() * 300f
            emit(p.x, e.y + e.radius * 0.5f, cos(a) * s, sin(a) * s, 0.25f, 4f, if (crit) FxColors.GOLD else color, ParticleShape.SPARK, drag = 5f)
        }
        if (crit) {
            ring(p.x, p.y, 40f, FxColors.GOLD)
            addShake(0.05f)
        }
        if (e.hp <= 0) killEnemy(e)
    }

    private fun killEnemy(e: Enemy) {
        e.dying = true
        e.deathTime = 0f
        kills++
        val count = when (e.kind) { EnemyKind.BOSS -> 60; EnemyKind.TANK -> 26; else -> 16 }
        burst(e.x, e.y, FxColors.main(e.kind), FxColors.dark(e.kind), count, if (e.kind == EnemyKind.BOSS) 700f else 420f)
        ring(e.x, e.y, e.radius * 1.9f, FxColors.WHITE)
        dropCoins(e)
        addShake(when (e.kind) { EnemyKind.BOSS -> 0.9f; EnemyKind.TANK -> 0.25f; else -> 0.07f })
        if (e.kind == EnemyKind.BOSS) hitStop = 0.14f
    }

    private fun dropCoins(e: Enemy) {
        val n = if (e.kind == EnemyKind.BOSS) 12 else (e.coinValue / 3.0).toInt().coerceIn(1, 4)
        val value = e.coinValue / n
        repeat(n) {
            val c = coins.obtain()
            if (c == null) {
                coinsCollected += value // pool full: never lose money, just skip the animation
                return@repeat
            }
            c.x = e.x
            c.y = e.y
            c.vx = (random.nextFloat() - 0.5f) * 520f
            c.vy = -260f - random.nextFloat() * 260f
            c.age = 0f
            c.value = value
            pendingCoinValue += value
        }
    }

    // ---------------------------------------------------------------- enemies

    private fun updateEnemies(dt: Float) {
        val slowMult = (1.0 - mods.slow).toFloat()
        val knockDecay = max(0f, 1f - 7f * dt)
        val dangerY = hero.y - hero.radius * 0.4f
        for (e in enemies.items) {
            if (!e.active) continue
            if (e.dying) {
                e.deathTime += dt
                if (e.deathTime >= DEATH_TIME) e.active = false
                continue
            }
            e.age += dt
            e.hitFlash = max(0f, e.hitFlash - dt)
            e.knock *= knockDecay
            if (phase != Phase.FIGHTING) continue
            e.y += (e.speed * slowMult - e.knock) * dt
            if (e.kind == EnemyKind.RUNNER) {
                e.x = (e.x + sin(e.age * 3.2f + e.phase) * 90f * dt).coerceIn(e.radius, WORLD_WIDTH - e.radius)
            }
            if (e.y + e.radius * 0.5f >= dangerY) reachHero(e)
            if (phase == Phase.DEFEAT) return
        }
    }

    private fun reachHero(e: Enemy) {
        val damage = e.damage * (1.0 - Balance.damageReduction(heroStats.defense))
        hero.hp -= damage
        hero.hurt = 1f
        heroHits++
        addShake(0.45f)
        spawnText(hero.x, hero.y - 140f, damage.roundToInt(), TextKind.HURT)
        if (e.kind == EnemyKind.BOSS) {
            e.knock = BOSS_PUSHBACK
            ring(e.x, e.y + e.radius, 160f, FxColors.HURT)
        } else {
            e.dying = true
            e.deathTime = 0f
            burst(e.x, e.y, FxColors.main(e.kind), FxColors.HURT, 12, 380f)
        }
        if (hero.hp <= 0.0) {
            hero.hp = 0.0
            defeat()
        }
    }

    // ---------------------------------------------------------------- effects

    private fun updateCoins(dt: Float) {
        for (c in coins.items) {
            if (!c.active) continue
            c.age += dt
            if (c.age < COIN_POP_TIME) {
                c.vy += 1500f * dt
                c.vx *= max(0f, 1f - 3f * dt)
                c.x += c.vx * dt
                c.y += c.vy * dt
                c.startX = c.x
                c.startY = c.y
            } else {
                val t = (c.age - COIN_POP_TIME) / COIN_FLY_TIME
                if (t >= 1f) {
                    coinsCollected += c.value
                    pendingCoinValue -= c.value
                    coinPulse = 1f
                    c.active = false
                } else {
                    val k = Ease.inCubic(t)
                    c.x = lerpF(c.startX, COIN_TARGET_X, k)
                    c.y = lerpF(c.startY, COIN_TARGET_Y, k)
                }
            }
        }
    }

    private fun updateParticles(dt: Float) {
        for (p in particles.items) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            val d = max(0f, 1f - p.drag * dt)
            p.vx *= d
            p.vy = p.vy * d + p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.spin += dt * 12f
        }
    }

    private fun updateTexts(dt: Float) {
        for (t in texts.items) {
            if (!t.active) continue
            t.age += dt
            t.life -= dt
            if (t.life <= 0f) {
                t.active = false
                continue
            }
            t.y += t.vy * dt
            t.vy *= max(0f, 1f - 3f * dt)
        }
    }

    private fun addShake(amount: Float) {
        shake = min(1f, shake + amount)
    }

    private fun emit(
        x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float, color: Int, shape: Int,
        gravity: Float = 0f, drag: Float = 2f,
    ) {
        val p = particles.obtain() ?: return
        p.x = x; p.y = y; p.vx = vx; p.vy = vy
        p.life = life; p.maxLife = life; p.size = size; p.color = color
        p.shape = shape; p.gravity = gravity; p.drag = drag
        p.spin = random.nextFloat() * 6f
    }

    private fun burst(x: Float, y: Float, main: Int, dark: Int, count: Int, speed: Float) {
        repeat(count) { i ->
            val a = random.nextFloat() * 6.283f
            val s = speed * (0.3f + 0.7f * random.nextFloat())
            emit(x, y, cos(a) * s, sin(a) * s, 0.35f + 0.4f * random.nextFloat(), 6f + 9f * random.nextFloat(),
                if (i % 3 == 0) dark else main, ParticleShape.CIRCLE, gravity = 700f, drag = 3f)
        }
        repeat(count / 3) {
            val a = random.nextFloat() * 6.283f
            val s = speed * (0.8f + 0.6f * random.nextFloat())
            emit(x, y, cos(a) * s, sin(a) * s, 0.25f, 4f, FxColors.WHITE, ParticleShape.SPARK, drag = 4f)
        }
    }

    private fun ring(x: Float, y: Float, radius: Float, color: Int) {
        emit(x, y, 0f, 0f, 0.35f, radius, color, ParticleShape.RING, drag = 0f)
    }

    private fun spawnText(x: Float, y: Float, value: Int, kind: Int) {
        val t = texts.obtain() ?: return
        t.x = x; t.y = y
        t.vy = if (kind == TextKind.CRIT) -260f else -180f
        t.age = 0f
        t.life = if (kind == TextKind.CRIT) 0.9f else 0.7f
        t.value = value
        t.kind = kind
    }

    // ---------------------------------------------------------------- test & benchmark hooks

    /** Spawns enemies at random visible positions and skips the intro (tests/benchmarks only). */
    internal fun debugSpawn(kind: EnemyKind, count: Int) {
        if (phase == Phase.WAVE_INTRO) setPhase(Phase.FIGHTING)
        repeat(count) {
            spawnEnemy(kind, y = random.nextFloat() * (heroLineY - 300f))
        }
    }

    internal fun debugGrantPerk(perk: RunPerk) = applyPerk(perk)

    /** X of the enemy closest to the hero line, for the auto-play bot. */
    fun mostDangerousEnemyX(): Float? {
        var best: Enemy? = null
        for (e in enemies.items) if (e.alive && (best == null || e.y > best.y)) best = e
        return best?.x
    }
}
