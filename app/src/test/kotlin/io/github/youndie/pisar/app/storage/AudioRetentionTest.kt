package io.github.youndie.pisar.app.storage

import io.github.youndie.pisar.store.MeetingStore
import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AudioRetentionTest {
    private val root = Files.createTempDirectory("pisar-retention-app").toFile()

    private fun meeting(
        store: MeetingStore,
        name: String,
        startedAt: String,
    ): String {
        val dir = root.resolve("recordings/$name").apply { mkdirs() }
        dir.resolve("meta.json").writeText("""{"title":"$name","source":"system","startedAt":"$startedAt"}""")
        dir.resolve("transcript.json").writeText("""{"model":"m","audioSeconds":1.0,"segments":[]}""")
        dir.resolve("call.wav").writeBytes(ByteArray(10))
        return store.import(dir)
    }

    @Test
    fun `audio is kept for good until a number of days is chosen, then what is older goes`() {
        MeetingStore.open(root.resolve("pisar.db")).use { store ->
            val old = meeting(store, "20260901-100000-aaaa0001", "2026-09-01T10:00:00Z")
            val recent = meeting(store, "20261110-100000-aaaa0002", "2026-11-10T10:00:00Z")
            val retention =
                AudioRetention(root.resolve("audio-retention-days")) { Instant.parse("2026-11-13T12:00:00Z") }
            assertNull(retention.days())
            assertEquals(emptyList(), retention.apply(store))

            retention.set(30)
            assertEquals(30, AudioRetention(root.resolve("audio-retention-days")).days())
            assertEquals(listOf(old), retention.apply(store))
            assertTrue(store.audio(old).isEmpty())
            assertEquals(1, store.audio(recent).size)

            retention.set(null)
            assertNull(retention.days())
        }
    }
}
