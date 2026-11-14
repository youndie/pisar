package io.github.youndie.pisar.pipeline

import org.concentus.OpusApplication
import org.concentus.OpusDecoder
import org.concentus.OpusEncoder
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream

/**
 * A recording's channel as Ogg Opus (RFC 7845), written and read in the JVM with Concentus, the pure-Java
 * port of libopus vendored under `org.concentus` (B-55). A processed recording keeps its audio this way
 * instead of as WAV: 96 kbit/s is the owner's choice, about 43 MB an hour a channel against WAV's
 * 345 MB (mono) and 690 MB (stereo).
 */
public object OggOpus {
    /** The owner's choice (B-55): bits a second for the whole stream, mono or stereo. */
    public const val BITRATE: Int = 96_000

    /** Opus's own clock: granule positions and pre-skip count samples at 48 kHz whatever the input. */
    internal const val RATE: Int = 48_000

    /** The input rates Opus takes; anything else is left as WAV. */
    private val RATES = setOf(8_000, 12_000, 16_000, 24_000, 48_000)

    /** Packets to a page: 50 packets of 20 ms, a page a second — the granularity a seek lands on. */
    private const val PAGE_PACKETS = 50

    /** Whether [wav] is something [encode] takes: 16-bit PCM, one or two channels, at an Opus rate. */
    public fun canEncode(wav: File): Boolean =
        runCatching { PcmWav(wav).use { it.sampleRate in RATES && it.channels in 1..2 && it.frames > 0 } }
            .getOrDefault(false)

    /** [wav] encoded into [out] at [bitrate]; its frames, at the WAV's own rate. */
    public fun encode(
        wav: File,
        out: File,
        bitrate: Int = BITRATE,
    ): Long =
        PcmWav(wav).use { pcm ->
            require(
                pcm.sampleRate in RATES && pcm.channels in 1..2,
            ) { "$wav: ${pcm.sampleRate} Hz, ${pcm.channels} channels" }
            val rate = pcm.sampleRate
            val channels = pcm.channels
            val frame = rate / 50
            val scale = RATE / rate
            val encoder = OpusEncoder(rate, channels, OpusApplication.OPUS_APPLICATION_AUDIO)
            encoder.setBitrate(bitrate)
            val preSkip = (encoder.lookahead * scale).toLong()
            out.outputStream().buffered().use { stream ->
                val ogg = OggWriter(stream)
                ogg.page(listOf(head(channels, preSkip, rate)), granule = 0, first = true)
                ogg.page(listOf(tags()), granule = 0)
                val packet = ByteArray(MAX_PACKET)
                val page = mutableListOf<ByteArray>()
                // The encoder holds its lookahead back: silence after the end pushes the last real samples
                // out, and the last page's position cuts the stream where the WAV ended (RFC 7845 §4.4).
                val needed = pcm.frames + encoder.lookahead
                var encoded = 0L
                while (encoded < needed) {
                    val got = if (encoded < pcm.frames) pcm.samples(encoded, frame) else ShortArray(0)
                    val input = if (got.size == frame * channels) got else got.copyOf(frame * channels)
                    val length = encoder.encode(input, 0, frame, packet, 0, packet.size)
                    page += packet.copyOf(length)
                    encoded += frame
                    val last = encoded >= needed
                    if (page.size == PAGE_PACKETS || last) {
                        val granule = if (last) preSkip + pcm.frames * scale else encoded * scale
                        ogg.page(page, granule, last = last)
                        page.clear()
                    }
                }
            }
            pcm.frames
        }

    private const val MAX_PACKET = 4_000

    private fun head(
        channels: Int,
        preSkip: Long,
        rate: Int,
    ): ByteArray =
        ByteBuffer
            .allocate(19)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put("OpusHead".toByteArray(Charsets.US_ASCII))
            .put(1)
            .put(channels.toByte())
            .putShort(preSkip.toInt().toShort())
            .putInt(rate)
            .putShort(0)
            .put(0)
            .array()

