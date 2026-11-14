package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.Profile
import io.github.youndie.pisar.store.Speaker
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

/** The people screen's rows from the store (B-46). */
class PeopleTest {
    private fun meeting(
        id: String,
        at: String,
    ) = Meeting(id, id, Instant.parse(at), "us.zoom.xos", 60.0, File("/m/$id"), "p", null, emptyList())

    private fun speaker(
        meeting: String,
        id: String,
        name: String?,
        profile: String? = null,
    ) = Speaker(meeting, id, name, 10.0, null, profile)

    @Test
    fun `the owner first, then everyone named, newest first, with their voices, meetings and last day`() {
        val today = LocalDate.of(2026, 11, 12)
        val a = meeting("a", "2026-11-12T07:00:00Z")
        val b = meeting("b", "2026-11-09T07:00:00Z")
        val rows =
            personRows(
                listOf(a, b),
                mapOf(
                    "a" to listOf(speaker("a", "me", "me"), speaker("a", "voice-1", "Марина", "p1")),
                    "b" to
                        listOf(
                            speaker("b", "me", "me"),
                            speaker("b", "voice-1", "Марина", "p1"),
                            speaker("b", "named-1", "Лена"),
                        ),
                ),
                listOf(Profile("p1", "Марина", 3, floatArrayOf(1f), Instant.EPOCH)),
                today,
                ZoneId.of("Europe/Moscow"),
            )
        assertEquals(listOf("Я", "Марина", "Лена"), rows.map { it.name })
        assertEquals(listOf(2, 2, 1), rows.map { it.meetings })
        assertEquals(listOf("сегодня", "сегодня", "9 ноября"), rows.map { it.last })
        assertEquals(listOf(0, 3, 0), rows.map { it.profiles })
        assertEquals(listOf(null, "p1", null), rows.map { it.profileId })
    }

    @Test
    fun `voices and meetings are counted in Russian`() {
        assertEquals(
            listOf("1 профиль голоса", "3 профиля голоса", "15 профилей голоса"),
            listOf(1, 3, 15).map(::profilesOf),
        )
        assertEquals(listOf("1 созвон", "24 созвона", "31 созвон"), listOf(1, 24, 31).map(::meetingsOf))
    }
}
