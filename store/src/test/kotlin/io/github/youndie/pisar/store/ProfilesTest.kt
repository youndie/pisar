package io.github.youndie.pisar.store

import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Voices named once and found again (B-19), on embeddings of four numbers. */
class ProfilesTest {
    private val root: File = Files.createTempDirectory("pisar-profiles").toFile()
    private val store = MeetingStore.open(root.resolve("pisar.db")) { Instant.parse("2026-11-13T12:00:00Z") }

    @AfterTest
    fun close() = store.close()

    private val anna = floatArrayOf(1f, 0.1f, 0f, 0f)
    private val oleg = floatArrayOf(0f, 1f, 0.1f, 0f)
    private val stranger = floatArrayOf(0f, 0f, 0.2f, 1f)

    /** A processed meeting with one segment per voice, the voices' embeddings as given. */
    private fun meeting(
        name: String,
        vararg voices: Pair<String, FloatArray>,
    ): String {
        val dir = root.resolve("recordings/$name").apply { mkdirs() }
        dir.resolve("meta.json").writeText("""{"title":"$name","source":"system","startedAt":"2026-11-13T10:00:00Z"}""")
        val segments =
            voices.mapIndexed {
                i,
                (id, _),
                ->
                """{"channel":"call","start":${i * 3.0},"end":${i * 3.0 + 2},"text":"слово $i","speaker":"$id"}"""
            }
        val embedded =
            voices.joinToString(
                ",",
            ) { (id, e) -> """{"id":"$id","seconds":20.0,"embedding":[${e.joinToString(",")}]}""" }
        dir.resolve("transcript.json").writeText(
            """{"model":"m","audioSeconds":60.0,"segments":[${segments.joinToString(",")}],"voices":[$embedded]}""",
        )
        return store.import(dir)
    }

    private fun near(v: FloatArray) = FloatArray(v.size) { v[it] + 0.05f * (it % 2) }

    private fun speaker(
        meeting: String,
        id: String,
    ) = store.speakers(meeting).single { it.id == id }

    @Test
    fun `a voice named in one meeting is named by itself in the next, and a stranger stays unnamed`() {
        val first = meeting("20261110-100000-aaaa0001", "voice-1" to anna, "voice-2" to oleg)
        store.nameSpeaker(first, "voice-1", "Анна")
        val profile = store.profiles().single()
        assertEquals("Анна", profile.name)
        assertEquals(1, profile.samples)

        val next = meeting("20261113-100000-aaaa0002", "voice-1" to stranger, "voice-2" to near(anna))
        val found = speaker(next, "voice-2")
        assertEquals("Анна", found.name)
        assertTrue(found.autoNamed)
        assertEquals(profile.id, found.profileId)
        assertNull(speaker(next, "voice-1").name)
        assertEquals(listOf("unnamed", "Анна"), store.segments(next).map { it.speakerLabel })
    }

    @Test
    fun `a voice as near one profile as another is named by neither`() {
        val first = meeting("20261110-100000-aaaa0003", "voice-1" to anna, "voice-2" to oleg)
        store.nameSpeaker(first, "voice-1", "Анна")
        store.nameSpeaker(first, "voice-2", "Олег")
        val between = floatArrayOf(0.7f, 0.7f, 0.05f, 0f)
        val next = meeting("20261113-100000-aaaa0004", "voice-1" to between)
        assertNull(speaker(next, "voice-1").name)
    }

    @Test
    fun `one profile names at most one voice of a meeting, the nearest`() {
        val first = meeting("20261110-100000-aaaa0005", "voice-1" to anna)
        store.nameSpeaker(first, "voice-1", "Анна")
        val next = meeting("20261113-100000-aaaa0006", "voice-1" to near(anna), "voice-2" to anna)
        assertEquals(listOf(null, "Анна"), listOf(speaker(next, "voice-1").name, speaker(next, "voice-2").name))
    }

    @Test
    fun `naming the same person again folds the voice into the profile`() {
        val first = meeting("20261110-100000-aaaa0007", "voice-1" to anna)
        store.nameSpeaker(first, "voice-1", "Анна")
        val second = meeting("20261111-100000-aaaa0008", "voice-1" to stranger)
        store.nameSpeaker(second, "voice-1", "Анна")
        val profile = store.profiles().single()
        assertEquals(2, profile.samples)
        val expected = VoiceMatching.mean(listOf(anna, stranger))
        assertTrue(profile.embedding.indices.all { kotlin.math.abs(profile.embedding[it] - expected[it]) < 1e-6 })
        assertFalse(speaker(second, "voice-1").autoNamed)
    }

    @Test
    fun `a name a profile gave can be undone, one a person gave cannot be undone that way`() {
        val first = meeting("20261110-100000-aaaa0009", "voice-1" to anna)
        store.nameSpeaker(first, "voice-1", "Анна")
        val next = meeting("20261113-100000-aaaa0010", "voice-1" to near(anna))
        store.undoAutoName(next, "voice-1")
        val undone = speaker(next, "voice-1")
        assertNull(undone.name)
        assertFalse(undone.autoNamed)
        assertNull(undone.profileId)
        store.undoAutoName(first, "voice-1")
        assertEquals("Анна", speaker(first, "voice-1").name)
    }

