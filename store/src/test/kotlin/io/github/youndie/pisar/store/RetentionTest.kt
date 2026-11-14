package io.github.youndie.pisar.store

import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** B-22: what deleting leaves, and what expiring takes. */
class RetentionTest {
    private val root: File = Files.createTempDirectory("pisar-retention").toFile()
    private val database = root.resolve("pisar.db")
    private val store = MeetingStore.open(database) { Instant.parse("2026-11-13T12:00:00Z") }

    @AfterTest
    fun close() = store.close()

    private val anna = floatArrayOf(1f, 0.1f, 0f, 0f)
    private val elsewhere = floatArrayOf(0.9f, 0.3f, 0f, 0f)

    /** A processed meeting with audio, one segment of [text] said by voice-1 of [voice]. */
    private fun meeting(
        name: String,
        startedAt: String = "2026-11-13T10:00:00Z",
        text: String = "Переносим релиз на пятницу.",
        voice: FloatArray = anna,
    ): String {
        val dir = root.resolve("recordings/$name").apply { mkdirs() }
        dir.resolve("meta.json").writeText("""{"title":"$name","source":"system","startedAt":"$startedAt"}""")
        dir.resolve("transcript.json").writeText(
            """{"model":"m","audioSeconds":60.0,"segments":[""" +
                """{"channel":"call","start":1.0,"end":3.0,"text":"$text","speaker":"voice-1"}],""" +
                """"voices":[{"id":"voice-1","seconds":20.0,"embedding":[${voice.joinToString(",")}]}]}""",
        )
        dir.resolve("call.wav").writeBytes(ByteArray(1_000))
        dir.resolve("mic.wav").writeBytes(ByteArray(500))
        return store.import(dir)
    }

    /** Every row of every table that names the meeting, the index included. */
    private fun rowsOf(meetingId: String): Int =
        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { c ->
            listOf("participants", "speakers", "segments", "audio_files", "segment_index").sumOf { table ->
                c.prepareStatement("SELECT count(*) FROM $table WHERE meeting_id = ?").use { st ->
                    st.setString(1, meetingId)
                    st.executeQuery().use { it.getInt(1) }
                }
            } +
                c.prepareStatement("SELECT count(*) FROM meetings WHERE id = ?").use { st ->
                    st.setString(1, meetingId)
                    st.executeQuery().use { it.getInt(1) }
                }
        }

    @Test
    fun `after a deletion nothing of the meeting is left in the data directory or in a search result`() {
        val id = meeting("20261113-100000-aaaa0001")
        val dir = root.resolve("recordings/$id")
        assertEquals(1, store.search("перенос релиза").size)
        store.deleteMeeting(id)
        assertEquals(0, rowsOf(id))
        assertFalse(dir.exists())
        assertTrue(store.search("перенос релиза").isEmpty())
        assertNull(store.meeting(id))
    }

    @Test
    fun `a profile made only of a deleted meeting's voice goes with it, and so do its guesses`() {
        val first = meeting("20261110-100000-aaaa0002")
        store.nameSpeaker(first, "voice-1", "Анна")
        val next = meeting("20261113-100000-aaaa0003")
        assertEquals("Анна", store.speakers(next).single().name)
        store.deleteMeeting(first)
        assertTrue(store.profiles().isEmpty())
        assertNull(store.speakers(next).single().name)
    }

    @Test
    fun `a profile with voices in other meetings is made again from them`() {
        val first = meeting("20261110-100000-aaaa0004")
        store.nameSpeaker(first, "voice-1", "Анна")
        val second = meeting("20261111-100000-aaaa0005", voice = elsewhere)
        store.undoAutoName(second, "voice-1")
        store.nameSpeaker(second, "voice-1", "Анна")
        assertEquals(2, store.profiles().single().samples)
        store.deleteMeeting(first)
        val profile = store.profiles().single()
        assertEquals(1, profile.samples)
        val expected = VoiceMatching.normalized(elsewhere)
        assertTrue(profile.embedding.indices.all { kotlin.math.abs(profile.embedding[it] - expected[it]) < 1e-6 })
    }

    @Test
    fun `naming a voice someone else takes it out of the first profile`() {
        val first = meeting("20261110-100000-aaaa0006")
        store.nameSpeaker(first, "voice-1", "Анна")
        store.nameSpeaker(first, "voice-1", "Ольга")
        assertEquals(listOf("Ольга"), store.profiles().map { it.name })
    }

    @Test
    fun `deleting only the audio keeps the transcript, the speakers and the search`() {
        val id = meeting("20261113-100000-aaaa0007")
        val dir = root.resolve("recordings/$id")
        store.deleteAudio(id)
        assertTrue(store.audio(id).isEmpty())
        assertFalse(dir.resolve("call.wav").exists() || dir.resolve("mic.wav").exists())
        assertEquals(1, store.segments(id).size)
        assertEquals(1, store.search("перенос релиза").size)
        assertTrue(dir.resolve("transcript.json").isFile)
        assertEquals(
            AudioDeletion(id, Instant.parse("2026-11-13T12:00:00Z"), AudioDeletionReason.Owner),
            store.audioDeletion(id),
        )
    }

    @Test
    fun `audio older than the cut-off expires, newer audio stays`() {
        val old = meeting("20261001-100000-aaaa0008", startedAt = "2026-10-01T10:00:00Z")
        val recent = meeting("20261112-100000-aaaa0009", startedAt = "2026-11-12T10:00:00Z")
        assertEquals(listOf(old), store.expireAudio(Instant.parse("2026-11-01T00:00:00Z")))
        assertTrue(store.audio(old).isEmpty())
        assertEquals(AudioDeletionReason.Retention, store.audioDeletion(old)?.reason)
        assertEquals(null, store.audioDeletion(recent))
        assertEquals(2, store.audio(recent).size)
        assertEquals(1, store.segments(old).size)
        assertEquals(emptyList(), store.expireAudio(Instant.parse("2026-11-01T00:00:00Z")))
    }
}
