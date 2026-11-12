package io.github.youndie.pisar.app.recording

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A 16-bit PCM WAV file written as audio arrives, its sizes patched in on [close]. 16-bit PCM because
 * the pipeline's runtime reads it without conversion (research §1.2); the samples arrive as floats and
 * are clamped to ±1.
 *
 * Until [close] the header claims no data, so a file left by a crash is still a valid, empty WAV plus
 * the bytes after it: the recorder always closes, and the header is the last thing written.
 */
class WavWriter(
    file: File,
    val sampleRate: Int,
    val channels: Int,
) : AutoCloseable {
    private val out = RandomAccessFile(file, "rw")
    private var dataBytes = 0L
    private var closed = false

    init {
        out.setLength(0)
        out.write(header(0))
    }

    /** Frames written so far, one sample per channel each. */
    val frames: Long get() = dataBytes / (2L * channels)

    fun write(samples: FloatArray) {
        val buffer = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in samples) {
            buffer.putShort((sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort())
        }
        out.write(buffer.array())
        dataBytes += samples.size * 2L
    }

    /** [frames] of silence: what a gap in capture becomes, so the file's time stays true. */
    fun writeSilence(frames: Long) {
        var left = frames * channels * 2
        val zeros = ByteArray(64 * 1024)
        while (left > 0) {
            val n = minOf(left, zeros.size.toLong()).toInt()
            out.write(zeros, 0, n)
            left -= n
        }
        dataBytes += frames * channels * 2
    }

    override fun close() {
        if (closed) return
        closed = true
        out.seek(0)
        out.write(header(dataBytes))
        out.close()
    }

    private fun header(data: Long): ByteArray =
        ByteBuffer
            .allocate(44)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray())
            .putInt((36 + data).toInt())
            .put("WAVE".toByteArray())
            .put("fmt ".toByteArray())
            .putInt(16)
            .putShort(1) // PCM
            .putShort(channels.toShort())
            .putInt(sampleRate)
            .putInt(sampleRate * channels * 2)
            .putShort((channels * 2).toShort())
            .putShort(16)
            .put("data".toByteArray())
            .putInt(data.toInt())
            .array()
}
