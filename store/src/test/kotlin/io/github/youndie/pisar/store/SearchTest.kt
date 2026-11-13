package io.github.youndie.pisar.store

import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SearchTest {
    private val root: File = Files.createTempDirectory("pisar-search").toFile()
    private val database = root.resolve("pisar.db")

    /** A processed recording with [segments] — (start, speaker, text) — as the app and the pipeline leave one. */
    private fun recording(
        name: String,
        startedAt: String,
        vararg segments: Triple<Double, String?, String>,
    ): File {
        val dir = root.resolve("recordings/$name").apply { mkdirs() }
        dir.resolve("meta.json").writeText("""{"title":"$name","source":"system","startedAt":"$startedAt"}""")
        val body =
            segments.joinToString(",") { (start, speaker, text) ->
                val who = speaker?.let { "\"$it\"" } ?: "null"
                """{"channel":"${if (speaker == "me") "microphone" else "call"}","start":$start,"end":${start + 2},"text":"$text","speaker":$who}"""
            }
        dir.resolve("transcript.json").writeText("""{"model":"m","audioSeconds":60.0,"segments":[$body]}""")
        return dir
    }

    private fun store() = MeetingStore.open(database) { Instant.parse("2026-11-13T12:00:00Z") }

    /** The brief's scenario: last week's call, Anna moving the release. */
    private fun lastWeek(store: MeetingStore): String {
        val id =
            store.import(
                recording(
                    "20261106-140000-aaaa0001",
                    "2026-11-06T14:00:00Z",
                    Triple(3.0, "me", "Давайте решим по срокам."),
                    Triple(12.5, "voice-2", "Переносим релиз на пятницу."),
                    Triple(20.0, "voice-1", "А миграцию кто проверяет?"),
                ),
            )
        store.nameSpeaker(id, "voice-2", "Анна")
        return id
    }

    @Test
    fun `a search for перенос релиза finds Anna moving the release, with her name, the meeting and the time`() {
        store().use { store ->
            val id = lastWeek(store)
            val hit = store.search("перенос релиза").first()
            assertEquals("Переносим релиз на пятницу.", hit.segment.text)
            assertEquals("Анна", hit.segment.speakerLabel)
            assertEquals(id, hit.segment.meetingId)
            assertEquals(12.5, hit.segment.startSeconds)
            assertEquals(Instant.parse("2026-11-06T14:00:00Z"), hit.meetingStartedAt)
        }
    }

    @Test
    fun `every word of the query must be in the segment`() {
        store().use { store ->
            lastWeek(store)
            assertEquals(emptyList(), store.search("перенос миграции"))
            assertEquals(listOf("А миграцию кто проверяет?"), store.search("миграция").map { it.segment.text })
        }
    }

    @Test
    fun `English words are found in their other forms, and a stem cut short still meets its longer form`() {
        store().use { store ->
            store.import(
                recording(
                    "20261110-100000-bbbb0002",
                    "2026-11-10T10:00:00Z",
                    Triple(1.0, "voice-1", "The releases are out, деплоя не было"),
                ),
            )
            assertEquals(1, store.search("release").size)
            // A longer form than the text's: only the stem, "releas", meets "releases" and "released".
            assertEquals(1, store.search("released").size)
            // Snowball cuts "деплой" to "депл" and "деплоя" to "депло": the query's stem matches as a prefix.
            assertEquals(1, store.search("деплой").size)
        }
    }

    @Test
    fun `what looks like FTS5 syntax in a query is only words`() {
        store().use { store ->
            lastWeek(store)
            // Quotes, a minus and a star are not FTS5's here: the words are релиз and пятница.
            assertEquals(1, store.search("\"релиз\" -пятница*").size)
            // OR is a word every segment would need, not FTS5's operator: with it nothing has all the words.
            assertEquals(emptyList(), store.search("релиз OR миграцию"))
            assertEquals(emptyList(), store.search("NEAR(релиз"))
            assertEquals(emptyList(), store.search("  ?!  "))
        }
    }

    @Test
    fun `ё is е to the index`() {
        store().use { store ->
            store.import(
                recording("20261111-100000-cccc0003", "2026-11-11T10:00:00Z", Triple(1.0, "me", "Ещё раз проверим")),
            )
            assertEquals(1, store.search("еще").size)
        }
    }

    @Test
    fun `the same words in two meetings come newest first`() {
        store().use { store ->
            store.import(
                recording("20261101-100000-dddd0004", "2026-11-01T10:00:00Z", Triple(1.0, "me", "релиз готов")),
            )
            store.import(
                recording("20261108-100000-eeee0005", "2026-11-08T10:00:00Z", Triple(1.0, "me", "релиз готов")),
            )
            assertEquals(
                listOf("20261108-100000-eeee0005", "20261101-100000-dddd0004"),
                store.search("релиз").map {
                    it.segment.meetingId
                },
            )
        }
    }

    @Test
    fun `a store whose index is behind its segments is indexed when it is opened`() {
        store().use { lastWeek(it) }
        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { c ->
            c.createStatement().use { it.executeUpdate("DELETE FROM segment_index") }
        }
        store().use { assertEquals(1, it.search("перенос релиза").size) }
    }

    @Test
    fun `a meeting imported again in its place is indexed once`() {
        store().use { store ->
            val id = lastWeek(store)
            store.import(root.resolve("recordings/$id"), replace = true)
            assertEquals(1, store.search("перенос релиза").size)
        }
    }

    @Test
    fun `naming a speaker the meeting does not have is refused`() {
        store().use { store ->
            val id = lastWeek(store)
            assertFailsWith<StoreException> { store.nameSpeaker(id, "voice-9", "Кто-то") }
            assertTrue(store.speakers(id).none { it.name == "Кто-то" })
        }
    }
}
