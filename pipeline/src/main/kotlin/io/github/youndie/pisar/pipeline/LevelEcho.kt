package io.github.youndie.pisar.pipeline

import kotlin.math.sqrt

/**
 * Whether the microphone, over a stretch of the call's clock, is the call heard through the loudspeakers,
 * by sound rather than by words: the microphone's level, in 10 ms frames, follows the call's a few tens of
 * milliseconds later. The words test ([Attribution.withoutEcho]) misses an echo the recognizer garbled —
 * on a two-hour call 82 such pieces stayed as the owner's words while the owner said nothing, every one
 * of them at a correlation of 0.56 or more, the median 0.89, the microphone at −52 dBFS against the
 * call's −25 (live test, 2026-11-14). The owner's own voice does not follow the call's level.
 */
internal class LevelEcho(
    private val call: PcmWav,
    private val microphone: PcmWav,
    /** Where the microphone's first sample is on the call's clock. */
    private val microphoneOffset: Double,
) {
    /** The best correlation of the two levels over [start]–[end], the microphone up to 300 ms behind. */
    fun correlation(
        start: Double,
        end: Double,
    ): Double {
        val from = start - MARGIN_SECONDS
        val seconds = end - start + 2 * MARGIN_SECONDS
        val mic = levels(microphone, from - microphoneOffset, seconds)
        val calls = levels(call, from - MAX_LAG_SECONDS, seconds + MAX_LAG_SECONDS)
        return envelopeCorrelation(mic, calls, (MAX_LAG_SECONDS / FRAME_SECONDS).toInt())
    }

    private fun levels(
        wav: PcmWav,
        from: Double,
        seconds: Double,
    ): FloatArray {
        val start = (from * wav.sampleRate).toLong().coerceAtLeast(0)
        val samples = wav.mono(start, (seconds * wav.sampleRate).toInt())
        // A stretch before the file's start is silence, so the frames stay on the clock.
        val lead = ((-from).coerceAtLeast(0.0) / FRAME_SECONDS).toInt()
        return FloatArray(lead) + rms(samples, (FRAME_SECONDS * wav.sampleRate).toInt())
    }

    internal companion object {
        const val FRAME_SECONDS = 0.01
        const val MAX_LAG_SECONDS = 0.3
        const val MARGIN_SECONDS = 0.2

        /** At or above this the microphone is the call's echo. */
        const val ECHO_CORRELATION = 0.5

        fun rms(
            samples: FloatArray,
            frame: Int,
        ): FloatArray =
            FloatArray(samples.size / frame) { f ->
                var sum = 0.0
                for (i in f * frame until (f + 1) * frame) sum += samples[i] * samples[i]
                sqrt(sum / frame).toFloat()
            }

        /**
         * The highest Pearson correlation of [mic] with [call] taken [maxLag] frames earlier down to none:
         * [call] starts [maxLag] frames before [mic]. A level that does not move correlates with nothing.
         */
        fun envelopeCorrelation(
            mic: FloatArray,
            call: FloatArray,
            maxLag: Int,
        ): Double {
            var best = 0.0
            for (lag in 0..maxLag) {
                val at = maxLag - lag
                val n = minOf(mic.size, call.size - at)
                if (n < MIN_FRAMES) continue
                best = maxOf(best, pearson(mic, 0, call, at, n))
            }
            return best
        }

        private const val MIN_FRAMES = 5

        private fun pearson(
            x: FloatArray,
            xi: Int,
            y: FloatArray,
            yi: Int,
            n: Int,
        ): Double {
            var mx = 0.0
            var my = 0.0
            for (i in 0 until n) {
                mx += x[xi + i]
                my += y[yi + i]
            }
            mx /= n
            my /= n
            var sxy = 0.0
            var sxx = 0.0
            var syy = 0.0
            for (i in 0 until n) {
                val dx = x[xi + i] - mx
                val dy = y[yi + i] - my
                sxy += dx * dy
                sxx += dx * dx
                syy += dy * dy
            }
            return if (sxx == 0.0 || syy == 0.0) 0.0 else sxy / sqrt(sxx * syy)
        }
    }
}
