package io.github.youndie.pisar.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals

class AttributionTest {
    /** A piece of [text], one word per 0.5 s from [start]. */
    private fun piece(
        channel: Channel,
        start: Double,
        text: String,
    ): Piece {
        val words = text.split(' ').mapIndexed { i, w -> Word(w, start + i * 0.5, start + i * 0.5 + 0.4) }
        return Piece(channel, start, words.last().end, words)
    }

    @Test
    fun `the microphone's copy of what the call said is its echo, and is dropped`() {
        val call = listOf(piece(Channel.Call, 10.0, "we ship the release on Friday"))
        val echo = piece(Channel.Microphone, 10.1, "We ship the release on Friday.")
        val (kept, dropped) = Attribution.withoutEcho(listOf(echo), call)
        assertEquals(emptyList(), kept)
        assertEquals(1, dropped)
    }

    @Test
    fun `the owner's own words are kept, over the call or not`() {
        val call = listOf(piece(Channel.Call, 10.0, "we ship the release on Friday"))
        val own = piece(Channel.Microphone, 10.5, "no wait the tests are red")
        val later = piece(Channel.Microphone, 20.0, "we ship the release on Friday")
        assertEquals(listOf(own, later), Attribution.withoutEcho(listOf(own, later), call).first)
    }

    @Test
    fun `the owner's answer made of the question's words and the reply's is kept`() {
        // B-83, the demo's line 5: the question before it and the reply after it hold 6 of its 9 words.
        val call =
            listOf(
                piece(Channel.Call, 30.0, "нашли проблему с оплатой на старых версиях это займет еще неделю"),
                piece(Channel.Call, 40.0, "вместе с тестированием сам фикс небольшой"),
            )
        val answer =
            piece(Channel.Microphone, 35.0, "неделю на исправление или неделю вместе с повторным тестированием")
        assertEquals(listOf(answer), Attribution.withoutEcho(listOf(answer), call).first)
    }

    @Test
    fun `a call piece is split where the voice changes`() {
        val turns = listOf(VoiceTurn("voice-1", 0.0, 1.2), VoiceTurn("voice-2", 1.2, 3.0))
        val segments = Attribution.split(piece(Channel.Call, 0.0, "are we done yes we are"), turns)
        assertEquals(
            listOf("are we done" to "voice-1", "yes we are" to "voice-2"),
            segments.map { it.text to it.speaker },
        )
        assertEquals(1.5, segments[1].start, 1e-9)
        assertEquals(2.9, segments[1].end, 1e-9)
    }

    @Test
    fun `a word in no turn takes the nearest within a second, else its neighbours' voice`() {
        // The words at 2.0 and 2.5 s are past voice-1's turn; 2.0 is within a second of it, 2.5 is not.
        val turns = listOf(VoiceTurn("voice-1", 0.0, 1.4))
        val segments = Attribution.split(piece(Channel.Call, 0.0, "one two three four five six"), turns)
        assertEquals(listOf("voice-1"), segments.map { it.speaker })
        assertEquals(
            listOf<String?>(null),
            Attribution.split(piece(Channel.Call, 30.0, "far away"), turns).map { it.speaker },
        )
        // "hi" is in no turn: voice-2 ended 0.1 s before it, voice-1 starts 0.15 s after; the nearest wins
        // over the neighbour.
        val near = listOf(VoiceTurn("voice-2", -0.5, -0.1), VoiceTurn("voice-1", 0.55, 0.9))
        assertEquals(
            listOf("hi" to "voice-2", "there" to "voice-1"),
            Attribution.split(piece(Channel.Call, 0.0, "hi there"), near).map { it.text to it.speaker },
        )
    }

    @Test
    fun `voices are numbered in the order they are first heard`() {
        val named = Attribution.name(listOf(Turn(5.0, 6.0, 0), Turn(1.0, 2.0, 3), Turn(3.0, 4.0, 0)))
        assertEquals(listOf("voice-1", "voice-2", "voice-2"), named.map { it.voice })
        assertEquals(listOf(1.0, 3.0, 5.0), named.map { it.start })
    }
}
