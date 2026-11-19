package io.github.youndie.pisar.store

import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** B-45: an expected participant added, and a turn given to someone else. */
class EditTest {
    private val root: File = Files.createTempDirectory("pisar-edit").toFile()
    private val store = MeetingStore.open(root.resolve("pisar.db")) { Instant.parse("2026-11-13T12:00:00Z") }

    @AfterTest
    fun close() {
        store.close()
        root.deleteRecursively()
    }

    /** A meeting with three segments: voice-1 at 1 s and 4 s, voice-2 at 9 s; Марина expected. */
    private fun meeting(): String {
        val dir = root.resolve("recordings/m").apply { mkdirs() }
        dir.resolve("meta.json").writeText(
            """{"title":"m","source":"system","startedAt":"2026-11-13T10:00:00Z","participants":["Марина"]}""",
        )
        dir.resolve("transcript.json").writeText(
            """{"model":"m","audioSeconds":60.0,"segments":[""" +
                """{"channel":"call","start":1.0,"end":3.0,"text":"раз","speaker":"voice-1"},""" +
                """{"channel":"call","start":4.0,"end":6.0,"text":"два","speaker":"voice-1"},""" +
                """{"channel":"call","start":9.0,"end":11.0,"text":"три","speaker":"voice-2"}],""" +
                """"voices":[{"id":"voice-1","seconds":5.0,"embedding":[1,0]},{"id":"voice-2","seconds":2.0,"embedding":[0,1]}]}""",
        )
        return store.import(dir)
    }

    @Test
    fun `a meeting takes a new title, trimmed, the search finds it under it, and a blank one is refused`() {
        val id = meeting()
        store.retitle(id, "  Ретро спринта 47 ")
        assertEquals("Ретро спринта 47", store.meeting(id)?.title)
        assertEquals(listOf("Ретро спринта 47"), store.search("три").map { it.meetingTitle }.distinct())
        store.retitle(id, "   ")
        assertEquals("Ретро спринта 47", store.meeting(id)?.title)
    }

    @Test
    fun `an added participant comes after the expected ones, once`() {
        val id = meeting()
        store.addParticipant(id, " Лена ")
        store.addParticipant(id, "Лена")
        store.addParticipant(id, "")
        assertEquals(listOf("Марина", "Лена"), store.meeting(id)!!.participants)
    }

    @Test
    fun `a turn given to a named speaker moves its segments, and to a new name makes a speaker with no voice`() {
        val id = meeting()
        store.nameSpeaker(id, "voice-2", "Тимур")
        store.reassign(id, 1.0, 9.0, "Тимур")
        assertEquals(listOf("voice-2", "voice-2", "voice-2"), store.segments(id).map { it.speakerId })
        store.reassign(id, 4.0, 9.0, "Лена")
        assertEquals(listOf("Тимур", "Лена", "Тимур"), store.segments(id).map { it.speakerName })
        val lena = store.speakers(id).single { it.name == "Лена" }
        assertEquals("named-1", lena.id)
        assertEquals(null, lena.embedding)
    }

    @Test
    fun `merging a voice into another gives it the segments, and the voice goes`() {
        val id = meeting()
        store.mergeVoices(id, "voice-2", "voice-1")
        assertEquals(listOf("voice-1", "voice-1", "voice-1"), store.segments(id).map { it.speakerId })
        assertEquals(false, store.speakers(id).any { it.id == "voice-2" })
    }

    @Test
    fun `the known people come nearest the voice first`() {
        val id = meeting()
        store.nameSpeaker(id, "voice-1", "Анна")
        val other = meeting2()
        store.nameSpeaker(other, "voice-2", "Олег")
        assertEquals(listOf("Олег", "Анна"), store.candidates(id, "voice-2").map { it.first.name })
    }

    private fun meeting2(): String {
        val dir = root.resolve("recordings/n").apply { mkdirs() }
        dir.resolve("meta.json").writeText("""{"title":"n","source":"system","startedAt":"2026-11-13T11:00:00Z"}""")
        dir.resolve("transcript.json").writeText(
            """{"model":"m","audioSeconds":60.0,"segments":[""" +
                """{"channel":"call","start":1.0,"end":3.0,"text":"раз","speaker":"voice-2"}],""" +
                """"voices":[{"id":"voice-2","seconds":5.0,"embedding":[0.1,1]}]}""",
        )
        return store.import(dir)
    }
}