    private fun tags(): ByteArray {
        val vendor = "pisar, Concentus".toByteArray(Charsets.UTF_8)
        return ByteBuffer
            .allocate(8 + 4 + vendor.size + 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put("OpusTags".toByteArray(Charsets.US_ASCII))
            .putInt(vendor.size)
            .put(vendor)
            .putInt(0)
            .array()
    }
}

/** Ogg pages, each a whole number of packets (RFC 3533). */
private class OggWriter(
    private val out: OutputStream,
) {
    private val serial = 0x70697361 // "pisa"
    private var sequence = 0

    fun page(
        packets: List<ByteArray>,
        granule: Long,
        first: Boolean = false,
        last: Boolean = false,
    ) {
        val lacing = packets.flatMap { p -> List(p.size / 255) { 255 } + (p.size % 255) }
        require(lacing.size <= 255) { "a page of ${lacing.size} segments" }
        val body = packets.fold(ByteArray(0)) { acc, p -> acc + p }
        val header =
            ByteBuffer
                .allocate(27 + lacing.size)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("OggS".toByteArray(Charsets.US_ASCII))
                .put(0)
                .put(((if (first) 0x02 else 0) or (if (last) 0x04 else 0)).toByte())
                .putLong(granule)
                .putInt(serial)
                .putInt(sequence++)
                .putInt(0)
                .put(lacing.size.toByte())
                .apply { lacing.forEach { put(it.toByte()) } }
                .array()
        val crc = OggCrc.of(header, body)
        ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).putInt(22, crc)
        out.write(header)
        out.write(body)
    }
}

/** Ogg's CRC-32: polynomial 0x04C11DB7, no reflection, starting at 0, with the CRC field zeroed. */
internal object OggCrc {
    private val table =
        IntArray(256) { i ->
            var r = i shl 24
            repeat(8) { r = if (r and Int.MIN_VALUE != 0) (r shl 1) xor 0x04C11DB7 else r shl 1 }
            r
        }

    fun of(vararg parts: ByteArray): Int {
        var crc = 0
        for (part in parts) {
            for (b in part) {
                crc =
                    (crc shl 8) xor table[((crc ushr 24) xor (b.toInt() and 0xff)) and 0xff]
            }
        }
        return crc
    }
}

/**
 * An Ogg Opus file decoded from any second on: 16-bit samples at 48 kHz, interleaved. Opening it reads the
 * pages' headers only, so a seek into the second hour costs a page's search, not the hour's decoding; it
 * then decodes from 80 ms before the target, as RFC 7845 §4.6 asks, and drops what precedes it.
 */
