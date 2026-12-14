package com.herorush.game.perf

import java.util.Locale

/**
 * Rolling frame-time statistics, cheap enough to run in release builds.
 * Fed from the game loop; [report] is logged under the "HeroRushPerf" tag every few seconds
 * (see README.md, "Performance", for how to read it).
 */
class FrameStats(capacity: Int = 240) {
    private val frameNanos = LongArray(capacity)
    private val updateNanos = LongArray(capacity)
    private val scratch = LongArray(capacity)
    private var index = 0
    private var count = 0
    private var lastFrame = 0L
    private var pendingUpdate = 0L

    fun recordUpdate(nanos: Long) {
        pendingUpdate += nanos
    }

    fun onFrame(frameTimeNanos: Long) {
        if (lastFrame != 0L) {
            frameNanos[index] = frameTimeNanos - lastFrame
            updateNanos[index] = pendingUpdate
            index = (index + 1) % frameNanos.size
            if (count < frameNanos.size) count++
        }
        pendingUpdate = 0L
        lastFrame = frameTimeNanos
    }

    fun reset() {
        count = 0
        index = 0
        lastFrame = 0L
        pendingUpdate = 0L
    }

    val samples get() = count

    fun averageFrameMs(): Double = if (count == 0) 0.0 else frameNanos.take(count).average() / 1e6
    fun fps(): Double = averageFrameMs().let { if (it == 0.0) 0.0 else 1000.0 / it }
    fun averageUpdateMs(): Double = if (count == 0) 0.0 else updateNanos.take(count).average() / 1e6

    fun percentileFrameMs(p: Double): Double {
        if (count == 0) return 0.0
        System.arraycopy(frameNanos, 0, scratch, 0, count)
        scratch.sort(0, count)
        val i = ((count - 1) * p).toInt().coerceIn(0, count - 1)
        return scratch[i] / 1e6
    }

    /** Frames that took longer than 1.5× the given refresh budget (default 60 Hz). */
    fun jankFrames(budgetMs: Double = 1000.0 / 60.0): Int {
        val limit = (budgetMs * 1.5 * 1e6).toLong()
        var n = 0
        for (i in 0 until count) if (frameNanos[i] > limit) n++
        return n
    }

    fun report(): String = String.format(
        Locale.US, "fps=%.1f avg=%.2fms p95=%.2fms p99=%.2fms jank=%d/%d update=%.3fms",
        fps(), averageFrameMs(), percentileFrameMs(0.95), percentileFrameMs(0.99), jankFrames(), count, averageUpdateMs(),
    )
}
