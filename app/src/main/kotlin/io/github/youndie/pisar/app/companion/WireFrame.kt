package io.github.youndie.pisar.app.companion

import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One frame of the companion protocol: a little-endian length, a kind, a payload. */
sealed interface WireFrame {
    data class Control(
        val message: ControlMessage,
    ) : WireFrame

    data class Audio(
        val frame: AudioFrame,
    ) : WireFrame

    companion object {
        const val MAX_LENGTH = 16 shl 20
        const val CONTROL_KIND: Byte = 1
        const val AUDIO_KIND: Byte = 2

        internal val json =
            Json {
                explicitNulls = false
                encodeDefaults = false
                ignoreUnknownKeys = true
            }
    }
}

class WireException(
    message: String,
) : Exception(message)

fun WireFrame.encoded(): ByteArray {
    val (kind, payload) =
        when (this) {
            is WireFrame.Control -> {
                WireFrame.CONTROL_KIND to
                    WireFrame.json.encodeToString(ControlMessage.serializer(), message).encodeToByteArray()
            }

            is WireFrame.Audio -> {
                WireFrame.AUDIO_KIND to frame.payload()
            }
        }
    return ByteBuffer
        .allocate(5 + payload.size)
        .order(ByteOrder.LITTLE_ENDIAN)
        .putInt(payload.size + 1)
        .put(kind)
        .put(payload)
        .array()
}

private fun AudioFrame.payload(): ByteArray =
    ByteBuffer
        .allocate(AudioFrame.HEADER_SIZE + samples.size * 4)
        .order(ByteOrder.LITTLE_ENDIAN)
        .put(channel.wire.toByte())
        .putInt(sampleRate)
        .putShort(channels.toShort())
        .putLong(firstSample)
        .putLong(hostTimeNanos)
        .apply { samples.forEach { putFloat(it) } }
        .array()

/**
 * Bytes in as they arrive from the companion's stdout, whole frames out. A broken frame stops the
 * reader with its offset: it never skips ahead to guess where the next frame starts.
 */
class WireReader {
    private val buffer = ByteArrayOutputStream()
    private var consumed = 0L

    fun feed(bytes: ByteArray): List<WireFrame> {
        buffer.write(bytes)
        val all = buffer.toByteArray()
        val frames = mutableListOf<WireFrame>()
        var start = 0
        while (all.size - start >= 4) {
            val view = ByteBuffer.wrap(all, start, all.size - start).order(ByteOrder.LITTLE_ENDIAN)
            val length = view.int.toLong() and 0xFFFF_FFFFL
            val offset = consumed + start
            if (length == 0L) throw WireException("a frame of length 0 at $offset")
            if (length >
                WireFrame.MAX_LENGTH
            ) {
                throw WireException("a frame of $length bytes at $offset, above ${WireFrame.MAX_LENGTH}")
            }
            if (all.size - start - 4 < length) break
            val kind = all[start + 4]
            val payload = all.copyOfRange(start + 5, start + 4 + length.toInt())
            frames +=
                when (kind) {
                    WireFrame.CONTROL_KIND -> WireFrame.Control(decodeControl(payload, offset))
                    WireFrame.AUDIO_KIND -> WireFrame.Audio(decodeAudio(payload))
                    else -> throw WireException("unknown frame kind $kind at $offset")
                }
            start += 4 + length.toInt()
        }
        buffer.reset()
        buffer.write(all, start, all.size - start)
        consumed += start
        return frames
    }

    private fun decodeControl(
        payload: ByteArray,
        offset: Long,
    ): ControlMessage =
        try {
            WireFrame.json.decodeFromString(ControlMessage.serializer(), payload.decodeToString())
        } catch (e: IllegalArgumentException) {
            throw WireException("control frame at $offset: ${e.message}")
        }

    private fun decodeAudio(payload: ByteArray): AudioFrame {
        if (payload.size <
            AudioFrame.HEADER_SIZE
        ) {
            throw WireException("an audio payload of ${payload.size} bytes is shorter than its header")
        }
        val view = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val channel =
            when (val wire = view.get().toInt()) {
                0 -> AudioFrame.Channel.Call
                1 -> AudioFrame.Channel.Microphone
                else -> throw WireException("unknown channel $wire")
            }
        val rate = view.int
        val channels = view.short.toInt() and 0xFFFF
        val first = view.long
        val host = view.long
        val sampleBytes = payload.size - AudioFrame.HEADER_SIZE
        if (sampleBytes % 4 != 0 || channels == 0 || (sampleBytes / 4) % channels != 0) {
            throw WireException("$sampleBytes bytes of samples do not make whole frames of $channels channels")
        }
        val samples = FloatArray(sampleBytes / 4) { view.float }
        return AudioFrame(channel, rate, channels, first, host, samples)
    }
}
