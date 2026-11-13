package io.github.youndie.pisar.app.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LevelsTest {
    @Test
    fun `a level is the highest peak of its interval and comes once per interval`() {
        val meter = LevelMeter(intervalNanos = 100)
        assertNull(meter.update(0.25f, 0))
        assertNull(meter.update(0.5f, 50))
        assertEquals(0.5f, meter.update(0.125f, 100))
        assertNull(meter.update(0.25f, 150))
        assertEquals(0.25f, meter.update(0f, 200))
        assertNull(meter.update(0f, 250))
        assertEquals(0f, meter.update(0f, 300))
    }

    @Test
    fun `the meter reads decibels from -60 to full scale`() {
        assertEquals(1f, meterFraction(1f))
        assertEquals(0.5f, meterFraction(0.031622776f), 1e-4f)
        assertEquals(0f, meterFraction(0.001f), 1e-4f)
        assertEquals(0f, meterFraction(0.0001f))
        assertEquals(0f, meterFraction(0f))
        assertEquals(0f, meterFraction(null))
        assertEquals(1f, meterFraction(2f))
    }

    @Test
    fun `a buffer's peak is its largest sample either side of zero`() {
        assertEquals(0.75f, peak(floatArrayOf(0.25f, -0.75f, 0.5f)))
        assertEquals(0f, peak(FloatArray(0)))
    }
}
