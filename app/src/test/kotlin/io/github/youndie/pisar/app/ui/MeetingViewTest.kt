package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.Segment
import io.github.youndie.pisar.store.Speaker
import io.github.youndie.toon.component.ToonSpeakerKind
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

/** A stored meeting as the meeting view shows it (B-40). */
class MeetingViewTest {
    private val id = "20261112-073000-aaaa0001"
    private val meeting =
        Meeting(
            id,
            "Релиз 2.4",
            Instant.parse("2026-11-12T07:30:00Z"),
            "us.zoom.xos",
            1343.0,
            File("/m/$id"),
            "parakeet",
            "wespeaker",
            listOf("Марина", "Лена"),
        )
    private val speakers =
        listOf(
            Speaker(id, "me", null, 60.0, null, null),
            Speaker(id, "voice-1", "Марина", 300.0, null, "p1"),
            Speaker(id, "voice-2", null, 120.0, null, null),
        )

    private fun seg(
        at: Double,
        who: String,
        text: String,
    ) = Segment(id, at, at + 3, who, null, text)

    private val page =
        meetingPage(
            meeting,
            speakers,
            listOf(
                seg(4.0, "voice-1", "Так, вроде все подключились."),
                seg(8.0, "voice-1", "Денис, ты с нами?"),
                seg(15.0, "voice-2", "Да, тут."),
                seg(49.0, "me", "И как прошёл?"),
            ),
            ZoneId.of("Europe/Moscow"),
        )

    @Test
    fun `a speaker's consecutive segments are one turn, from the first one's start`() {
        assertEquals(listOf("Марина", "Голос 2", "Я"), page.turns.map { it.speaker.name })
        assertEquals(listOf("Так, вроде все подключились.", "Денис, ты с нами?"), page.turns[0].paragraphs)
        assertEquals(listOf("00:04", "00:15", "00:49"), page.turns.map { timecode(it.seconds) })
    }

    @Test
    fun `the owner is Я, an unnamed voice reads Голос N, and an expected one who never spoke stands silent`() {
        assertEquals(listOf("Я", "Марина", "Голос 2", "Лена"), page.people.map { it.name })
        assertEquals(
            listOf(ToonSpeakerKind.Me, ToonSpeakerKind.Named, ToonSpeakerKind.Unnamed, ToonSpeakerKind.Unnamed),
            page.people.map { it.kind },
        )
        assertEquals(listOf(false, false, false, true), page.people.map { it.silent })
    }

    @Test
    fun `the facts are the day, the hours, the length, the app and the voices that spoke`() {
        assertEquals(listOf("Чт, 12 ноября", "10:30–10:52", "22 мин", "Zoom", "3 голоса"), page.facts)
        assertEquals("22:23", timecode(page.durationSeconds))
    }

    @Test
    fun `voices are counted in Russian`() {
        assertEquals(
            listOf("1 голос", "2 голоса", "5 голосов", "11 голосов", "21 голос", "22 голоса"),
            listOf(1, 2, 5, 11, 21, 22).map(::voices),
        )
        assertEquals("1:02:05", timecode(3725.0))
    }
}
