package io.github.youndie.pisar.pipeline

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiveRegionsTest {
    /**
     * A channel whose quiet is digital, so the floor is the absolute one from the first frame to the last:
     * a click below the shortest region, two words joined across a short pause, a monologue long enough to
     * be cut twice, and speech that runs into the end of the recording.
     */
    private fun levels(): FloatArray {
        val random = Random(7)
        val l = FloatArray(4000)

        fun speech(
            from: Int,
            to: Int,
        ) {
            for (i in from until to) l[i] = 0.05f + random.nextFloat() * 0.15f
        }
        speech(200, 205)
        speech(300, 340)
        speech(350, 400)
        speech(600, 2400)
        speech(2600, 2700)
        speech(3900, 4000)
        return l
    }

    @Test
    fun `fed one frame at a time, it cuts what the after-stop cut does when the floor does not move`() {
        val levels = levels()
        val live = mutableListOf<Region>()
        val cutter = LiveRegions { live += it }
        levels.forEach(cutter::add)
        cutter.finish()

        val expected = SpeechRegions.regions(levels)
        assertEquals(expected, live)
        assertEquals(3, expected.count { it.first >= 594 && it.end <= 2406 }, "the monologue is cut twice: $expected")
    }

    @Test
    fun `a region is handed over within a pause of its last loud frame, not at the end of the recording`() {
        val levels = levels()
        val emittedAt = mutableListOf<Pair<Region, Int>>()
        lateinit var cutter: LiveRegions
        cutter = LiveRegions { emittedAt += it to cutter.frames }
        levels.forEach(cutter::add)

        val (words, at) = emittedAt.first()
        assertEquals(400 + SpeechRegions.frames(SpeechRegions.PAD_SECONDS), words.end)
        assertTrue(at <= 400 + SpeechRegions.frames(SpeechRegions.JOIN_SECONDS) + 1, "closed at frame $at")
        // The monologue's first part goes out while it still runs.
        assertTrue(emittedAt.any { (r, f) -> r.first < 1000 && f < 2400 }, "$emittedAt")
    }
}