    @Test
    fun `deleting a profile takes the names it gave, and leaves the ones people gave`() {
        val first = meeting("20261110-100000-aaaa0011", "voice-1" to anna)
        store.nameSpeaker(first, "voice-1", "Анна")
        val next = meeting("20261113-100000-aaaa0012", "voice-1" to near(anna))
        store.deleteProfile(store.profiles().single().id)
        assertTrue(store.profiles().isEmpty())
        assertNull(speaker(next, "voice-1").name)
        val kept = speaker(first, "voice-1")
        assertEquals("Анна", kept.name)
        assertNull(kept.profileId)
    }

    @Test
    fun `the owner and unattributed speech make no profile`() {
        val dir = root.resolve("recordings/20261110-100000-aaaa0013").apply { mkdirs() }
        dir.resolve("meta.json").writeText("""{"title":"t","source":"system","startedAt":"2026-11-13T10:00:00Z"}""")
        dir.resolve("transcript.json").writeText(
            """{"model":"m","audioSeconds":10.0,"segments":[{"channel":"microphone","start":0.0,"end":1.0,"text":"я","speaker":"me"}]}""",
        )
        val id = store.import(dir)
        store.nameSpeaker(id, "me", "Пётр")
        assertTrue(store.profiles().isEmpty())
    }

    /** A unit vector at cosine [c] to (1, 0, 0, 0), turned towards the second axis. */
    private fun at(c: Double) = floatArrayOf(c.toFloat(), kotlin.math.sqrt(1 - c * c).toFloat(), 0f, 0f)

    @Test
    fun `the thresholds are the measured ones, 0_6 near and 0_1 clear`() {
        val one = mapOf("p" to floatArrayOf(1f, 0f, 0f, 0f))
        assertEquals(mapOf("v" to "p"), VoiceMatching.match(mapOf("v" to at(0.62)), one))
        assertEquals(emptyMap(), VoiceMatching.match(mapOf("v" to at(0.58)), one))
        // Two profiles, the voice at 0.9 to one: named when the other is at 0.75, not when it is at 0.85.
        val voice = floatArrayOf(0.9f, kotlin.math.sqrt(1 - 0.81f), 0f, 0f)

        fun second(c: Double): FloatArray {
            // A unit vector at cosine c to the voice, in the plane of the first two axes.
            val angle = kotlin.math.acos(0.9) + kotlin.math.acos(c)
            return floatArrayOf(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat(), 0f, 0f)
        }
        val clear = mapOf("p" to floatArrayOf(1f, 0f, 0f, 0f), "q" to second(0.75))
        assertEquals(mapOf("v" to "p"), VoiceMatching.match(mapOf("v" to voice), clear))
        val close = mapOf("p" to floatArrayOf(1f, 0f, 0f, 0f), "q" to second(0.85))
        assertEquals(emptyMap(), VoiceMatching.match(mapOf("v" to voice), close))
    }

    @Test
    fun `matching wants a near profile, clearly nearer than the next`() {
        val profiles = mapOf("a" to anna, "o" to oleg)
        assertEquals(mapOf("v" to "a"), VoiceMatching.match(mapOf("v" to near(anna)), profiles))
        assertEquals(emptyMap(), VoiceMatching.match(mapOf("v" to stranger), profiles))
        assertEquals(emptyMap(), VoiceMatching.match(mapOf("v" to anna), emptyMap()))
        assertTrue(VoiceMatching.cosine(anna, near(anna)) > VoiceMatching.NEAR)
    }

    @Test
    fun `merging two people names every voice of the first after the second, and leaves one profile`() {
        val first = meeting("20261110-100000-aaaa0101", "voice-1" to anna)
        val second = meeting("20261111-100000-aaaa0102", "voice-1" to near(anna))
        store.nameSpeaker(first, "voice-1", "Анна")
        store.nameSpeaker(second, "voice-1", "Аня")
        val (anya, annaProfile) = store.profiles().sortedBy { it.name }.let { it[1] to it[0] }
        store.mergeProfiles(anya.id, annaProfile.id)
        val left = store.profiles().single()
        assertEquals("Анна", left.name)
        assertEquals(2, left.samples)
        assertEquals("Анна", speaker(second, "voice-1").name)
    }

    @Test
    fun `a profile of the old embedding model neither names nor breaks a voice of the new one`() {
        val old = meeting("20261110-100000-aaaa0201", "voice-1" to anna)
        store.nameSpeaker(old, "voice-1", "Анна")
        val shorter = floatArrayOf(1f, 0.1f, 0f)
        val new = meeting("20261111-100000-aaaa0202", "voice-1" to shorter)
        assertNull(speaker(new, "voice-1").name)

        store.nameSpeaker(new, "voice-1", "Анна")
        val profile = store.profiles().single()
        assertEquals(3, profile.embedding.size)
        val next = meeting("20261112-100000-aaaa0203", "voice-1" to near(shorter))
        assertEquals("Анна", speaker(next, "voice-1").name)
    }
}
