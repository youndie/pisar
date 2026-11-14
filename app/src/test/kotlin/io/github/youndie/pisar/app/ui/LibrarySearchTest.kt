package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.SearchHit
import io.github.youndie.pisar.store.Segment
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The sidebar's search as Library_SearchResults and Library_NoResults show it (B-41). */
class LibrarySearchTest {
    private val moscow = ZoneId.of("Europe/Moscow")

    private fun meeting(
        id: String,
        title: String,
        at: String,
    ) = Meeting(id, title, Instant.parse(at), "us.zoom.xos", 600.0, File("/m/$id"), "parakeet", null, emptyList())

    private val meetings =
        listOf(
            meeting("ru", "Релиз 2.4", "2026-11-12T07:30:00Z"),
            meeting("inc", "Разбор инцидента", "2026-11-11T08:30:00Z"),
            meeting("plan", "Планирование спринта 47", "2026-11-09T07:00:00Z"),
        )

    private fun hit(
        meeting: Meeting,
        speaker: String,
        name: String?,
        text: String,
    ) = SearchHit(Segment(meeting.id, 1.0, 2.0, speaker, name, text), meeting.title, meeting.startedAt, -1.0)

    @Test
    fun `a row per meeting with its day, its count and the first match's snippet`() {
        val (ru, inc, plan) = meetings
        val groups =
            librarySearch(
                listOf(
                    hit(ru, "voice-2", "Тимур", "Миграция платёжных профилей готова"),
                    hit(ru, "voice-1", "Марина", "а миграцию когда"),
                    hit(inc, "voice-4", "Денис", "после миграции воркеры не подхватили"),
                    hit(plan, "me", null, "батчевую миграцию берём"),
                ),
                meetings,
                "миграц",
                LocalDate.of(2026, 11, 12),
                moscow,
            )
        assertEquals(listOf("Найдено в 3 созвонах"), groups.map { it.label })
        val rows = groups.single().items
        assertEquals(
            listOf("Сегодня · 2 совпадения", "Вчера · 1 совпадение", "9 ноября · 1 совпадение"),
            rows.map { it.meta },
        )
        val s = rows.map { listOf(it.snippet!!.before, it.snippet!!.hit, it.snippet!!.after) }
        assertEquals(listOf("Тимур: ", "Миграция", " платёжных профилей готова"), s[0])
        assertEquals(listOf("Денис: после ", "миграции", " воркеры не подхватили"), s[1])
        assertEquals(listOf("Я: батчевую ", "миграцию", " берём"), s[2])
    }

    @Test
    fun `nothing found is an empty list, which the sidebar words as Ничего не нашлось`() {
        assertEquals(emptyList(), librarySearch(emptyList(), meetings, "бюджет", LocalDate.of(2026, 11, 12), moscow))
    }

    @Test
    fun `an inflected query finds the word by its stem, and an unnamed voice is named by its number`() {
        assertEquals("релиз", snippet("Голос 3", "переносим релиз на пятницу", "релиза")!!.hit)
        assertEquals("Голос 3: переносим ", snippet("Голос 3", "переносим релиз на пятницу", "релиза")!!.before)
        assertNull(snippet("Я", "ничего общего", "бюджет"))
        assertEquals(
            listOf("1 созвон", "3 созвона", "5 созвонов", "12 созвонов"),
            listOf(1, 3, 5, 12).map {
                counted(it, "созвон", "созвона", "созвонов")
            },
        )
    }
}
