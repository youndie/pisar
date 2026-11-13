package io.github.youndie.pisar.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecognizedTest {
    @Test
    fun `tokens become words where a space starts one, punctuation staying with its word`() {
        // What Parakeet gave for the start of its English sample.
        val heard =
            Recognized(
                text = "Ask not, you.",
                tokens = listOf(" A", "sk", " not", ",", " you", "."),
                tokenStarts = listOf(0.0f, 0.24f, 0.4f, 0.64f, 0.8f, 1.0f),
                tokenDurations = listOf(0.24f, 0.16f, 0.24f, 0.08f, 0.16f, 0.08f),
            )
        val words = heard.words(2.0)
        assertEquals(listOf("Ask", "not,", "you."), words.map { it.text })
        assertEquals(0.0, words[0].start, 1e-6)
        assertEquals(0.4, words[0].end, 1e-6)
        assertEquals(0.72, words[1].end, 1e-6)
    }

    @Test
    fun `without token times the text is one word over the piece, and silence is none`() {
        assertEquals(listOf(Word("so it goes", 0.0, 3.0)), Recognized("so it goes").words(3.0))
        assertEquals(
            listOf(Word("so", 0.0, 3.0)),
            Recognized("so", tokens = listOf(" so"), tokenStarts = emptyList()).words(3.0),
        )
        assertTrue(Recognized(" ").words(3.0).isEmpty())
    }
}
