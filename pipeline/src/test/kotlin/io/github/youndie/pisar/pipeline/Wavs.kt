package io.github.youndie.pisar.pipeline

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/**
 * A 16-bit PCM WAV of [frames] frames, each sample from [sample] (frame, channel). [extraChunk] puts an
 * odd-sized `LIST` chunk before `data`, as other tools do; [claimNoData] writes the header the recorder
 * leaves until it closes a file (B-14).
 */
internal fun writeWav(
    file: File,
    rate: Int,
    channels: Int,
    frames: Int,
    extraChunk: Boolean = false,
    claimNoData: Boolean = false,
    sample: (frame: Int, channel: Int) -> Float,
) {
    val data = frames * channels * 2
    val list = if (extraChunk) byteArrayOf(1, 2, 3) else ByteArray(0)
    val listBytes = if (extraChunk) 8 + list.size + 1 else 0
    val b = ByteBuffer.allocate(12 + 24 + listBytes + 8 + data).order(ByteOrder.LITTLE_ENDIAN)
    b.put("RIFF".toByteArray()).putInt(4 + 24 + listBytes + 8 + data).put("WAVE".toByteArray())
    b
        .put("fmt ".toByteArray())
        .putInt(16)
        .putShort(1)
        .putShort(channels.toShort())
        .putInt(rate)
    b.putInt(rate * channels * 2).putShort((channels * 2).toShort()).putShort(16)
    if (extraChunk) {
        b
            .put("LIST".toByteArray())
            .putInt(list.size)
            .put(list)
            .put(0)
    }
    b.put("data".toByteArray()).putInt(if (claimNoData) 0 else data)
    for (f in 0 until frames) {
        for (c in 0 until channels) b.putShort((sample(f, c).coerceIn(-1f, 1f) * 32767).toInt().toShort())
    }
    file.writeBytes(b.array())
}

/** A 440 Hz tone at 0.3 inside each of [speech] (seconds), silence elsewhere. */
internal fun bursts(
    rate: Int,
    vararg speech: ClosedFloatingPointRange<Double>,
): (Int, Int) -> Float =
    { frame, _ ->
        val t = frame.toDouble() / rate
        if (speech.any { t in it }) (0.3 * sin(2 * PI * 440 * t)).toFloat() else 0f
    }
