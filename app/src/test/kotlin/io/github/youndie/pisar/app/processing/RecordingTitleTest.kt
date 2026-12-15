package io.github.youndie.pisar.app.processing

import io.github.youndie.pisar.store.MeetingStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingTitleTest {
    private val root = Files.createTempDirectory("pisar-title").toFile()

    private val meta =
        """{"title":"Созвон 15 декабря","source":"system","microphone":"default",""" +
            """"participants":["Аня"],"startedAt":"2026-12-15T10:00:00Z","companionProtocol":"1"}"""

    /** A recording as processing leaves it just before the import: meta.json and transcript.json. */
    private fun recording(): File {
        val dir = root.resolve("recordings/20261215-100000-aaaa0001").apply { mkdirs() }
        dir.resolve("meta.json").writeText(meta)
        dir.resolve("transcript.json").writeText("""{"model":"m","audioSeconds":1.0,"segments":[]}""")
        return dir
    }

    private fun File.meta() = Json.parseToJsonElement(resolve("meta.json").readText()).jsonObject

    @Test
    fun `a recording renamed while it is processed is imported under the new title, meta's other fields kept`() {
        MeetingStore.open(root.resolve("pisar.db")).use { store ->
            val dir = recording()
            retitleProcessing(store, dir, "  Ретро спринта 47 ")

            val after = dir.meta()
            assertEquals(Json.parseToJsonElement(meta).jsonObject - "title", after - "title")
            val id = store.import(dir)
            assertEquals("Ретро спринта 47", store.meeting(id)!!.title)
        }
    }

    @Test
    fun `a recording renamed just after its import renames the meeting`() {
        MeetingStore.open(root.resolve("pisar.db")).use { store ->
            val dir = recording()
            // Processing ended between the owner's click and Enter.
            val id = store.import(dir)
            retitleProcessing(store, dir, "Ретро спринта 47")

            assertEquals("Ретро спринта 47", store.meeting(id)!!.title)
        }
    }

    @Test
    fun `a blank title leaves the recording and the meeting as they were`() {
        MeetingStore.open(root.resolve("pisar.db")).use { store ->
            val dir = recording()
            retitleProcessing(store, dir, "   ")

            assertEquals(meta, dir.resolve("meta.json").readText())
            assertEquals("Созвон 15 декабря", store.meeting(store.import(dir))!!.title)
        }
    }
}
