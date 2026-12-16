package io.github.youndie.pisar.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals

class LiveLinesTest {
    private fun piece(
        channel: Channel,
        start: Double,
        end: Double,
        text: String,
    ) = LivePiece(channel, 0, 0, start, end, text, "m")

    private val call = Channel.Call
    private val mic = Channel.Microphone

    @Test
    fun `a microphone line waits until a later line starts past the echo window, and the lines after it wait too`() {
        val pieces =
            listOf(
                piece(call, 0.0, 2.0, "добрый день"),
                piece(mic, 3.0, 4.0, "привет всем"),
                piece(call, 4.5, 5.5, "начнём"),
            )
        assertEquals(listOf(0), LiveLines.settled(pieces, ended = false).map { it.index })
        val later = pieces + piece(call, 6.0, 7.0, "итак")
        assertEquals(listOf(0, 1, 2, 3), LiveLines.settled(later, ended = false).map { it.index })
        assertEquals(listOf(0, 1, 2), LiveLines.settled(pieces, ended = true).map { it.index })
    }

    @Test
    fun `a microphone line made of the call's words within the window is an echo, the owner's own words are not`() {
        val pieces =
            listOf(
                piece(call, 10.0, 12.0, "Давайте обсудим релиз."),
                piece(mic, 10.3, 12.3, "давайте обсудим релиз"),
                piece(mic, 13.0, 14.0, "я против"),
                piece(mic, 20.0, 21.0, "обсудим релиз"),
            )
        val lines = LiveLines.settled(pieces, ended = true)
        assertEquals(listOf(false, true, false, false), lines.map { it.echo })
    }
}
