package io.github.youndie.pisar.app.companion

/**
 * PCM for one channel with the index of its first sample on that channel's counter and its host
 * time, so a gap reads as a gap and the two channels line up (research risk 5).
 */
class AudioFrame(
    val channel: Channel,
    val sampleRate: Int,
    val channels: Int,
    val firstSample: Long,
    val hostTimeNanos: Long,
    /** Interleaved, [channels] per frame. */
    val samples: FloatArray,
) {
    enum class Channel(
        val wire: Int,
    ) {
        Call(0),
        Microphone(1),
    }

    /** Frames of audio, one sample per channel each. */
    val frameCount: Int get() = if (channels == 0) 0 else samples.size / channels

    override fun equals(other: Any?): Boolean =
        other is AudioFrame &&
            channel == other.channel &&
            sampleRate == other.sampleRate &&
            channels == other.channels &&
            firstSample == other.firstSample && hostTimeNanos == other.hostTimeNanos &&
            samples.contentEquals(other.samples)

    override fun hashCode(): Int =
        listOf(channel, sampleRate, channels, firstSample, hostTimeNanos, samples.contentHashCode()).hashCode()

    override fun toString(): String =
        "AudioFrame($channel, ${sampleRate}Hz, ${channels}ch, first=$firstSample, host=$hostTimeNanos, ${samples.size} samples)"

    companion object {
        const val HEADER_SIZE = 1 + 4 + 2 + 8 + 8
    }
}
