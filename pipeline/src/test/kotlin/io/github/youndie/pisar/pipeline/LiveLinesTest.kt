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
    fun `a microphone line waits until a call line starts past its window, and the lines after it wait too`() {
        val pieces =
            listOf(
                piece(call, 0.0, 2.0, "добрый день"),
                piece(mic, 3.0, 4.0, "привет всем"),
                piece(call, 4.2, 5.5, "начнём"),
            )
        assertEquals(listOf(0), LiveLines.settled(pieces, ended = false).map { it.index })
        val later = pieces + piece(call, 6.0, 7.0, "итак")
        assertEquals(listOf(0, 1, 2, 3), LiveLines.settled(later, ended = false).map { it.index })
        assertEquals(listOf(0, 1, 2), LiveLines.settled(pieces, ended = true).map { it.index })
    }

    @Test
    fun `a microphone line settles once the call is done past the echo window, without waiting for more speech`() {
        val pieces =
            listOf(
                piece(call, 0.0, 2.0, "добрый день"),
                piece(mic, 3.0, 4.0, "привет всем"),
                piece(call, 4.2, 5.5, "начнём"),
            )
        assertEquals(listOf(0), LiveLines.settled(pieces, ended = false, callDone = 4.5).map { it.index })
        assertEquals(listOf(0, 1, 2), LiveLines.settled(pieces, ended = false, callDone = 4.6).map { it.index })
        // The owner speaking again says nothing of the call: a later microphone line settles nothing.
        val more = pieces + piece(mic, 9.0, 10.0, "итак")
        assertEquals(listOf(0), LiveLines.settled(more, ended = false, callDone = 4.4).map { it.index })
    }

    @Test
    fun `a microphone line whose echo the call writes after it is held until the call is done, then dropped`() {
        val mine = listOf(piece(mic, 10.3, 12.3, "давайте обсудим релиз"))
        // The call's region is still open: its words are not written, and the microphone line is not given.
        assertEquals(listOf(), LiveLines.settled(mine, ended = false, callDone = 10.0))
        val echoed = mine + piece(call, 10.0, 12.0, "Давайте обсудим релиз.")
        assertEquals(listOf(), LiveLines.settled(echoed, ended = false, callDone = 12.8).map { it.index })
        val lines = LiveLines.settled(echoed, ended = false, callDone = 12.9)
        assertEquals(listOf(0 to true, 1 to false), lines.map { it.index to it.echo })
    }

    @Test
    fun `the other side saying the owner's words after the owner finished is not an echo, live`() {
        val pieces =
            listOf(
                piece(mic, 10.0, 12.0, "давайте обсудим релиз"),
                piece(call, 13.0, 15.0, "Давайте обсудим релиз."),
            )
        assertEquals(listOf(false, false), LiveLines.settled(pieces, ended = false).map { it.echo })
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
