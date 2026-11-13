package io.github.youndie.pisar.app.recording

import kotlin.math.log10

/**
 * The two levels the screen shows (B-35): each channel's peak, linear, 0 to 1, as last measured; `null`
 * before the first reading. During a recording both come from the frames the recorder writes; on the
 * setup sheet only the microphone's, from the companion's monitor.
 */
data class Levels(
    val call: Float? = null,
    val microphone: Float? = null,
) {
    companion object {
        val None = Levels()
    }
}

/**
 * A channel's peak a few times a second: the highest of every [intervalNanos] of host time, the
 * companion's `LevelMeter` on the app's side. A meter needs readings, not one per buffer, and the
 * highest of the interval keeps a short sound from falling between two.
 */
class LevelMeter(
    private val intervalNanos: Long = INTERVAL_NANOS,
) {
    private var since: Long? = null
    private var highest = 0f

    /** One buffer's peak at its host time; the interval's peak when one is due. */
    fun update(
        peak: Float,
        hostNanos: Long,
    ): Float? {
        highest = maxOf(highest, peak)
        val start = since ?: hostNanos
        since = start
        if (hostNanos - start < intervalNanos) return null
        val level = highest
        highest = 0f
        since = hostNanos
        return level
    }

    companion object {
        const val INTERVAL_NANOS = 100_000_000L
    }
}

/** The largest absolute sample: a buffer's peak. */
fun peak(samples: FloatArray): Float = samples.fold(0f) { acc, s -> maxOf(acc, kotlin.math.abs(s)) }

/**
 * Where a meter stands for [peak], 0 to 1: decibels from [FLOOR_DB] to full scale, as level meters read,
 * so speech sits in the middle instead of at the bottom.
 */
fun meterFraction(peak: Float?): Float {
    if (peak == null || peak <= 0f) return 0f
    val db = 20 * log10(peak.toDouble())
    return ((db - FLOOR_DB) / -FLOOR_DB).toFloat().coerceIn(0f, 1f)
}

/** The bottom of the meter: −60 dBFS, below which a channel reads empty. */
const val FLOOR_DB = -60.0
