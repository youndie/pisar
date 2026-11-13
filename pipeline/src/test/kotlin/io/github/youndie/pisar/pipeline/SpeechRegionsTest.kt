package io.github.youndie.pisar.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechRegionsTest {
    /** A floor of 0.01 everywhere — a room — and 0.2 where [loud] says. */
    private fun levels(
        size: Int,
        vararg loud: IntRange,
    ) = FloatArray(size) { i -> if (loud.any { i in it }) 0.2f else 0.01f }

    @Test
    fun `a short pause stays inside a region, a click is dropped, and each region keeps its edges`() {
        // Speech 100..149 and 165..199: the 0.45 s pause is wider than both pads together, and still
        // joins them; 300..302 is 0.09 s, a click.
        val regions = SpeechRegions.regions(levels(1000, 100..149, 165..199, 300..302))
        assertEquals(listOf(Region(94, 206)), regions)
    }

    @Test
    fun `a pause longer than the join splits regions`() {
        // 100..149, then 30 frames (0.9 s) of room, then 180..229.
        assertEquals(listOf(Region(94, 156), Region(174, 236)), SpeechRegions.regions(levels(1000, 100..149, 180..229)))
    }

    @Test
    fun `a long region is cut at its quietest frame between 15 and 25 seconds`() {
        val levels = levels(2000, 500..1499)
        levels[1200] = 0.05f // still above the threshold, but the quietest place in the window
        assertEquals(listOf(Region(494, 1200), Region(1200, 1506)), SpeechRegions.regions(levels))
    }

    @Test
    fun `the threshold rides on the channel's own floor, and digital silence has none`() {
        assertEquals(0.04f, SpeechRegions.threshold(levels(1000)), 1e-6f)
        assertEquals(SpeechRegions.ABSOLUTE_FLOOR, SpeechRegions.threshold(FloatArray(1000)))
        assertTrue(SpeechRegions.regions(FloatArray(1000)).isEmpty())
    }
}
