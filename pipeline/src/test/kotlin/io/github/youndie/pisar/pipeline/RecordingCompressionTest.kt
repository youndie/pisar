package io.github.youndie.pisar.pipeline

import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A processed recording's WAV moved to Ogg Opus (B-55). */
class RecordingCompressionTest {
    private val dir: File = Files.createTempDirectory("pisar-compress").toFile()

    @AfterTest
    fun clean() {
        dir.deleteRecursively()
    }

    private fun wav(
        name: String,
        rate: Int,
        channels: Int,
    ) = writeWav(dir.resolve(name), rate, channels, rate) { f, _ -> (0.3 * sin(2 * PI * 440 * f / rate)).toFloat() }

    @Test
    fun `each channel becomes Ogg Opus, the store is told before the WAV goes, and a second run finds nothing`() {
        wav("call.wav", 48_000, 2)
        wav("mic.wav", 16_000, 1)
        val told = mutableListOf<Pair<Channel, Boolean>>()
        RecordingCompression.compress(dir) { channel, file ->
            told += channel to dir.resolve(channel.file).isFile
            assertTrue(file.isFile)
        }
        assertEquals(listOf(Channel.Call to true, Channel.Microphone to true), told)
        assertEquals(setOf("call.opus", "mic.opus"), dir.list()!!.toSet())
        assertEquals(48_000, OggOpusReader(dir.resolve("mic.opus")).use { it.frames })
        assertFalse(RecordingCompression.pending(dir))
        RecordingCompression.compress(dir) { _, _ -> error("nothing is left to move") }
    }

    @Test
    fun `a rate Opus has no mode for stays WAV, and an interrupted run is finished`() {
        wav("call.wav", 48_000, 1)
        wav("mic.wav", 44_100, 1)
        dir.resolve("call.opus.part").writeText("half a file")
        assertTrue(RecordingCompression.pending(dir))
        RecordingCompression.compress(dir)
        assertEquals(setOf("call.opus", "mic.wav"), dir.list()!!.toSet())
        assertFalse(RecordingCompression.pending(dir))
    }
}
