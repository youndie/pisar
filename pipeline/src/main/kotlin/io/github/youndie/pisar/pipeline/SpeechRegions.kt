package io.github.youndie.pisar.pipeline

/** A stretch of a channel, in frames of [SpeechRegions.FRAME_SECONDS]. */
internal data class Region(
    val first: Int,
    val end: Int,
) {
    val length: Int get() = end - first
}

/**
 * Where a channel has speech, by its level (B-17): what is cut out of a long call to transcribe it in
 * pieces (research §1.2, consequence 4), and what is skipped because nobody speaks on that channel.
 *
 * Not a voice detector — any sound above the channel's own floor counts — and that is the deviation from
 * the research's "voice activity detection": no model is needed, and the call channel's silence is digital
 * and exact. What the level cannot tell, a cough from a word, the recognizer answers with no text.
 */
internal object SpeechRegions {
    const val FRAME_SECONDS = 0.03

    /** Below this a frame is silent whatever the floor: about −50 dBFS. */
    const val ABSOLUTE_FLOOR = 0.003f

    /** How far above the channel's own floor a frame must be to count: about +12 dB. */
    const val ABOVE_FLOOR = 4f

    /** Pauses shorter than this stay inside one region. */
    const val JOIN_SECONDS = 0.6

    /** Kept on each side of a region, so the first and last syllables are not cut. */
    const val PAD_SECONDS = 0.2

    /** A region shorter than this is a click. */
    const val MIN_SECONDS = 0.3

    /** A region longer than this is cut at its quietest frame between [SPLIT_FROM_SECONDS] and here. */
    const val MAX_SECONDS = 25.0
    const val SPLIT_FROM_SECONDS = 15.0

    /** The RMS of each frame of [samples]. */
    fun levels(
        samples: FloatArray,
        sampleRate: Int,
    ): FloatArray {
        val size = (sampleRate * FRAME_SECONDS).toInt()
        return FloatArray(samples.size / size) { f ->
            var sum = 0.0
            for (i in f * size until (f + 1) * size) sum += samples[i] * samples[i]
            kotlin.math.sqrt(sum / size).toFloat()
        }
    }

    /** The threshold for one channel: [ABOVE_FLOOR] times its tenth percentile, at least [ABSOLUTE_FLOOR]. */
    fun threshold(levels: FloatArray): Float {
        if (levels.isEmpty()) return ABSOLUTE_FLOOR
        val floor = levels.sortedArray()[levels.size / 10]
        return maxOf(ABSOLUTE_FLOOR, floor * ABOVE_FLOOR)
    }

    fun regions(levels: FloatArray): List<Region> {
        val threshold = threshold(levels)
        val join = frames(JOIN_SECONDS)
        val pad = frames(PAD_SECONDS)
        val raw = mutableListOf<Region>()
        var start = -1
        var lastLoud = -1
        for (i in levels.indices) {
            if (levels[i] < threshold) continue
            if (start >= 0 && i - lastLoud > join) {
                raw += Region(start, lastLoud + 1)
                start = -1
            }
            if (start < 0) start = i
            lastLoud = i
        }
        if (start >= 0) raw += Region(start, lastLoud + 1)
        return raw
            .filter { it.length >= frames(MIN_SECONDS) }
            .map { Region(maxOf(0, it.first - pad), minOf(levels.size, it.end + pad)) }
            .fold(mutableListOf<Region>()) { merged, r ->
                val last = merged.lastOrNull()
                if (last != null &&
                    r.first <= last.end
                ) {
                    merged[merged.size - 1] = Region(last.first, maxOf(last.end, r.end))
                } else {
                    merged +=
                        r
                }
                merged
            }.flatMap { split(it, levels) }
    }

    private fun split(
        region: Region,
        levels: FloatArray,
    ): List<Region> {
        val max = frames(MAX_SECONDS)
        if (region.length <= max) return listOf(region)
        val from = region.first + frames(SPLIT_FROM_SECONDS)
        val to = region.first + max
        val cut = (from until to).minBy { levels[it] }
        return listOf(Region(region.first, cut)) + split(Region(cut, region.end), levels)
    }

    fun frames(seconds: Double): Int = (seconds / FRAME_SECONDS).toInt()
}
