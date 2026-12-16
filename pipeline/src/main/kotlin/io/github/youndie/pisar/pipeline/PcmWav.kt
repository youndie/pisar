package io.github.youndie.pisar.pipeline

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A 16-bit PCM WAV file read in pieces, never whole: an hour at 48 kHz in floats is over a gigabyte. Any
 * chunk layout is read, so a file another tool wrote works too. A data size of 0 — what the recorder's
 * header says until it is closed (B-14) — or one past the end of the file is taken from the file's length.
 */
internal class PcmWav(
    private val file: File,
) : AutoCloseable {
    private val input = RandomAccessFile(file, "r")
    val sampleRate: Int
    val channels: Int
    private val dataOffset: Long
    private val claimsNoData: Boolean
    var frames: Long
        private set

    init {
        val riff = bytes(0, 12)
        require(String(riff, 0, 4) == "RIFF" && String(riff, 8, 4) == "WAVE") { "$file is not a WAV file" }
        var at = 12L
        var rate = 0
        var count = 0
        var data = -1L
        var dataSize = 0L
        while (at + 8 <= input.length() && data < 0) {
            val head = ByteBuffer.wrap(bytes(at, 8)).order(ByteOrder.LITTLE_ENDIAN)
            val id = String(head.array(), 0, 4)
            val size = head.getInt(4).toLong() and 0xffffffffL
            if (id == "fmt ") {
                val fmt = ByteBuffer.wrap(bytes(at + 8, 16)).order(ByteOrder.LITTLE_ENDIAN)
                require(fmt.getShort(0).toInt() == 1 && fmt.getShort(14).toInt() == 16) { "$file is not 16-bit PCM" }
                count = fmt.getShort(2).toInt()
                rate = fmt.getInt(4)
            } else if (id == "data") {
                data = at + 8
                dataSize = size
            }
            at += 8 + size + (size and 1)
        }
        require(rate > 0 && count > 0 && data >= 0) { "$file has no format or no data" }
        sampleRate = rate
        channels = count
        dataOffset = data
        val available = input.length() - data
        claimsNoData = dataSize == 0L
        val claimed = if (dataSize == 0L || dataSize > available) available else dataSize
        frames = claimed / (2L * count)
    }

    /**
     * Takes in what was written since: for a file the recorder is still writing, whose header claims no
     * data (B-14), [frames] follows the file's length. A file with its sizes in place does not change.
     */
    fun refresh() {
        if (claimsNoData) frames = (input.length() - dataOffset) / (2L * channels)
    }

    val seconds: Double get() = frames.toDouble() / sampleRate

    /** [count] frames from [from], the channels averaged into one, as floats in ±1. */
    fun mono(
        from: Long,
        count: Int,
    ): FloatArray {
        val n = minOf(count.toLong(), (frames - from).coerceAtLeast(0)).toInt()
        val raw =
            ByteBuffer
                .wrap(
                    bytes(dataOffset + from * 2 * channels, n * 2 * channels),
                ).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(n)
        for (i in 0 until n) {
            var sum = 0f
            for (c in 0 until channels) sum += raw.getShort((i * channels + c) * 2) / 32768f
            out[i] = sum / channels
        }
        return out
    }

    /** [count] frames from [from] as they are stored: interleaved 16-bit samples, short at the end. */
    fun samples(
        from: Long,
        count: Int,
    ): ShortArray {
        val n = minOf(count.toLong(), (frames - from).coerceAtLeast(0)).toInt()
        val raw =
            ByteBuffer
                .wrap(
                    bytes(dataOffset + from * 2 * channels, n * 2 * channels),
                ).order(ByteOrder.LITTLE_ENDIAN)
        return ShortArray(n * channels) { raw.getShort(it * 2) }
    }

    private fun bytes(
        at: Long,
        n: Int,
    ): ByteArray {
        val b = ByteArray(n)
        input.seek(at)
        input.readFully(b)
        return b
    }

    override fun close() = input.close()
}
