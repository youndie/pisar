package io.github.youndie.pisar.app.playback

import io.github.youndie.pisar.pipeline.OggOpusReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.InputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.math.roundToLong

/** What the player is doing: the meeting it holds, whether it plays, and where it is, in seconds. */
data class PlayerState(
    val meetingId: String? = null,
    val playing: Boolean = false,
    val seconds: Double = 0.0,
)

/**
 * Plays a meeting's audio (B-44): its recordings — the call and the microphone, each its own 16-bit
 * WAV, or Ogg Opus once processed (B-55) — mixed into one line from any second on. Recordings of different rates cannot be summed sample by
 * sample, so then the first plays alone. One thread plays; [state] says where it is.
 */
class MeetingPlayer(
    private val open: (File) -> AudioInputStream = AudioSystem::getAudioInputStream,
    /** An Ogg Opus recording (B-55), opened already at the second asked: it seeks by page, not by decoding. */
    private val openOpus: (File, Double) -> AudioInputStream = { file, from -> OggOpusReader(file).stream(from) },
    private val line: (AudioFormat) -> SourceDataLine = AudioSystem::getSourceDataLine,
) : AutoCloseable {
    private val mutable = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = mutable.asStateFlow()

    /**
     * One playback: its thread, and its own stop flag. The interrupt alone did not stop it — a blocking
     * write to the line may swallow it and clear the flag — so a click on a turn while playing left the old
     * playback running beside the new one, both moving [state] (live test, 2026-11-14).
     */
    private class Playback {
        @Volatile var stopped = false

        @Volatile var sink: SourceDataLine? = null
        lateinit var thread: Thread
    }

    @Volatile private var run: Playback? = null

    /**
     * Plays [files] of [meetingId] from [from] seconds to [until], or to their end; whatever played before
     * stops. [until] is a voice's fragment in «Кто это?» (B-58).
     */
    @Synchronized
    fun play(
        meetingId: String,
        files: List<File>,
        from: Double,
        until: Double = Double.POSITIVE_INFINITY,
    ) {
        stop()
        if (files.isEmpty()) return
        mutable.value = PlayerState(meetingId, playing = true, seconds = from)
        val playback = Playback()
        playback.thread =
            Thread({ playOut(playback, meetingId, files, from, until) }, "pisar-player").apply { isDaemon = true }
        run = playback
        playback.thread.start()
    }

    /** Stops where it is; [state] keeps the second. */
    @Synchronized
    fun pause() {
        stop()
        mutable.value = mutable.value.copy(playing = false)
    }

    /** Moves to [seconds] without playing. */
    @Synchronized
    fun seek(
        meetingId: String,
        seconds: Double,
    ) {
        stop()
        mutable.value = PlayerState(meetingId, playing = false, seconds = seconds)
    }

    private fun stop() {
        val p = run ?: return
        run = null
        p.stopped = true
        // A write blocked on a full line returns once the line is stopped and flushed.
        p.sink?.let {
            it.stop()
            it.flush()
        }
        p.thread.interrupt()
        p.thread.join(1_000)
    }

    override fun close() = pause()

    private fun playOut(
        playback: Playback,
        meetingId: String,
        files: List<File>,
        from: Double,
        until: Double,
    ) {
        /** Only the playback still current speaks for the player: a stopped one says nothing more. */
        fun report(value: PlayerState) {
            if (!playback.stopped && run === playback) mutable.value = value
        }
        // Each stream, and whether it opened at [from] already: an Opus file seeks itself, a WAV is skipped into.
        val opened =
            files.mapNotNull { f ->
                runCatching { if (f.extension == "opus") openOpus(f, from) to true else open(f) to false }.getOrNull()
            }
        val streams = opened.map { it.first }
        try {
            val first = streams.firstOrNull() ?: return report(mutable.value.copy(playing = false))
            val rate = first.format.sampleRate
            val mixed = streams.filter { it.format.sampleRate == rate && it.format.sampleSizeInBits == 16 }
            val channels = mixed.maxOf { it.format.channels }
            val out = AudioFormat(rate, 16, channels, true, false)
            val skip = (from * rate).roundToLong().coerceAtLeast(0)
            opened.filter { (s, positioned) -> !positioned && s in mixed }.forEach { (s, _) ->
                s.skipFully(skip * s.format.frameSize)
            }
            if (playback.stopped) return
            val sink = line(out)
            playback.sink = sink
            sink.open(out)
            sink.start()
            try {
                val frames = 2048
                // The frames up to [until], or every frame there is.
                val last =
                    if (until.isFinite()) {
                        ((until - from) * rate).roundToLong().coerceAtLeast(
                            0,
                        )
                    } else {
                        Long.MAX_VALUE
                    }
                var played = 0L
                while (!playback.stopped && played < last) {
                    val chunks = mixed.map { s -> Chunk(s.readUpTo(frames * s.format.frameSize), s.format.channels) }
                    if (chunks.all { it.bytes.isEmpty() }) break
                    val pcm = mix(chunks, channels)
                    val left = last - played
                    val size = if (left >= pcm.size / (2 * channels)) pcm.size else (left * 2 * channels).toInt()
                    sink.write(pcm, 0, size)
                    played += size / (2 * channels)
                    report(PlayerState(meetingId, playing = true, seconds = from + played / rate))
                }
                if (!playback.stopped) sink.drain()
            } finally {
                sink.stop()
                sink.close()
            }
            report(mutable.value.copy(playing = false))
        } finally {
            streams.forEach { it.close() }
        }
    }
}

/** A run of 16-bit little-endian samples, [channels] to a frame. */
class Chunk(
    val bytes: ByteArray,
    val channels: Int,
)

/**
 * [chunks] summed into frames of [channels]: a mono chunk is heard in every channel, a shorter chunk is
 * silence where it ends, and a sum past 16 bits is held at its edge.
 */
fun mix(
    chunks: List<Chunk>,
    channels: Int,
): ByteArray {
    val frames = chunks.maxOf { it.bytes.size / (2 * it.channels) }
    val out = ByteArray(frames * channels * 2)
    for (f in 0 until frames) {
        for (c in 0 until channels) {
            var sum = 0
            for (ch in chunks) {
                if (f >= ch.bytes.size / (2 * ch.channels)) continue
                val i = (f * ch.channels + minOf(c, ch.channels - 1)) * 2
                sum += (ch.bytes[i].toInt() and 0xff) or (ch.bytes[i + 1].toInt() shl 8)
            }
            val v = sum.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            val o = (f * channels + c) * 2
            out[o] = v.toByte()
            out[o + 1] = (v shr 8).toByte()
        }
    }
    return out
}

private fun InputStream.readUpTo(n: Int): ByteArray {
    val buf = ByteArray(n)
    var got = 0
    while (got < n) {
        val r = read(buf, got, n - got)
        if (r < 0) break
        got += r
    }
    return if (got == n) buf else buf.copyOf(got)
}

private fun InputStream.skipFully(n: Long) {
    var left = n
    while (left > 0) {
        val s = skip(left)
        if (s <= 0) {
            if (read() < 0) return
            left--
        } else {
            left -= s
        }
    }
}
