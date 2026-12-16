package io.github.youndie.pisar.pipeline

/**
 * [SpeechRegions], one frame at a time, for a channel still being recorded (B-78): each region is handed
 * to [emit] as soon as it is closed, which is after [SpeechRegions.JOIN_SECONDS] of quiet, or, in a region
 * longer than [SpeechRegions.MAX_SECONDS], as soon as the first cut is certain.
 *
 * The rules are the after-stop cut's rules. Only the threshold differs: after stop it is taken over the
 * whole channel, and here over the channel so far, recomputed every [RETHRESHOLD_FRAMES]. Where the
 * two thresholds put a region in the same place, the region is the same frames, so its recognized text can
 * be kept after stop (`TranscriptionPipeline` matches by the frames). Where they do not, the after-stop
 * pipeline recognizes that region itself, as it would without a live layer.
 */
internal class LiveRegions(
    private val emit: (Region) -> Unit,
) {
    private var levels = FloatArray(4096)
    private var size = 0
    private var threshold = SpeechRegions.ABSOLUTE_FLOOR

    /** The open region: its first frame as padded, -1 when there is none. */
    private var first = -1
    private var rawStart = -1
    private var lastLoud = -1
    private var split = false

    private var finished = false

    val frames: Int get() = size

    /**
     * No region still to be emitted starts before this frame (B-82): the open region's first frame, or,
     * with none open, the frames read less the padding a region opened by the next loud frame would take.
     * After [finish], every frame.
     */
    val done: Int
        get() =
            when {
                finished -> size
                first >= 0 -> first
                else -> maxOf(0, size - PAD)
            }

    fun add(level: Float) {
        if (size == levels.size) levels = levels.copyOf(size * 2)
        val f = size
        levels[size++] = level
        if (f % RETHRESHOLD_FRAMES == 0) threshold = SpeechRegions.threshold(levels.copyOf(size))
        if (level >= threshold) {
            if (first < 0) {
                rawStart = f
                first = maxOf(0, f - PAD)
                split = false
            }
            lastLoud = f
        } else if (first >= 0 && f - lastLoud > JOIN) {
            close(size)
        }
        // The first cut of a long region depends only on the frames up to first + MAX, and is certain once
        // the region's padded end is past that.
        while (first >= 0 && lastLoud + 1 + PAD > first + MAX && size >= first + MAX) {
            val cut = (first + SPLIT_FROM until first + MAX).minBy { levels[it] }
            emit(Region(first, cut))
            first = cut
            split = true
        }
    }

    /** The recording has ended: the open region closes at the last frame. */
    fun finish() {
        if (first >= 0) close(size)
        finished = true
    }

    private fun close(available: Int) {
        val end = minOf(available, lastLoud + 1 + PAD)
        if (split || lastLoud + 1 - rawStart >= MIN) emit(Region(first, end))
        first = -1
    }

    private companion object {
        val JOIN = SpeechRegions.frames(SpeechRegions.JOIN_SECONDS)
        val PAD = SpeechRegions.frames(SpeechRegions.PAD_SECONDS)
        val MIN = SpeechRegions.frames(SpeechRegions.MIN_SECONDS)
        val MAX = SpeechRegions.frames(SpeechRegions.MAX_SECONDS)
        val SPLIT_FROM = SpeechRegions.frames(SpeechRegions.SPLIT_FROM_SECONDS)

        /** About a second of frames. */
        const val RETHRESHOLD_FRAMES = 33
    }
}
