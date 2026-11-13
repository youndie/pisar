package io.github.youndie.pisar.pipeline

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * A channel at its own rate to [DIARIZER_RATE], for the diarizer, which takes 16 kHz and nothing else
 * (`OfflineSpeakerDiarization.getSampleRate`). A windowed sinc with its cutoff just under the lower
 * Nyquist, applied block by block with the neighbours' samples as margins, so a whole channel never has
 * to be read at its own rate at once: an hour at 48 kHz is the 230 MB of its 16 kHz copy, not 690.
 */
internal object Resampler {
    const val DIARIZER_RATE = 16_000

    /** Input samples on each side of an output sample. */
    private const val HALF_WIDTH = 64

    /** The cutoff as a share of the lower Nyquist: the band above it is the filter's transition. */
    private const val CUTOFF = 0.96

    private const val BLOCK_SECONDS = 10

    fun toRate(
        wav: PcmWav,
        rate: Int = DIARIZER_RATE,
    ): FloatArray {
        if (wav.sampleRate == rate) return wav.mono(0, wav.frames.toInt())
        val filter = Filter(rate.toDouble() / wav.sampleRate)
        val out = FloatArray(floor(wav.frames * filter.ratio).toInt())
        val block = wav.sampleRate.toLong() * BLOCK_SECONDS
        var first = 0L
        while (first < wav.frames) {
            val from = maxOf(0L, first - HALF_WIDTH)
            val input = wav.mono(from, (first + block + HALF_WIDTH - from).toInt())
            val outFirst = ceil(first * filter.ratio).toInt()
            val outEnd = minOf(out.size, ceil(minOf(first + block, wav.frames) * filter.ratio).toInt())
            for (n in outFirst until outEnd) out[n] = filter.at(input, n / filter.ratio - from)
            first += block
        }
        return out
    }

    /** Whole arrays, for tests and short pieces. */
    fun toRate(
        input: FloatArray,
        inRate: Int,
        outRate: Int,
    ): FloatArray {
        val filter = Filter(outRate.toDouble() / inRate)
        return FloatArray(floor(input.size * filter.ratio).toInt()) { n -> filter.at(input, n / filter.ratio) }
    }

    /**
     * The windowed sinc for one ratio, tabulated at [PHASES] points per input sample and read by linear
     * interpolation: no trigonometry per sample, which over an hour would be billions of calls.
     */
    private class Filter(
        val ratio: Double,
    ) {
        private val table =
            DoubleArray(HALF_WIDTH * PHASES + 2) { i ->
                val t = i.toDouble() / PHASES
                val cutoff = CUTOFF * minOf(1.0, ratio) / 2 // cycles per input sample
                val window = if (t >= HALF_WIDTH) 0.0 else 0.5 + 0.5 * cos(PI * t / HALF_WIDTH)
                val sinc = if (t == 0.0) 1.0 else sin(2 * PI * cutoff * t) / (2 * PI * cutoff * t)
                2 * cutoff * sinc * window
            }

        /** The filtered value at [x], a position in [input]'s samples. */
        fun at(
            input: FloatArray,
            x: Double,
        ): Float {
            val centre = floor(x).toInt()
            var sum = 0.0
            for (k in maxOf(0, centre - HALF_WIDTH + 1)..minOf(input.size - 1, centre + HALF_WIDTH)) {
                val p = kotlin.math.abs(x - k) * PHASES
                val i = p.toInt()
                val h = table[i] + (table[i + 1] - table[i]) * (p - i)
                sum += input[k] * h
            }
            return sum.toFloat()
        }
    }

    private const val PHASES = 256
}
