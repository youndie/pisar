package io.github.youndie.pisar.pipeline

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The microphone told from the call's echo by level (live test, 2026-11-14). */
class LevelEchoTest {
    /** A speech-like level: bursts of random length and loudness with pauses between, from [seed]. */
    private fun syllables(
        frames: Int,
        seed: Int,
    ): FloatArray {
        val r = Random(seed)
        val out = FloatArray(frames)
        var i = 0
        while (i < frames) {
            val on = 8 + r.nextInt(20)
            val loud = 0.3f + r.nextFloat()
            for (k in 0 until on) if (i + k < frames) out[i + k] = loud * sin(PI * k / on).toFloat()
            i += on + 3 + r.nextInt(25)
        }
        return out
    }

    @Test
    fun `the call heard through the loudspeakers follows the call's level a few frames later`() {
        val call = syllables(400, 1)
        // The microphone hears it 8 frames (80 ms) later, 28 dB quieter, with a little room noise.
        val r = Random(7)
        val mic = FloatArray(370) { i -> call[30 + i - 8] * 0.04f + r.nextFloat() * 0.002f }
        val c = LevelEcho.envelopeCorrelation(mic, call, 30)
        assertTrue(c >= LevelEcho.ECHO_CORRELATION, "echo read as $c")
    }

    @Test
    fun `the owner's own voice does not follow the call, nor does anything over a silent call`() {
        val call = syllables(400, 1)
        val own = syllables(370, 99)
        assertTrue(LevelEcho.envelopeCorrelation(own, call, 30) < LevelEcho.ECHO_CORRELATION)
        assertEquals(0.0, LevelEcho.envelopeCorrelation(own, FloatArray(400), 30))
    }

    @Test
    fun `a piece whose level follows the call is dropped though its words were garbled past the words test`() {
        val call = listOf(Piece(Channel.Call, 10.0, 12.0, listOf(Word("привет", 10.0, 10.5))))
        val garbled = Piece(Channel.Microphone, 10.1, 11.0, listOf(Word("uh", 10.1, 10.3), Word("history", 10.3, 11.0)))
        val own = Piece(Channel.Microphone, 20.0, 21.0, listOf(Word("согласен", 20.0, 21.0)))
        val level = { p: Piece -> if (p === garbled) 0.89 else 0.1 }
        val (kept, dropped) = Attribution.withoutEcho(listOf(garbled, own), call, level)
        assertEquals(listOf(own), kept)
        assertEquals(1, dropped)
        // Without the level the words alone keep the garbled echo, as they did.
        assertEquals(listOf(garbled, own), Attribution.withoutEcho(listOf(garbled, own), call).first)
    }

    @Test
    fun `rms frames are the root mean square of each frame`() {
        val r = LevelEcho.rms(floatArrayOf(1f, -1f, 0f, 0f, 0.5f), 2)
        assertEquals(listOf(1f, 0f), r.toList())
    }
}
