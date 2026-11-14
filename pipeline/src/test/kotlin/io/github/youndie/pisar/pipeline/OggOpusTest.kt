package io.github.youndie.pisar.pipeline

import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A channel to Ogg Opus and back (B-55). */
class OggOpusTest {
    private val dir: File = Files.createTempDirectory("pisar-opus").toFile()

    @AfterTest
    fun clean() {
        dir.deleteRecursively()
    }

    /** Two tones a channel apart, so a swapped or merged channel shows. */
    private fun tone(
        rate: Int,
        channels: Int,
        seconds: Double,
    ): File =
        dir.resolve("in-$rate-$channels.wav").also { f ->
            writeWav(f, rate, channels, (rate * seconds).toInt()) { frame, c ->
                (0.3 * sin(2 * PI * (330 + 220 * c) * frame / rate)).toFloat()
            }
        }

    private fun decodeAll(file: File): ShortArray =
        OggOpusReader(file).use { r ->
            generateSequence { r.read() }.fold(ShortArray(0)) { acc, s -> acc + s }
        }

    /** The correlation of channel [c] of two interleaved signals over their common length. */
    private fun correlation(
        a: ShortArray,
        b: ShortArray,
        channels: Int,
        c: Int,
    ): Double {
        val n = minOf(a.size, b.size) / channels
        var ab = 0.0
        var aa = 0.0
        var bb = 0.0
        for (i in 0 until n) {
            val x = a[i * channels + c].toDouble()
            val y = b[i * channels + c].toDouble()
            ab += x * y
            aa += x * x
            bb += y * y
        }
        return ab / sqrt(aa * bb)
    }

    private fun original(wav: File): ShortArray = PcmWav(wav).use { it.samples(0, it.frames.toInt()) }

    @Test
    fun `a mono channel comes back as long as it went in, and sounding the same`() {
        val wav = tone(48_000, 1, 3.33)
        val opus = dir.resolve("mic.opus")
        assertEquals(159_840, OggOpus.encode(wav, opus))
        val back = decodeAll(opus)
        assertEquals(159_840, back.size)
        assertEquals(159_840, OggOpusReader(opus).use { it.frames })
        assertTrue(correlation(original(wav), back, 1, 0) > 0.99)
    }

    @Test
    fun `a stereo channel keeps its two channels apart`() {
        val wav = tone(48_000, 2, 2.0)
        val opus = dir.resolve("call.opus")
        OggOpus.encode(wav, opus)
        val back = decodeAll(opus)
        assertEquals(2 * 96_000, back.size)
        assertTrue(correlation(original(wav), back, 2, 0) > 0.99)
        assertTrue(correlation(original(wav), back, 2, 1) > 0.99)
    }

    @Test
    fun `a seek decodes from the second asked, as the whole decode has it there`() {
        val wav = tone(48_000, 1, 5.0)
        val opus = dir.resolve("mic.opus")
        OggOpus.encode(wav, opus)
        val whole = decodeAll(opus)
        val from =
            OggOpusReader(opus).use { r ->
                r.seek(3.1)
                generateSequence { r.read() }.fold(ShortArray(0)) { acc, s -> acc + s }
            }
        assertEquals(whole.size - 148_800, from.size)
        assertTrue(correlation(whole.copyOfRange(148_800, whole.size), from, 1, 0) > 0.999)
    }

    @Test
    fun `a 16 kHz channel is counted at its own rate in, at Opus's 48 kHz out`() {
        val wav = tone(16_000, 1, 1.0)
        val opus = dir.resolve("mic.opus")
        assertEquals(16_000, OggOpus.encode(wav, opus))
        assertEquals(48_000, OggOpusReader(opus).use { it.frames })
    }

    @Test
    fun `a rate Opus does not take is not encoded`() {
        assertFalse(OggOpus.canEncode(tone(44_100, 1, 0.5)))
        assertTrue(OggOpus.canEncode(tone(48_000, 2, 0.5)))
    }

    @Test
    fun `the file is Ogg Opus to another reader too`() {
        val afinfo = File("/usr/bin/afinfo").takeIf { it.canExecute() } ?: return
        val opus = dir.resolve("call.opus")
        OggOpus.encode(tone(48_000, 2, 2.0), opus)
        val out =
            ProcessBuilder(afinfo.path, opus.path)
                .redirectErrorStream(true)
                .start()
                .let { p ->
                    p.inputStream
                        .bufferedReader()
                        .readText()
                        .also { p.waitFor() }
                }
        assertTrue("2 ch" in out && "opus" in out, out)
        assertTrue("estimated duration: 2.0" in out, out)
    }
}
