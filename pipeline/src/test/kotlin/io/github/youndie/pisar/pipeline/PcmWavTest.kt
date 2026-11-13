package io.github.youndie.pisar.pipeline

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class PcmWavTest {
    private val dir = Files.createTempDirectory("pisar-wav").toFile()

    @Test
    fun `stereo is averaged into one channel, past a chunk another tool put before the data`() {
        val file = dir.resolve("a.wav")
        writeWav(file, 48_000, 2, 4, extraChunk = true) { f, c -> if (f < 2) (if (c == 0) 0.5f else -0.5f) else 0.25f }
        PcmWav(file).use { wav ->
            assertEquals(48_000, wav.sampleRate)
            assertEquals(2, wav.channels)
            assertEquals(4, wav.frames)
            val mono = wav.mono(0, 4)
            assertEquals(0f, mono[0], 1e-4f)
            assertEquals(0.25f, mono[3], 1e-4f)
            assertEquals(2, wav.mono(2, 10).size)
        }
    }

    @Test
    fun `a header that claims no data, as a recording left by a crash, is read to the file's end`() {
        val file = dir.resolve("b.wav")
        writeWav(file, 16_000, 1, 1600, claimNoData = true) { _, _ -> 0.1f }
        PcmWav(file).use { wav ->
            assertEquals(1600, wav.frames)
            assertEquals(0.1, wav.seconds, 1e-9)
        }
    }
}
