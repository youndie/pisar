package io.github.youndie.pisar.pipeline

import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResamplerTest {
    private fun tone(
        hz: Double,
        rate: Int,
        seconds: Double,
    ) = FloatArray((rate * seconds).toInt()) { (0.5 * sin(2 * PI * hz * it / rate)).toFloat() }

    private fun rms(a: FloatArray) = sqrt(a.sumOf { it.toDouble() * it } / a.size)

    @Test
    fun `a tone the diarizer can hear comes through at 16 kHz as itself`() {
        for (rate in listOf(48_000, 44_100)) {
            val out = Resampler.toRate(tone(440.0, rate, 1.0), rate, 16_000)
            assertEquals(16_000, out.size)
            val ideal = tone(440.0, 16_000, 1.0)
            val error = (100 until 15_900).maxOf { abs(out[it] - ideal[it]) }
            assertTrue(error < 2e-3, "$rate Hz: error $error")
        }
    }

    @Test
    fun `a tone above the new Nyquist is filtered out, not folded back`() {
        val out = Resampler.toRate(tone(10_000.0, 48_000, 1.0), 48_000, 16_000)
        assertTrue(rms(out.copyOfRange(100, 15_900)) < 0.005, "rms ${rms(out)}")
    }

    @Test
    fun `a file is resampled block by block exactly as a whole array would be`() {
        val file = Files.createTempFile("resample", ".wav").toFile()
        val seconds = 25 // past two of the 10 s blocks
        val samples = tone(440.0, 48_000, seconds.toDouble())
        writeWav(file, 48_000, 2, samples.size) { f, _ -> samples[f] }
        val whole = Resampler.toRate(PcmWav(file).use { it.mono(0, samples.size) }, 48_000, 16_000)
        val blocks = PcmWav(file).use { Resampler.toRate(it) }
        assertEquals(whole.size, blocks.size)
        assertTrue(whole.indices.all { abs(whole[it] - blocks[it]) < 1e-5 })
    }
}