public class OggOpusReader(
    file: File,
) : AutoCloseable {
    private class Page(
        val offset: Long,
        val headerSize: Int,
        val lacing: IntArray,
        val granule: Long,
        val continued: Boolean,
    )

    private val input = RandomAccessFile(file, "r")
    private val pages = mutableListOf<Page>()
    public val channels: Int
    private val preSkip: Long
    private val firstAudioPage: Int
    private val end: Long

    /** Samples a channel, at 48 kHz, after the pre-skip and up to where the stream ends. */
    public val frames: Long

    private var decoder: OpusDecoder
    private var page = 0
    private var position = 0L
    private var target = 0L
    private val pending = ArrayDeque<ByteArray>()
    private var partial = ByteArray(0)
    private var skipContinuation = false

    init {
        var at = 0L
        var packetsBefore = 0
        var first = -1
        while (at + 27 <= input.length()) {
            val head = read(at, 27)
            require(String(head, 0, 4, Charsets.US_ASCII) == "OggS") { "$file: no Ogg page at $at" }
            val b = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
            val segments = head[26].toInt() and 0xff
            val lacing = read(at + 27, segments).map { it.toInt() and 0xff }.toIntArray()
            val p = Page(at, 27 + segments, lacing, b.getLong(6), head[5].toInt() and 0x01 != 0)
            if (first < 0 && packetsBefore >= 2) first = pages.size
            pages += p
            packetsBefore += lacing.count { it < 255 }
            at += 27 + segments + lacing.sum()
        }
        require(pages.size >= 3 && first >= 0) { "$file holds no Opus audio" }
        val opusHead = ByteBuffer.wrap(body(pages[0])).order(ByteOrder.LITTLE_ENDIAN)
        require(String(opusHead.array(), 0, 8, Charsets.US_ASCII) == "OpusHead") { "$file is not Opus" }
        channels = opusHead.get(9).toInt()
        preSkip = (opusHead.getShort(10).toInt() and 0xffff).toLong()
        firstAudioPage = first
        end = pages.last().granule
        frames = (end - preSkip).coerceAtLeast(0)
        decoder = OpusDecoder(OggOpus.RATE, channels)
        seek(0.0)
    }

    public val seconds: Double get() = frames.toDouble() / OggOpus.RATE

    /** The next samples are the ones at [seconds]. */
    public fun seek(seconds: Double) {
        target = preSkip + (seconds * OggOpus.RATE).toLong().coerceIn(0, frames)
        val from = (target - PRE_ROLL).coerceAtLeast(0)
        // The last audio page whose first sample — the previous page's granule — is at or before [from].
        var k = firstAudioPage
        while (k + 1 < pages.size && pages[k].granule <= from) k++
        page = k
        position = if (k == firstAudioPage) 0 else pages[k - 1].granule
        decoder = OpusDecoder(OggOpus.RATE, channels)
        pending.clear()
        partial = ByteArray(0)
        // A page that opens in the middle of a packet: its first piece belongs to a page not read.
        skipContinuation = pages[k].continued
    }

    /** The next decoded samples, interleaved; null at the end. */
    public fun read(): ShortArray? {
        val out = ShortArray(MAX_FRAME * channels)
        while (true) {
            val packet = nextPacket() ?: return null
            val n = decoder.decode(packet, 0, packet.size, out, 0, MAX_FRAME, false)
            val start = position
            position += n
            val keepFrom = maxOf(start, target)
            val keepTo = minOf(position, end)
            if (keepTo <= keepFrom) {
                if (start >= end) return null
                continue
            }
            return out.copyOfRange(((keepFrom - start) * channels).toInt(), ((keepTo - start) * channels).toInt())
        }
    }

    private fun nextPacket(): ByteArray? {
        while (pending.isEmpty()) {
            if (page >= pages.size) return null
            val p = pages[page++]
            val data = body(p)
            var at = 0
            var current = partial
            for (l in p.lacing) {
                current += data.copyOfRange(at, at + l)
                at += l
                if (l < 255) {
                    if (skipContinuation) skipContinuation = false else pending.addLast(current)
                    current = ByteArray(0)
                }
            }
            partial = current
        }
        return pending.removeFirst()
    }

    private fun body(p: Page): ByteArray = read(p.offset + p.headerSize, p.lacing.sum())

    private fun read(
        at: Long,
        n: Int,
    ): ByteArray {
        val b = ByteArray(n)
        input.seek(at)
        input.readFully(b)
        return b
    }

    override fun close(): Unit = input.close()

    /** This file as a line can play it from [from] seconds: 16-bit little-endian at 48 kHz. */
    public fun stream(from: Double): AudioInputStream {
        seek(from)
        val format = AudioFormat(OggOpus.RATE.toFloat(), 16, channels, true, false)
        val left = (frames - (from * OggOpus.RATE).toLong()).coerceAtLeast(0)
        val bytes =
            object : InputStream() {
                private var chunk = ByteArray(0)
                private var at = 0

                override fun read(): Int {
                    val one = ByteArray(1)
                    return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xff
                }

                override fun read(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ): Int {
                    if (len == 0) return 0
                    while (at == chunk.size) {
                        val samples = this@OggOpusReader.read() ?: return -1
                        chunk = ByteArray(samples.size * 2)
                        ByteBuffer
                            .wrap(chunk)
                            .order(ByteOrder.LITTLE_ENDIAN)
                            .asShortBuffer()
                            .put(samples)
                        at = 0
                    }
                    val n = minOf(len, chunk.size - at)
                    chunk.copyInto(b, off, at, at + n)
                    at += n
                    return n
                }

                override fun close() = this@OggOpusReader.close()
            }
        return AudioInputStream(bytes, format, left)
    }

    private companion object {
        /** 80 ms decoded before the target and dropped, so the decoder has converged when it gets there. */
        const val PRE_ROLL = 3_840L

        /** Opus's longest packet: 120 ms at 48 kHz. */
        const val MAX_FRAME = 5_760
    }
}
